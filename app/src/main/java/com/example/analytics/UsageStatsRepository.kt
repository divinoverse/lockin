package com.example.analytics

import android.app.usage.UsageEvents
import android.app.usage.UsageStatsManager
import android.content.Context
import android.os.Build
import com.example.blocker.InstalledAppsRepository
import com.example.domain.AppUsageInfo
import com.example.domain.DateUtils
import com.example.domain.DayUsagePoint
import com.example.domain.UsageSnapshot
import com.example.permissions.PermissionHelper
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * Genuine Android screen-time tracker backed by UsageStatsManager.
 * Clearly differentiates missing permission, unavailable/empty system records, and valid usage.
 * Never fabricates statistics.
 */
class UsageStatsRepository(
    private val context: Context,
    private val installedAppsRepository: InstalledAppsRepository
) {
    private val ignoredPackages = setOf(
        "android",
        "com.android.systemui",
        "com.android.launcher",
        "com.google.android.apps.nexuslauncher",
        "com.sec.android.app.launcher"
    )

    suspend fun loadUsageSnapshot(
        rangeDays: Int,
        distractingPackages: Set<String>
    ): UsageSnapshot = withContext(Dispatchers.IO) {
        if (!PermissionHelper.hasUsageStatsPermission(context)) {
            return@withContext UsageSnapshot.PermissionMissing
        }

        val usm = context.getSystemService(Context.USAGE_STATS_SERVICE) as? UsageStatsManager
            ?: return@withContext UsageSnapshot.Unavailable("Android UsageStatsManager is unavailable on this device.")

        return@withContext runCatching {
            val now = System.currentTimeMillis()
            val todayStart = DateUtils.startOfDayMillis(now)

            // Compute daily totals for the requested range (at least 7 days for weekly metrics)
            val queryDays = rangeDays.coerceIn(1, 30)
            val seriesDays = maxOf(queryDays, 7)

            val dailyPoints = ArrayList<DayUsagePoint>(seriesDays)
            var todayTotal = 0L
            var weekTotal = 0L
            var rangeTotal = 0L

            for (daysAgo in (seriesDays - 1) downTo 0) {
                val start = DateUtils.startOfDaysAgoMillis(daysAgo, now)
                val end = if (daysAgo == 0) now else DateUtils.startOfDaysAgoMillis(daysAgo - 1, now)
                val dayMap = queryPackageDurations(usm, start, end)
                val daySum = dayMap.values.sum()
                if (daysAgo == 0) todayTotal = daySum
                if (daysAgo < 7) weekTotal += daySum
                if (daysAgo < queryDays) rangeTotal += daySum

                dailyPoints.add(
                    DayUsagePoint(
                        dateKey = DateUtils.dateKeyDaysAgo(daysAgo, now),
                        shortLabel = if (queryDays <= 7) DateUtils.shortDayLabel(daysAgo, now)
                        else DateUtils.shortDateLabel(start),
                        usageMillis = daySum
                    )
                )
            }

            // Per-app breakdown for the selected range
            val rangeStart = DateUtils.startOfDaysAgoMillis(queryDays - 1, now)
            val appDurations = queryPackageDurations(usm, rangeStart, now)
            val launchCounts = queryLaunchCounts(usm, rangeStart, now)
            val todayAppDurations = queryPackageDurations(usm, todayStart, now)

            val todayDistracting = todayAppDurations.entries
                .filter { distractingPackages.contains(it.key) }
                .sumOf { it.value }

            val totalForPct = appDurations.values.sum().coerceAtLeast(1L)
            val apps = appDurations.entries
                .filter { it.value >= 10_000L } // filter noise under 10s
                .sortedByDescending { it.value }
                .take(40)
                .map { (pkg, dur) ->
                    AppUsageInfo(
                        packageName = pkg,
                        appName = installedAppsRepository.getAppLabel(pkg),
                        usageMillis = dur,
                        launchCount = launchCounts[pkg] ?: 0,
                        percentageOfTotal = (dur.toFloat() / totalForPct.toFloat()).coerceIn(0f, 1f),
                        isDistracting = distractingPackages.contains(pkg),
                        icon = installedAppsRepository.getAppIcon(pkg)
                    )
                }

            val nonZeroDays = dailyPoints.takeLast(7).count { it.usageMillis > 0L }.coerceAtLeast(1)
            val dailyAverage = weekTotal / nonZeroDays

            UsageSnapshot.Available(
                todayTotalMillis = todayTotal,
                weekTotalMillis = weekTotal,
                dailyAverageMillis = dailyAverage,
                todayDistractingMillis = todayDistracting,
                apps = apps,
                dailySeries = dailyPoints.takeLast(queryDays),
                rangeTotalMillis = rangeTotal,
                capturedAtMillis = now,
                isDataLikelyDelayed = todayTotal == 0L && apps.isEmpty()
            )
        }.getOrElse { e ->
            UsageSnapshot.Unavailable(e.message ?: "Could not read Android usage history.")
        }
    }

    suspend fun loadSingleAppHistory(
        packageName: String,
        days: Int = 7,
        isDistracting: Boolean = false
    ): SingleAppUsageDetail? = withContext(Dispatchers.IO) {
        if (!PermissionHelper.hasUsageStatsPermission(context)) return@withContext null
        val usm = context.getSystemService(Context.USAGE_STATS_SERVICE) as? UsageStatsManager
            ?: return@withContext null

        val now = System.currentTimeMillis()
        val series = ArrayList<DayUsagePoint>(days)
        var totalUsage = 0L
        var totalLaunches = 0
        var deviceTotalRange = 0L

        for (daysAgo in (days - 1) downTo 0) {
            val start = DateUtils.startOfDaysAgoMillis(daysAgo, now)
            val end = if (daysAgo == 0) now else DateUtils.startOfDaysAgoMillis(daysAgo - 1, now)
            val dayMap = queryPackageDurations(usm, start, end)
            val appDur = dayMap[packageName] ?: 0L
            deviceTotalRange += dayMap.values.sum()
            totalUsage += appDur
            val launches = queryLaunchCounts(usm, start, end)[packageName] ?: 0
            totalLaunches += launches
            series.add(
                DayUsagePoint(
                    dateKey = DateUtils.dateKeyDaysAgo(daysAgo, now),
                    shortLabel = DateUtils.shortDayLabel(daysAgo, now),
                    usageMillis = appDur
                )
            )
        }

        val todayMillis = series.lastOrNull()?.usageMillis ?: 0L
        val share = if (deviceTotalRange > 0L) {
            (totalUsage.toFloat() / deviceTotalRange.toFloat()).coerceIn(0f, 1f)
        } else 0f

        SingleAppUsageDetail(
            packageName = packageName,
            appName = installedAppsRepository.getAppLabel(packageName),
            icon = installedAppsRepository.getAppIcon(packageName),
            todayMillis = todayMillis,
            rangeTotalMillis = totalUsage,
            dailyAverageMillis = totalUsage / days.coerceAtLeast(1),
            launchCount = totalLaunches,
            percentageOfTotal = share,
            isDistracting = isDistracting,
            dailySeries = series
        )
    }

    /**
     * Prefers precise UsageEvents session reconstruction for short windows and falls back to
     * queryAndAggregateUsageStats if Android trimmed detailed events (typically > 7-10 days).
     */
    private fun queryPackageDurations(
        usm: UsageStatsManager,
        startMillis: Long,
        endMillis: Long
    ): Map<String, Long> {
        if (endMillis <= startMillis) return emptyMap()

        val windowHours = (endMillis - startMillis) / (1000L * 60L * 60L)
        if (windowHours <= 48L) {
            val fromEvents = computeDurationsFromEvents(usm, startMillis, endMillis)
            if (fromEvents.isNotEmpty()) return fromEvents
        }

        val stats = runCatching {
            usm.queryUsageStats(UsageStatsManager.INTERVAL_DAILY, startMillis, endMillis)
        }.getOrNull().orEmpty()

        val map = HashMap<String, Long>()
        for (stat in stats) {
            val pkg = stat.packageName ?: continue
            if (ignoredPackages.contains(pkg)) continue
            val fg = stat.totalTimeInForeground
            if (fg <= 0L) continue
            // Ensure bucket overlaps requested window
            if (stat.lastTimeStamp < startMillis || stat.firstTimeStamp > endMillis) continue
            map[pkg] = (map[pkg] ?: 0L) + fg
        }
        return map
    }

    @Suppress("DEPRECATION")
    private fun computeDurationsFromEvents(
        usm: UsageStatsManager,
        startMillis: Long,
        endMillis: Long
    ): Map<String, Long> {
        val events = runCatching { usm.queryEvents(startMillis, endMillis) }.getOrNull()
            ?: return emptyMap()

        val event = UsageEvents.Event()
        val resumedAt = HashMap<String, Long>()
        val totals = HashMap<String, Long>()

        val resumeType = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            UsageEvents.Event.ACTIVITY_RESUMED
        } else {
            UsageEvents.Event.MOVE_TO_FOREGROUND
        }
        val pauseType = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            UsageEvents.Event.ACTIVITY_PAUSED
        } else {
            UsageEvents.Event.MOVE_TO_BACKGROUND
        }

        while (events.hasNextEvent()) {
            events.getNextEvent(event)
            val pkg = event.packageName ?: continue
            if (ignoredPackages.contains(pkg)) continue

            when (event.eventType) {
                resumeType -> {
                    resumedAt[pkg] = event.timeStamp
                }
                pauseType, UsageEvents.Event.ACTIVITY_STOPPED -> {
                    val start = resumedAt.remove(pkg)
                    if (start != null && event.timeStamp > start) {
                        val delta = (event.timeStamp - start).coerceAtMost(4L * 3600L * 1000L)
                        totals[pkg] = (totals[pkg] ?: 0L) + delta
                    }
                }
            }
        }
        return totals
    }

    @Suppress("DEPRECATION")
    private fun queryLaunchCounts(
        usm: UsageStatsManager,
        startMillis: Long,
        endMillis: Long
    ): Map<String, Int> {
        val events = runCatching { usm.queryEvents(startMillis, endMillis) }.getOrNull()
            ?: return emptyMap()
        val counts = HashMap<String, Int>()
        val event = UsageEvents.Event()
        val resumeType = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            UsageEvents.Event.ACTIVITY_RESUMED
        } else {
            UsageEvents.Event.MOVE_TO_FOREGROUND
        }
        var lastPkg: String? = null
        while (events.hasNextEvent()) {
            events.getNextEvent(event)
            if (event.eventType == resumeType) {
                val pkg = event.packageName ?: continue
                if (pkg != lastPkg && !ignoredPackages.contains(pkg)) {
                    counts[pkg] = (counts[pkg] ?: 0) + 1
                    lastPkg = pkg
                }
            }
        }
        return counts
    }
}

data class SingleAppUsageDetail(
    val packageName: String,
    val appName: String,
    val icon: android.graphics.Bitmap?,
    val todayMillis: Long,
    val rangeTotalMillis: Long,
    val dailyAverageMillis: Long,
    val launchCount: Int,
    val percentageOfTotal: Float,
    val isDistracting: Boolean,
    val dailySeries: List<DayUsagePoint>
)
