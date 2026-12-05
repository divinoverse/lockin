package com.example.ui.stats

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.rounded.BarChart
import androidx.compose.material.icons.rounded.QueryStats
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Timer
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.analytics.SingleAppUsageDetail
import com.example.database.FocusSessionEntity
import com.example.domain.AppUsageInfo
import com.example.domain.DateUtils
import com.example.domain.StatsRange
import com.example.domain.UsageSnapshot
import com.example.domain.UserSettings
import com.example.permissions.PermissionHelper
import com.example.ui.components.AppIconView
import com.example.ui.components.BarChartEntry
import com.example.ui.components.EmptyStatePanel
import com.example.ui.components.FocusVsDistractionMeter
import com.example.ui.components.LockInCard
import com.example.ui.components.MinimalBarChart
import com.example.ui.components.PermissionBannerCard
import com.example.ui.components.SectionHeader
import com.example.ui.theme.LocalLockInColors
import com.example.ui.theme.tabular
import kotlin.math.roundToInt

@Composable
fun StatsScreen(
    settings: UserSettings,
    statsRange: StatsRange,
    customRangeDays: Int,
    sessionsLast30Days: List<FocusSessionEntity>,
    streakDays: Int,
    usageSnapshot: UsageSnapshot,
    bottomPadding: PaddingValues,
    onSelectRange: (StatsRange, Int?) -> Unit,
    onRefreshUsage: () -> Unit,
    onOpenAppDetail: (String) -> Unit
) {
    val ext = LocalLockInColors.current
    val context = LocalContext.current
    var showCustomRangeDialog by remember { mutableStateOf(false) }

    val completedFocus = remember(sessionsLast30Days) {
        sessionsLast30Days.filter {
            it.isCompleted && (it.mode == "POMODORO" || it.mode == "CUSTOM" || it.mode == "STOPWATCH")
        }
    }

    val activeDays = when (statsRange) {
        StatsRange.WEEK -> 7
        StatsRange.MONTH -> 30
        StatsRange.CUSTOM -> customRangeDays.coerceIn(1, 30)
    }

    val todayKey = DateUtils.dateKeyFor()
    val weekCutoff = DateUtils.dateKeyDaysAgo(6)
    val rangeCutoff = DateUtils.dateKeyDaysAgo(activeDays - 1)

    val todayFocusMin = remember(completedFocus, todayKey) {
        (completedFocus.filter { it.dateKey == todayKey }.sumOf { it.actualDurationSec } / 60L).toInt()
    }
    val weekFocusMin = remember(completedFocus, weekCutoff) {
        (completedFocus.filter { it.dateKey >= weekCutoff }.sumOf { it.actualDurationSec } / 60L).toInt()
    }
    val monthFocusMin = remember(completedFocus) {
        (completedFocus.sumOf { it.actualDurationSec } / 60L).toInt()
    }
    val rangeSessions = remember(completedFocus, rangeCutoff) {
        completedFocus.filter { it.dateKey >= rangeCutoff }
    }
    val avgSessionMin = remember(rangeSessions) {
        if (rangeSessions.isEmpty()) 0
        else ((rangeSessions.sumOf { it.actualDurationSec } / rangeSessions.size) / 60L).toInt()
    }
    val goalHitRate = remember(completedFocus, activeDays, settings.dailyFocusGoalMinutes) {
        val byDay = completedFocus.groupBy { it.dateKey }
            .mapValues { (_, list) -> (list.sumOf { it.actualDurationSec } / 60L).toInt() }
        var hits = 0
        for (i in 0 until activeDays) {
            val k = DateUtils.dateKeyDaysAgo(i)
            if ((byDay[k] ?: 0) >= settings.dailyFocusGoalMinutes) hits++
        }
        ((hits.toFloat() / activeDays.coerceAtLeast(1).toFloat()) * 100f).roundToInt()
    }

    val focusChartEntries = remember(completedFocus, activeDays) {
        val byDay = completedFocus.groupBy { it.dateKey }
            .mapValues { (_, list) -> (list.sumOf { it.actualDurationSec } / 60L).toFloat() }
        ((activeDays - 1) downTo 0).map { daysAgo ->
            val key = DateUtils.dateKeyDaysAgo(daysAgo)
            val label = if (activeDays <= 7) DateUtils.shortDayLabel(daysAgo)
            else DateUtils.shortDateLabel(DateUtils.startOfDaysAgoMillis(daysAgo))
            BarChartEntry(
                label = label,
                value = byDay[key] ?: 0f,
                isHighlighted = daysAgo == 0
            )
        }
    }

    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 680.dp),
            contentPadding = PaddingValues(
                start = 20.dp,
                end = 20.dp,
                top = 12.dp,
                bottom = bottomPadding.calculateBottomPadding() + 24.dp
            ),
            verticalArrangement = Arrangement.spacedBy(18.dp)
        ) {
            // Header
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column {
                        Text(
                            text = "ANALYTICS & USAGE",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Text(
                            text = "Statistics",
                            style = MaterialTheme.typography.headlineLarge,
                            color = MaterialTheme.colorScheme.onBackground
                        )
                    }
                    Surface(
                        shape = CircleShape,
                        color = ext.card,
                        border = BorderStroke(1.dp, ext.divider)
                    ) {
                        IconButton(
                            onClick = onRefreshUsage,
                            modifier = Modifier
                                .size(44.dp)
                                .defaultMinSize(48.dp, 48.dp)
                                .testTag("stats_refresh_button")
                        ) {
                            Icon(
                                Icons.Rounded.Refresh,
                                contentDescription = "Refresh screen time",
                                tint = MaterialTheme.colorScheme.onSurface
                            )
                        }
                    }
                }
            }

            // Range picker pills
            item {
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = ext.secondaryBackground,
                    border = BorderStroke(1.dp, ext.divider),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(modifier = Modifier.padding(4.dp), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        StatsRange.entries.forEach { range ->
                            val selected = statsRange == range
                            val text = if (range == StatsRange.CUSTOM && selected) "${customRangeDays}d"
                            else range.label
                            Surface(
                                modifier = Modifier
                                    .weight(1f)
                                    .defaultMinSize(minHeight = 40.dp)
                                    .clip(RoundedCornerShape(10.dp))
                                    .clickable {
                                        if (range == StatsRange.CUSTOM) {
                                            showCustomRangeDialog = true
                                        } else {
                                            onSelectRange(range, null)
                                        }
                                    }
                                    .testTag("stats_range_${range.name.lowercase()}"),
                                shape = RoundedCornerShape(10.dp),
                                color = if (selected) MaterialTheme.colorScheme.primary else ext.secondaryBackground
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Text(
                                        text = text,
                                        style = MaterialTheme.typography.labelMedium,
                                        fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                                        color = if (selected) MaterialTheme.colorScheme.onPrimary
                                        else MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // FOCUS ANALYTICS OVERVIEW
            item {
                SectionHeader(title = "Focus analytics")
            }

            item {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        CompactStatCard("Today", DateUtils.formatDurationMinutes(todayFocusMin), true, Modifier.weight(1f))
                        CompactStatCard("7 days", DateUtils.formatDurationMinutes(weekFocusMin), false, Modifier.weight(1f))
                        CompactStatCard("30 days", DateUtils.formatDurationMinutes(monthFocusMin), false, Modifier.weight(1f))
                    }
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        CompactStatCard("Sessions", rangeSessions.size.toString(), false, Modifier.weight(1f))
                        CompactStatCard("Avg block", DateUtils.formatDurationMinutes(avgSessionMin), false, Modifier.weight(1f))
                        CompactStatCard("Goal rate", "$goalHitRate%", false, Modifier.weight(1f))
                    }
                }
            }

            // Focus Trend Chart
            item {
                LockInCard(modifier = Modifier.fillMaxWidth()) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column {
                            Text(
                                text = "Focus trend ($activeDays days)",
                                style = MaterialTheme.typography.titleMedium,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = "Streak: ${if (streakDays == 1) "1 day" else "$streakDays days"} · Completed blocks only",
                                style = MaterialTheme.typography.bodySmall.tabular(),
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                    Spacer(Modifier.height(14.dp))
                    if (rangeSessions.isEmpty()) {
                        EmptyStatePanel(
                            icon = Icons.Rounded.Timer,
                            title = "No completed focus blocks in this range",
                            subtitle = "Finish a Pomodoro, custom countdown, or stopwatch session to build your trend chart."
                        )
                    } else {
                        MinimalBarChart(
                            entries = focusChartEntries,
                            height = 126.dp,
                            showAllLabels = activeDays <= 7
                        )
                    }
                }
            }

            // Subject breakdown (when sessions exist)
            if (rangeSessions.isNotEmpty()) {
                item {
                    val bySubject = rangeSessions.groupBy { it.subject }
                        .map { (subj, list) -> subj to (list.sumOf { it.actualDurationSec } / 60L).toInt() }
                        .sortedByDescending { it.second }
                    val totalMin = bySubject.sumOf { it.second }.coerceAtLeast(1)

                    LockInCard(modifier = Modifier.fillMaxWidth()) {
                        Text(
                            text = "By subject",
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Spacer(Modifier.height(12.dp))
                        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                            bySubject.take(6).forEach { (subject, mins) ->
                                val ratio = (mins.toFloat() / totalMin.toFloat()).coerceIn(0f, 1f)
                                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween
                                    ) {
                                        Text(subject, style = MaterialTheme.typography.bodyMedium)
                                        Text(
                                            "${DateUtils.formatDurationMinutes(mins)} · ${(ratio * 100).roundToInt()}%",
                                            style = MaterialTheme.typography.labelMedium.tabular(),
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                    LinearProgressIndicator(
                                        progress = { ratio },
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .height(6.dp)
                                            .clip(RoundedCornerShape(100.dp)),
                                        color = MaterialTheme.colorScheme.primary,
                                        trackColor = ext.elevated,
                                        strokeCap = StrokeCap.Round
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // SCREEN TIME SECTION (Real UsageStatsManager)
            item {
                SectionHeader(title = "Device screen time")
            }

            when (usageSnapshot) {
                is UsageSnapshot.Loading -> {
                    item {
                        Box(
                            modifier = Modifier.fillMaxWidth().padding(32.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            CircularProgressIndicator(color = MaterialTheme.colorScheme.primary)
                        }
                    }
                }

                is UsageSnapshot.PermissionMissing -> {
                    item {
                        PermissionBannerCard(
                            title = "Usage Access required",
                            description = "LOCKIn reads real app durations from Android UsageStatsManager to show daily screen time, most-used apps, and focus vs distraction balance. Data never leaves your phone.",
                            isGranted = false,
                            icon = Icons.Rounded.QueryStats,
                            actionLabel = "Grant Usage Access",
                            onAction = { PermissionHelper.openUsageAccessSettings(context) },
                            testTag = "stats_grant_usage_button"
                        )
                    }
                }

                is UsageSnapshot.Unavailable -> {
                    item {
                        EmptyStatePanel(
                            icon = Icons.Rounded.BarChart,
                            title = "Usage data unavailable",
                            subtitle = usageSnapshot.reason,
                            actionLabel = "Retry",
                            onAction = onRefreshUsage
                        )
                    }
                }

                is UsageSnapshot.Available -> {
                    item {
                        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                CompactStatCard(
                                    label = "Today",
                                    value = DateUtils.formatDurationMillis(usageSnapshot.todayTotalMillis),
                                    accent = false,
                                    modifier = Modifier.weight(1f)
                                )
                                CompactStatCard(
                                    label = "This week",
                                    value = DateUtils.formatDurationMillis(usageSnapshot.weekTotalMillis),
                                    accent = false,
                                    modifier = Modifier.weight(1f)
                                )
                                CompactStatCard(
                                    label = "Daily avg",
                                    value = DateUtils.formatDurationMillis(usageSnapshot.dailyAverageMillis),
                                    accent = false,
                                    modifier = Modifier.weight(1f)
                                )
                            }

                            // Focus vs Distracting today comparison
                            LockInCard(modifier = Modifier.fillMaxWidth()) {
                                Text(
                                    text = "Focus vs distracting today",
                                    style = MaterialTheme.typography.titleMedium,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                Spacer(Modifier.height(4.dp))
                                Text(
                                    text = "Compares your completed focus time against apps flagged in your Block list.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                Spacer(Modifier.height(14.dp))
                                FocusVsDistractionMeter(
                                    focusMinutes = todayFocusMin,
                                    distractionMinutes = (usageSnapshot.todayDistractingMillis / 60_000L).toInt()
                                )
                            }

                            // Usage bar chart
                            LockInCard(modifier = Modifier.fillMaxWidth()) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = "Screen time (${usageSnapshot.dailySeries.size} days)",
                                        style = MaterialTheme.typography.titleMedium,
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                    Text(
                                        text = DateUtils.formatDurationMillis(usageSnapshot.rangeTotalMillis),
                                        style = MaterialTheme.typography.labelLarge.tabular(),
                                        color = ext.info
                                    )
                                }
                                Spacer(Modifier.height(14.dp))
                                MinimalBarChart(
                                    entries = usageSnapshot.dailySeries.mapIndexed { idx, p ->
                                        BarChartEntry(
                                            label = p.shortLabel,
                                            value = (p.usageMillis / 60_000f),
                                            isHighlighted = idx == usageSnapshot.dailySeries.lastIndex
                                        )
                                    },
                                    barColor = ext.info,
                                    height = 122.dp,
                                    showAllLabels = usageSnapshot.dailySeries.size <= 7
                                )
                                if (usageSnapshot.isDataLikelyDelayed) {
                                    Spacer(Modifier.height(10.dp))
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                                    ) {
                                        Icon(
                                            Icons.Outlined.Info,
                                            contentDescription = null,
                                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                            modifier = Modifier.size(15.dp)
                                        )
                                        Text(
                                            text = "Android UsageStatsManager returned no recent records yet. If Usage Access was just granted, switch between apps and refresh in a minute.",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                }
                            }
                        }
                    }

                    // Most-used apps comparison list
                    item {
                        SectionHeader(title = "Most-used apps")
                    }

                    if (usageSnapshot.apps.isEmpty()) {
                        item {
                            EmptyStatePanel(
                                icon = Icons.Rounded.QueryStats,
                                title = "No foreground app records yet",
                                subtitle = "Zero recorded usage for this window, or Android has not flushed recent session buckets yet."
                            )
                        }
                    } else {
                        item {
                            LockInCard(contentPadding = PaddingValues(vertical = 4.dp)) {
                                usageSnapshot.apps.forEachIndexed { idx, app ->
                                    AppUsageRow(
                                        app = app,
                                        onClick = { onOpenAppDetail(app.packageName) }
                                    )
                                    if (idx < usageSnapshot.apps.lastIndex) {
                                        HorizontalDivider(
                                            color = ext.divider,
                                            modifier = Modifier.padding(horizontal = 16.dp)
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (showCustomRangeDialog) {
        var days by remember(customRangeDays) { mutableIntStateOf(customRangeDays) }
        AlertDialog(
            onDismissRequest = { showCustomRangeDialog = false },
            title = { Text("Custom date window") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        "Inspect the past $days day(s). Android typically keeps detailed event logs for 7–10 days and aggregated summaries up to 30 days.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Text(
                        "$days days",
                        style = MaterialTheme.typography.headlineSmall.tabular(),
                        color = MaterialTheme.colorScheme.primary
                    )
                    Slider(
                        value = days.toFloat(),
                        onValueChange = { days = it.roundToInt().coerceIn(1, 30) },
                        valueRange = 1f..30f
                    )
                }
            },
            confirmButton = {
                Button(onClick = {
                    showCustomRangeDialog = false
                    onSelectRange(StatsRange.CUSTOM, days)
                }) { Text("Apply") }
            },
            dismissButton = {
                TextButton(onClick = { showCustomRangeDialog = false }) { Text("Cancel") }
            }
        )
    }
}

@Composable
private fun CompactStatCard(
    label: String,
    value: String,
    accent: Boolean,
    modifier: Modifier = Modifier
) {
    LockInCard(modifier = modifier, contentPadding = PaddingValues(13.dp), cornerRadius = 18.dp) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1
        )
        Spacer(Modifier.height(6.dp))
        Text(
            text = value,
            style = MaterialTheme.typography.titleLarge.tabular(),
            color = if (accent) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
private fun AppUsageRow(
    app: AppUsageInfo,
    onClick: () -> Unit
) {
    val ext = LocalLockInColors.current
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 12.dp)
            .testTag("usage_app_${app.packageName}"),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            AppIconView(bitmap = app.icon, appName = app.appName, size = 38.dp)
            Column(modifier = Modifier.weight(1f)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text(
                        text = app.appName,
                        style = MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    if (app.isDistracting) {
                        Surface(
                            shape = RoundedCornerShape(5.dp),
                            color = ext.warningContainer
                        ) {
                            Text(
                                "Distracting",
                                style = MaterialTheme.typography.labelSmall,
                                color = ext.warning,
                                modifier = Modifier.padding(horizontal = 5.dp, vertical = 1.dp)
                            )
                        }
                    }
                }
                Text(
                    text = "${(app.percentageOfTotal * 100).roundToInt()}% share" +
                        if (app.launchCount > 0) " · ${app.launchCount} opens" else "",
                    style = MaterialTheme.typography.bodySmall.tabular(),
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Text(
                text = DateUtils.formatDurationMillis(app.usageMillis),
                style = MaterialTheme.typography.titleSmall.tabular(),
                color = MaterialTheme.colorScheme.onSurface
            )
            Icon(
                Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                contentDescription = "View details",
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(18.dp)
            )
        }
        LinearProgressIndicator(
            progress = { app.percentageOfTotal },
            modifier = Modifier
                .fillMaxWidth()
                .height(4.dp)
                .clip(RoundedCornerShape(100.dp)),
            color = if (app.isDistracting) ext.warning else ext.info,
            trackColor = ext.elevated,
            strokeCap = StrokeCap.Round
        )
    }
}

@Composable
fun AppUsageDetailScreen(
    detail: SingleAppUsageDetail?,
    isLoading: Boolean,
    onBack: () -> Unit,
    onToggleDistracting: (packageName: String, appName: String, currentlyDistracting: Boolean) -> Unit
) {
    val ext = LocalLockInColors.current
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .statusBarsPadding()
            .navigationBarsPadding(),
        contentAlignment = Alignment.TopCenter
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 680.dp)
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(
                    onClick = onBack,
                    modifier = Modifier.defaultMinSize(48.dp, 48.dp).testTag("app_detail_back_button")
                ) {
                    Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back")
                }
                Spacer(Modifier.width(4.dp))
                Text(
                    text = detail?.appName ?: "App details",
                    style = MaterialTheme.typography.titleLarge,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }

            if (isLoading) {
                Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    CircularProgressIndicator(color = MaterialTheme.colorScheme.primary)
                }
            } else if (detail == null) {
                Box(Modifier.padding(20.dp)) {
                    EmptyStatePanel(
                        icon = Icons.Rounded.QueryStats,
                        title = "App details unavailable",
                        subtitle = "Make sure Usage Access is enabled in Android Settings."
                    )
                }
            } else {
                LazyColumn(
                    contentPadding = PaddingValues(20.dp),
                    verticalArrangement = Arrangement.spacedBy(16.dp)
                ) {
                    item {
                        LockInCard {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(14.dp)
                            ) {
                                AppIconView(bitmap = detail.icon, appName = detail.appName, size = 56.dp)
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = detail.appName,
                                        style = MaterialTheme.typography.headlineSmall
                                    )
                                    Text(
                                        text = detail.packageName,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                        }
                    }

                    item {
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            CompactStatCard("Today", DateUtils.formatDurationMillis(detail.todayMillis), true, Modifier.weight(1f))
                            CompactStatCard("7-day total", DateUtils.formatDurationMillis(detail.rangeTotalMillis), false, Modifier.weight(1f))
                            CompactStatCard("Daily avg", DateUtils.formatDurationMillis(detail.dailyAverageMillis), false, Modifier.weight(1f))
                        }
                    }

                    item {
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            CompactStatCard("Share", "${(detail.percentageOfTotal * 100).roundToInt()}%", false, Modifier.weight(1f))
                            CompactStatCard("Launches (7d)", detail.launchCount.toString(), false, Modifier.weight(1f))
                        }
                    }

                    item {
                        LockInCard {
                            Text("7-day usage history", style = MaterialTheme.typography.titleMedium)
                            Spacer(Modifier.height(14.dp))
                            MinimalBarChart(
                                entries = detail.dailySeries.mapIndexed { idx, p ->
                                    BarChartEntry(
                                        label = p.shortLabel,
                                        value = p.usageMillis / 60_000f,
                                        isHighlighted = idx == detail.dailySeries.lastIndex
                                    )
                                },
                                barColor = if (detail.isDistracting) ext.warning else ext.info,
                                height = 140.dp
                            )
                        }
                    }

                    item {
                        LockInCard(contentPadding = PaddingValues(16.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text("Flag as distracting", style = MaterialTheme.typography.titleMedium)
                                    Text(
                                        "Counts this app toward your distracting screen-time metric.",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                Switch(
                                    checked = detail.isDistracting,
                                    onCheckedChange = {
                                        onToggleDistracting(detail.packageName, detail.appName, detail.isDistracting)
                                    }
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}
