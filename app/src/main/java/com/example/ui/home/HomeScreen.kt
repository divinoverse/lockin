package com.example.ui.home

import androidx.compose.foundation.BorderStroke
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.BarChart
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Flag
import androidx.compose.material.icons.rounded.LocalFireDepartment
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PhoneAndroid
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.Timer
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.domain.BlockingEvaluation
import com.example.domain.DateUtils
import com.example.domain.TimerState
import com.example.domain.TimerStatus
import com.example.domain.UsageSnapshot
import com.example.domain.UserSettings
import com.example.domain.WeeklyFocusDay
import com.example.ui.components.AnimatedStreakPill
import com.example.ui.components.BarChartEntry
import com.example.ui.components.FocusTimerRing
import com.example.ui.components.LockInCard
import com.example.ui.components.MinimalBarChart
import com.example.ui.components.SectionHeader
import com.example.ui.theme.LocalLockInColors
import com.example.ui.theme.tabular

@Composable
fun HomeScreen(
    settings: UserSettings,
    timerState: TimerState,
    todayFocusSeconds: Long,
    todayCompletedSessions: Int,
    streakDays: Int,
    weeklyFocusDays: List<WeeklyFocusDay>,
    usageSnapshot: UsageSnapshot,
    blockingEvaluation: BlockingEvaluation,
    blockedAppsCount: Int,
    bottomPadding: PaddingValues,
    onStartOrToggleFocus: () -> Unit,
    onOpenFocus: () -> Unit,
    onOpenBlock: () -> Unit,
    onOpenStats: () -> Unit,
    onOpenGoals: () -> Unit,
    onOpenSettings: () -> Unit
) {
    val ext = LocalLockInColors.current
    val todayFocusMin = (todayFocusSeconds / 60L).toInt()
    val dailyGoalProgress = if (settings.dailyFocusGoalMinutes > 0) {
        (todayFocusMin.toFloat() / settings.dailyFocusGoalMinutes.toFloat()).coerceIn(0f, 1f)
    } else 0f

    val screenTimeDisplay = when (usageSnapshot) {
        is UsageSnapshot.Available -> {
            if (usageSnapshot.isDataLikelyDelayed) "No data yet"
            else DateUtils.formatDurationMillis(usageSnapshot.todayTotalMillis)
        }
        is UsageSnapshot.PermissionMissing -> "Grant access"
        is UsageSnapshot.Loading -> "Loading…"
        is UsageSnapshot.Unavailable -> "Unavailable"
    }

    val screenTimeSub = when (usageSnapshot) {
        is UsageSnapshot.Available -> if (usageSnapshot.todayDistractingMillis > 0L) {
            "${DateUtils.formatDurationMillis(usageSnapshot.todayDistractingMillis)} distracting"
        } else "Today's device use"
        is UsageSnapshot.PermissionMissing -> "Tap to enable"
        else -> "Screen time"
    }

    val greeting = buildString {
        append(DateUtils.greetingForCurrentHour())
        if (settings.userDisplayName.isNotBlank()) {
            append(", ${settings.userDisplayName}")
        }
    }

    Box(
        modifier = Modifier.fillMaxSize(),
        contentAlignment = Alignment.TopCenter
    ) {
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
            // TOP SECTION: Greeting, Date, Profile/Settings shortcut
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = DateUtils.headerDate().uppercase(),
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Spacer(Modifier.height(2.dp))
                        Text(
                            text = greeting,
                            style = MaterialTheme.typography.headlineLarge,
                            color = MaterialTheme.colorScheme.onBackground,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        AnimatedStreakPill(streakDays = streakDays)
                        Surface(
                            shape = CircleShape,
                            color = ext.card,
                            border = BorderStroke(1.dp, ext.divider)
                        ) {
                            IconButton(
                                onClick = onOpenSettings,
                                modifier = Modifier
                                    .size(44.dp)
                                    .defaultMinSize(48.dp, 48.dp)
                                    .testTag("home_settings_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Settings,
                                    contentDescription = "Settings",
                                    tint = MaterialTheme.colorScheme.onSurface,
                                    modifier = Modifier.size(20.dp)
                                )
                            }
                        }
                    }
                }
            }

            // Active shield status pill (when blocking is on)
            if (blockingEvaluation.isActive) {
                item {
                    Surface(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(16.dp))
                            .clickable(onClick = onOpenBlock)
                            .testTag("home_active_shield_banner"),
                        shape = RoundedCornerShape(16.dp),
                        color = ext.accentMuted,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.35f))
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                modifier = Modifier.weight(1f)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Shield,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(18.dp)
                                )
                                Text(
                                    text = "${blockingEvaluation.reason} · $blockedAppsCount apps guarded",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.primary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            blockingEvaluation.remainingSec?.let { rem ->
                                Text(
                                    text = DateUtils.formatTimerClock(rem),
                                    style = MaterialTheme.typography.labelMedium.tabular(),
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.primary
                                )
                            }
                        }
                    }
                }
            }

            // MAIN SECTION: Large circular focus timer preview
            item {
                LockInCard(
                    modifier = Modifier.fillMaxWidth(),
                    contentPadding = PaddingValues(horizontal = 20.dp, vertical = 24.dp),
                    onClick = onOpenFocus
                ) {
                    Column(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Surface(
                                shape = RoundedCornerShape(100.dp),
                                color = ext.elevated
                            ) {
                                Text(
                                    text = timerState.mode.label.uppercase(),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                                )
                            }
                            Text(
                                text = when (timerState.status) {
                                    TimerStatus.RUNNING -> "In progress"
                                    TimerStatus.PAUSED -> "Paused"
                                    TimerStatus.IDLE -> "Ready"
                                },
                                style = MaterialTheme.typography.labelMedium,
                                color = if (timerState.status == TimerStatus.RUNNING) {
                                    MaterialTheme.colorScheme.primary
                                } else MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }

                        Spacer(Modifier.height(16.dp))

                        FocusTimerRing(
                            progress = if (timerState.status == TimerStatus.IDLE) dailyGoalProgress else timerState.progress,
                            isRunning = timerState.status == TimerStatus.RUNNING,
                            isBreak = !timerState.mode.isFocusType,
                            strokeWidth = 11.dp,
                            modifier = Modifier.size(224.dp)
                        ) {
                            Column(
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Text(
                                    text = DateUtils.formatTimerClock(timerState.displaySeconds),
                                    style = MaterialTheme.typography.displayLarge.tabular(),
                                    color = MaterialTheme.colorScheme.onSurface,
                                    maxLines = 1
                                )
                                Text(
                                    text = timerState.subject,
                                    style = MaterialTheme.typography.titleSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                if (timerState.status == TimerStatus.IDLE) {
                                    Text(
                                        text = "${(dailyGoalProgress * 100).toInt()}% of daily goal",
                                        style = MaterialTheme.typography.labelSmall.tabular(),
                                        color = MaterialTheme.colorScheme.primary
                                    )
                                }
                            }
                        }

                        Spacer(Modifier.height(20.dp))

                        Button(
                            onClick = onStartOrToggleFocus,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(54.dp)
                                .testTag("home_start_focus_button"),
                            shape = RoundedCornerShape(16.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = MaterialTheme.colorScheme.primary,
                                contentColor = MaterialTheme.colorScheme.onPrimary
                            )
                        ) {
                            Icon(
                                imageVector = if (timerState.status == TimerStatus.RUNNING) {
                                    Icons.Rounded.Pause
                                } else Icons.Rounded.PlayArrow,
                                contentDescription = null,
                                modifier = Modifier.size(20.dp)
                            )
                            Spacer(Modifier.width(8.dp))
                            Text(
                                text = when (timerState.status) {
                                    TimerStatus.RUNNING -> "Pause Focus"
                                    TimerStatus.PAUSED -> "Resume Focus"
                                    TimerStatus.IDLE -> "Start Focus"
                                },
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                }
            }

            // STATISTICS SECTION: 2x2 Real Data Grid
            item {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        DashboardMetricCard(
                            label = "Focus today",
                            value = DateUtils.formatDurationMinutes(todayFocusMin),
                            subtitle = "Goal ${DateUtils.formatDurationMinutes(settings.dailyFocusGoalMinutes)}",
                            icon = Icons.Rounded.Timer,
                            accent = true,
                            onClick = onOpenFocus,
                            modifier = Modifier.weight(1f).testTag("home_metric_focus")
                        )
                        DashboardMetricCard(
                            label = "Screen time",
                            value = screenTimeDisplay,
                            subtitle = screenTimeSub,
                            icon = Icons.Rounded.PhoneAndroid,
                            accent = false,
                            onClick = onOpenStats,
                            modifier = Modifier.weight(1f).testTag("home_metric_screentime")
                        )
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        DashboardMetricCard(
                            label = "Current streak",
                            value = if (streakDays == 1) "1 day" else "$streakDays days",
                            subtitle = if (streakDays > 0) "Active momentum" else "Complete 1m+ today",
                            icon = Icons.Rounded.LocalFireDepartment,
                            accent = false,
                            onClick = onOpenGoals,
                            modifier = Modifier.weight(1f).testTag("home_metric_streak")
                        )
                        DashboardMetricCard(
                            label = "Sessions today",
                            value = todayCompletedSessions.toString(),
                            subtitle = "Completed blocks",
                            icon = Icons.Rounded.CheckCircle,
                            accent = false,
                            onClick = onOpenStats,
                            modifier = Modifier.weight(1f).testTag("home_metric_sessions")
                        )
                    }
                }
            }

            // QUICK ACTIONS
            item {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    SectionHeader(title = "Quick actions")
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        QuickActionTile(
                            label = "Focus",
                            icon = Icons.Rounded.Timer,
                            onClick = onOpenFocus,
                            modifier = Modifier.weight(1f).testTag("quick_action_focus")
                        )
                        QuickActionTile(
                            label = "Block",
                            icon = Icons.Rounded.Shield,
                            onClick = onOpenBlock,
                            modifier = Modifier.weight(1f).testTag("quick_action_block")
                        )
                        QuickActionTile(
                            label = "Usage",
                            icon = Icons.Rounded.BarChart,
                            onClick = onOpenStats,
                            modifier = Modifier.weight(1f).testTag("quick_action_usage")
                        )
                        QuickActionTile(
                            label = "Goals",
                            icon = Icons.Rounded.Flag,
                            onClick = onOpenGoals,
                            modifier = Modifier.weight(1f).testTag("quick_action_goals")
                        )
                    }
                }
            }

            // PROGRESS SECTION: Daily target + Weekly focus summary
            item {
                val weekTotalMin = weeklyFocusDays.sumOf { it.focusMinutes }
                LockInCard(modifier = Modifier.fillMaxWidth()) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column {
                            Text(
                                text = "Daily target",
                                style = MaterialTheme.typography.titleMedium,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = "${DateUtils.formatDurationMinutes(todayFocusMin)} of ${DateUtils.formatDurationMinutes(settings.dailyFocusGoalMinutes)}",
                                style = MaterialTheme.typography.bodySmall.tabular(),
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Text(
                            text = "${(dailyGoalProgress * 100).toInt()}%",
                            style = MaterialTheme.typography.titleLarge.tabular(),
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                    Spacer(Modifier.height(10.dp))
                    LinearProgressIndicator(
                        progress = { dailyGoalProgress },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(8.dp)
                            .clip(RoundedCornerShape(100.dp)),
                        color = MaterialTheme.colorScheme.primary,
                        trackColor = ext.elevated,
                        strokeCap = StrokeCap.Round
                    )

                    Spacer(Modifier.height(22.dp))

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.Bottom
                    ) {
                        Column {
                            Text(
                                text = "Weekly focus",
                                style = MaterialTheme.typography.titleMedium,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = if (weekTotalMin == 0) "No completed sessions this week yet"
                                else "${DateUtils.formatDurationMinutes(weekTotalMin)} across 7 days",
                                style = MaterialTheme.typography.bodySmall.tabular(),
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Text(
                            text = "Details",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.primary,
                            modifier = Modifier
                                .clip(RoundedCornerShape(8.dp))
                                .clickable(onClick = onOpenStats)
                                .padding(horizontal = 6.dp, vertical = 4.dp)
                        )
                    }

                    Spacer(Modifier.height(14.dp))

                    MinimalBarChart(
                        entries = weeklyFocusDays.map { day ->
                            BarChartEntry(
                                label = day.shortDay,
                                value = day.focusMinutes.toFloat(),
                                isHighlighted = day.isToday
                            )
                        },
                        height = 104.dp
                    )
                }
            }
        }
    }
}

@Composable
private fun DashboardMetricCard(
    label: String,
    value: String,
    subtitle: String,
    icon: ImageVector,
    accent: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val ext = LocalLockInColors.current
    LockInCard(
        modifier = modifier,
        contentPadding = PaddingValues(15.dp),
        onClick = onClick
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = if (accent) MaterialTheme.colorScheme.primary
                else MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(17.dp)
            )
        }
        Spacer(Modifier.height(10.dp))
        Text(
            text = value,
            style = MaterialTheme.typography.headlineMedium.tabular(),
            color = if (accent) MaterialTheme.colorScheme.primary
            else MaterialTheme.colorScheme.onSurface,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
        Spacer(Modifier.height(2.dp))
        Text(
            text = subtitle,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
private fun QuickActionTile(
    label: String,
    icon: ImageVector,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val ext = LocalLockInColors.current
    Surface(
        modifier = modifier
            .defaultMinSize(minHeight = 76.dp)
            .clip(RoundedCornerShape(18.dp))
            .clickable(onClick = onClick),
        shape = RoundedCornerShape(18.dp),
        color = ext.card,
        border = BorderStroke(1.dp, ext.divider)
    ) {
        Column(
            modifier = Modifier.padding(vertical = 14.dp, horizontal = 6.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Surface(
                shape = CircleShape,
                color = ext.elevated,
                modifier = Modifier.size(34.dp)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = icon,
                        contentDescription = label,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(18.dp)
                    )
                }
            }
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1
            )
        }
    }
}
