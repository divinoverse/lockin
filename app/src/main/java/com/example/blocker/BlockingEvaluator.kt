package com.example.blocker

import com.example.database.BlockedAppEntity
import com.example.database.BlockingScheduleEntity
import com.example.domain.BlockingEvaluation
import com.example.domain.DateUtils
import com.example.domain.TimerState
import com.example.domain.TimerStatus
import com.example.domain.UserSettings
import java.util.Calendar

/**
 * Pure, deterministic evaluator deciding whether distraction blocking is active right now
 * and protecting critical Android system, emergency, dialer, and accessibility packages.
 */
object BlockingEvaluator {

    private val protectedPackagePrefixes = listOf(
        "com.android.systemui",
        "com.android.settings",
        "com.android.phone",
        "com.android.dialer",
        "com.google.android.dialer",
        "com.samsung.android.dialer",
        "com.samsung.android.incallui",
        "com.android.server.telecom",
        "com.android.emergency",
        "com.google.android.apps.safetyhub",
        "com.android.permissioncontroller",
        "com.google.android.permissioncontroller",
        "com.android.packageinstaller",
        "com.google.android.packageinstaller",
        "com.android.inputmethod",
        "com.google.android.inputmethod",
        "com.samsung.android.honeyboard",
        "com.android.launcher",
        "com.google.android.apps.nexuslauncher",
        "com.sec.android.app.launcher",
        "com.miui.home",
        "com.oneplus.launcher",
        "com.android.incallui",
        "com.android.cellbroadcastreceiver"
    )

    fun isCriticalSystemPackage(packageName: String): Boolean {
        if (packageName.isBlank() || packageName == "android") return true
        return protectedPackagePrefixes.any { prefix ->
            packageName == prefix || packageName.startsWith("$prefix.")
        }
    }

    fun evaluate(
        settings: UserSettings,
        timerState: TimerState,
        schedules: List<BlockingScheduleEntity>,
        nowMillis: Long = System.currentTimeMillis()
    ): BlockingEvaluation {
        // 1. Strict Mode (highest priority)
        if (settings.isStrictModeActive(nowMillis)) {
            return BlockingEvaluation(
                isActive = true,
                reason = "Strict Mode",
                remainingSec = settings.strictModeRemainingSec(nowMillis),
                isStrictMode = true,
                blockWebsites = true
            )
        }

        // 2. Active Focus session with auto-block enabled
        if (settings.autoBlockDuringFocus &&
            timerState.status == TimerStatus.RUNNING &&
            timerState.mode.isFocusType
        ) {
            val rem = if (timerState.mode.name == "STOPWATCH") null else timerState.remainingSec
            return BlockingEvaluation(
                isActive = true,
                reason = "Focus · ${timerState.subject}",
                remainingSec = rem,
                isStrictMode = false,
                blockWebsites = settings.websiteBlockingActive
            )
        }

        // 3. Active blocking schedule
        val activeSchedule = findActiveSchedule(schedules, nowMillis)
        if (activeSchedule != null && activeSchedule.blockApps) {
            return BlockingEvaluation(
                isActive = true,
                reason = "Schedule · ${activeSchedule.name}",
                remainingSec = computeScheduleRemainingSec(activeSchedule, nowMillis),
                isStrictMode = false,
                activeScheduleName = activeSchedule.name,
                blockWebsites = activeSchedule.blockWebsites,
                allowedGroupFilter = activeSchedule.groupFilter.takeIf { it != "All" }
            )
        }

        // 4. Manual toggle
        if (settings.manualBlockingActive) {
            return BlockingEvaluation(
                isActive = true,
                reason = "Manual Shield",
                remainingSec = null,
                isStrictMode = false,
                blockWebsites = settings.websiteBlockingActive
            )
        }

        return BlockingEvaluation(
            isActive = false,
            reason = "Inactive",
            remainingSec = null,
            isStrictMode = false,
            blockWebsites = activeSchedule?.blockWebsites == true || settings.websiteBlockingActive
        )
    }

    fun shouldBlockPackage(
        packageName: String,
        ownPackageName: String,
        blockedApps: List<BlockedAppEntity>,
        evaluation: BlockingEvaluation
    ): BlockedAppEntity? {
        if (!evaluation.isActive) return null
        if (packageName == ownPackageName) return null
        if (isCriticalSystemPackage(packageName)) return null
        val match = blockedApps.firstOrNull { it.packageName == packageName && it.isBlocked }
            ?: return null
        val groupFilter = evaluation.allowedGroupFilter
        if (!groupFilter.isNullOrBlank() && !match.groupName.equals(groupFilter, ignoreCase = true)) {
            return null
        }
        return match
    }

    fun findActiveSchedule(
        schedules: List<BlockingScheduleEntity>,
        nowMillis: Long = System.currentTimeMillis()
    ): BlockingScheduleEntity? {
        val cal = Calendar.getInstance().apply { timeInMillis = nowMillis }
        val currentMinute = cal.get(Calendar.HOUR_OF_DAY) * 60 + cal.get(Calendar.MINUTE)
        val todayBit = DateUtils.weekdayBitForCalendar(cal)

        val yesterdayCal = Calendar.getInstance().apply {
            timeInMillis = nowMillis
            add(Calendar.DAY_OF_YEAR, -1)
        }
        val yesterdayBit = DateUtils.weekdayBitForCalendar(yesterdayCal)

        return schedules.firstOrNull { sc ->
            if (!sc.isEnabled || sc.weekdaysMask == 0) return@firstOrNull false
            if (sc.startMinuteOfDay == sc.endMinuteOfDay) {
                // Full 24h on selected days
                (sc.weekdaysMask and todayBit) != 0
            } else if (sc.startMinuteOfDay < sc.endMinuteOfDay) {
                // Same-day window
                (sc.weekdaysMask and todayBit) != 0 &&
                    currentMinute >= sc.startMinuteOfDay &&
                    currentMinute < sc.endMinuteOfDay
            } else {
                // Overnight window (e.g., 22:00 -> 06:00)
                val startedToday = (sc.weekdaysMask and todayBit) != 0 && currentMinute >= sc.startMinuteOfDay
                val startedYesterday = (sc.weekdaysMask and yesterdayBit) != 0 && currentMinute < sc.endMinuteOfDay
                startedToday || startedYesterday
            }
        }
    }

    fun computeScheduleRemainingSec(
        schedule: BlockingScheduleEntity,
        nowMillis: Long = System.currentTimeMillis()
    ): Long {
        val cal = Calendar.getInstance().apply { timeInMillis = nowMillis }
        val currentSec = cal.get(Calendar.HOUR_OF_DAY) * 3600L +
            cal.get(Calendar.MINUTE) * 60L +
            cal.get(Calendar.SECOND)
        val endSec = schedule.endMinuteOfDay * 60L
        return if (endSec > currentSec) {
            endSec - currentSec
        } else {
            (24L * 3600L - currentSec) + endSec
        }
    }
}
