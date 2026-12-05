package com.example.ui.focus

import androidx.compose.animation.AnimatedVisibility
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.EditNote
import androidx.compose.material.icons.outlined.Tune
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material.icons.rounded.Timer
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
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
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.database.FocusSessionEntity
import com.example.domain.DateUtils
import com.example.domain.TimerMode
import com.example.domain.TimerState
import com.example.domain.TimerStatus
import com.example.domain.UserSettings
import com.example.focus.CompletedSessionEvent
import com.example.ui.components.EmptyStatePanel
import com.example.ui.components.FocusTimerRing
import com.example.ui.components.LockInCard
import com.example.ui.components.SectionHeader
import com.example.ui.theme.LocalLockInColors
import com.example.ui.theme.tabular
import kotlin.math.roundToInt

private val defaultSubjects = listOf(
    "Deep Work",
    "Mathematics",
    "Coding",
    "Reading",
    "Writing",
    "Science",
    "Languages",
    "Revision"
)

@Composable
fun FocusScreen(
    settings: UserSettings,
    timerState: TimerState,
    recentSessions: List<FocusSessionEntity>,
    completedEvent: CompletedSessionEvent?,
    blockedAppsCount: Int,
    accessibilityEnabled: Boolean,
    bottomPadding: PaddingValues,
    onSelectMode: (TimerMode) -> Unit,
    onStart: (TimerMode?) -> Unit,
    onPause: () -> Unit,
    onResume: () -> Unit,
    onEnd: () -> Unit,
    onUpdateDetails: (subject: String, label: String, notes: String) -> Unit,
    onUpdateDurations: (pomo: Int, shortB: Int, longB: Int, cycles: Int, custom: Int) -> Unit,
    onSetCustomMinutes: (Int) -> Unit,
    onToggleAutoBlock: (Boolean) -> Unit,
    onDismissCompleted: () -> Unit,
    onDeleteSession: (Long) -> Unit,
    onOpenBlocker: () -> Unit
) {
    val ext = LocalLockInColors.current
    var showCustomizeDialog by remember { mutableStateOf(false) }
    var showDetailsDialog by remember { mutableStateOf(false) }
    var showEndConfirmDialog by remember { mutableStateOf(false) }

    val isIdle = timerState.status == TimerStatus.IDLE
    val isRunning = timerState.status == TimerStatus.RUNNING
    val isPaused = timerState.status == TimerStatus.PAUSED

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
            // Header
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column {
                        Text(
                            text = "FOCUS STUDIO",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Text(
                            text = "Focus Timer",
                            style = MaterialTheme.typography.headlineLarge,
                            color = MaterialTheme.colorScheme.onBackground
                        )
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Surface(
                            shape = CircleShape,
                            color = ext.card,
                            border = BorderStroke(1.dp, ext.divider)
                        ) {
                            IconButton(
                                onClick = { showDetailsDialog = true },
                                modifier = Modifier
                                    .size(44.dp)
                                    .defaultMinSize(48.dp, 48.dp)
                                    .testTag("focus_notes_button")
                            ) {
                                Icon(
                                    Icons.Outlined.EditNote,
                                    contentDescription = "Session label and notes",
                                    tint = MaterialTheme.colorScheme.onSurface
                                )
                            }
                        }
                        Surface(
                            shape = CircleShape,
                            color = ext.card,
                            border = BorderStroke(1.dp, ext.divider)
                        ) {
                            IconButton(
                                onClick = { showCustomizeDialog = true },
                                modifier = Modifier
                                    .size(44.dp)
                                    .defaultMinSize(48.dp, 48.dp)
                                    .testTag("focus_customize_button")
                            ) {
                                Icon(
                                    Icons.Outlined.Tune,
                                    contentDescription = "Customize durations",
                                    tint = MaterialTheme.colorScheme.onSurface
                                )
                            }
                        }
                    }
                }
            }

            // Session completed celebration banner
            item {
                AnimatedVisibility(visible = completedEvent != null) {
                    completedEvent?.let { ev ->
                        LockInCard(
                            containerColor = ext.accentMuted,
                            borderColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.45f),
                            contentPadding = PaddingValues(16.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Row(
                                    modifier = Modifier.weight(1f),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    Icon(
                                        Icons.Rounded.CheckCircle,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.primary
                                    )
                                    Column {
                                        Text(
                                            text = "${ev.mode.label} complete · ${DateUtils.formatDurationSeconds(ev.actualDurationSec)}",
                                            style = MaterialTheme.typography.titleSmall.tabular(),
                                            color = MaterialTheme.colorScheme.primary
                                        )
                                        Text(
                                            text = "Recorded under ${ev.subject}",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurface
                                        )
                                    }
                                }
                                IconButton(
                                    onClick = onDismissCompleted,
                                    modifier = Modifier.defaultMinSize(48.dp, 48.dp)
                                ) {
                                    Icon(
                                        Icons.Rounded.Close,
                                        contentDescription = "Dismiss",
                                        tint = MaterialTheme.colorScheme.onSurface
                                    )
                                }
                            }
                            Spacer(Modifier.height(10.dp))
                            FilledTonalButton(
                                onClick = {
                                    onDismissCompleted()
                                    onStart(ev.suggestedNextMode)
                                },
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier.defaultMinSize(minHeight = 48.dp)
                            ) {
                                Text("Start ${ev.suggestedNextMode.label}")
                            }
                        }
                    }
                }
            }

            // Mode selector row
            item {
                LazyRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    items(TimerMode.entries) { mode ->
                        val selected = timerState.mode == mode
                        Surface(
                            modifier = Modifier
                                .defaultMinSize(minHeight = 44.dp)
                                .clip(RoundedCornerShape(100.dp))
                                .clickable(enabled = isIdle) { onSelectMode(mode) }
                                .testTag("timer_mode_${mode.name.lowercase()}"),
                            shape = RoundedCornerShape(100.dp),
                            color = when {
                                selected -> MaterialTheme.colorScheme.primary
                                isIdle -> ext.card
                                else -> ext.secondaryBackground
                            },
                            border = BorderStroke(
                                1.dp,
                                if (selected) MaterialTheme.colorScheme.primary else ext.divider
                            )
                        ) {
                            Box(
                                contentAlignment = Alignment.Center,
                                modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp)
                            ) {
                                Text(
                                    text = mode.label,
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                                    color = when {
                                        selected -> MaterialTheme.colorScheme.onPrimary
                                        isIdle -> MaterialTheme.colorScheme.onSurface
                                        else -> MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.5f)
                                    }
                                )
                            }
                        }
                    }
                }
            }

            // Main Timer Ring Card
            item {
                LockInCard(
                    modifier = Modifier.fillMaxWidth(),
                    contentPadding = PaddingValues(horizontal = 20.dp, vertical = 28.dp)
                ) {
                    Column(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        // Pomodoro cycle dots
                        if (timerState.mode == TimerMode.POMODORO ||
                            timerState.mode == TimerMode.SHORT_BREAK ||
                            timerState.mode == TimerMode.LONG_BREAK
                        ) {
                            val totalDots = timerState.sessionsBeforeLongBreak.coerceIn(2, 8)
                            val filled = timerState.completedPomodorosInCycle % totalDots
                            Row(
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                repeat(totalDots) { idx ->
                                    val lit = idx < filled ||
                                        (timerState.mode == TimerMode.LONG_BREAK)
                                    Box(
                                        modifier = Modifier
                                            .size(width = if (lit) 18.dp else 7.dp, height = 7.dp)
                                            .clip(CircleShape)
                                            .background(
                                                if (lit) MaterialTheme.colorScheme.primary else ext.elevated
                                            )
                                    )
                                }
                                Spacer(Modifier.width(6.dp))
                                Text(
                                    text = "${filled}/$totalDots cycle",
                                    style = MaterialTheme.typography.labelSmall.tabular(),
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            Spacer(Modifier.height(16.dp))
                        }

                        FocusTimerRing(
                            progress = timerState.progress,
                            isRunning = isRunning,
                            isBreak = !timerState.mode.isFocusType,
                            strokeWidth = 13.dp,
                            modifier = Modifier.size(264.dp)
                        ) {
                            Column(
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Text(
                                    text = timerState.mode.label.uppercase(),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = if (!timerState.mode.isFocusType) ext.info
                                    else MaterialTheme.colorScheme.primary
                                )
                                Text(
                                    text = DateUtils.formatTimerClock(timerState.displaySeconds),
                                    style = MaterialTheme.typography.displayLarge.tabular(),
                                    color = MaterialTheme.colorScheme.onSurface,
                                    modifier = Modifier.testTag("focus_timer_display")
                                )
                                Text(
                                    text = timerState.subject,
                                    style = MaterialTheme.typography.titleSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                if (timerState.label.isNotBlank()) {
                                    Text(
                                        text = timerState.label,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.8f),
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                                if (timerState.mode != TimerMode.STOPWATCH && !isIdle) {
                                    Text(
                                        text = "${(timerState.progress * 100).toInt()}% elapsed",
                                        style = MaterialTheme.typography.labelSmall.tabular(),
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                        }

                        // Quick Custom Duration Slider when Custom & Idle
                        if (timerState.mode == TimerMode.CUSTOM && isIdle) {
                            Spacer(Modifier.height(16.dp))
                            var sliderMin by remember(settings.customCountdownMinutes) {
                                mutableIntStateOf(settings.customCountdownMinutes)
                            }
                            Column(modifier = Modifier.fillMaxWidth()) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Text(
                                        "Custom duration",
                                        style = MaterialTheme.typography.labelMedium,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                    Text(
                                        DateUtils.formatDurationMinutes(sliderMin),
                                        style = MaterialTheme.typography.labelLarge.tabular(),
                                        color = MaterialTheme.colorScheme.primary
                                    )
                                }
                                Slider(
                                    value = sliderMin.toFloat(),
                                    onValueChange = {
                                        val snapped = ((it / 5f).roundToInt() * 5).coerceIn(5, 180)
                                        sliderMin = snapped
                                        onSetCustomMinutes(snapped)
                                    },
                                    valueRange = 5f..180f,
                                    modifier = Modifier.testTag("custom_duration_slider")
                                )
                            }
                        }

                        Spacer(Modifier.height(22.dp))

                        // Timer Controls
                        if (isIdle) {
                            Button(
                                onClick = { onStart(null) },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(56.dp)
                                    .testTag("focus_start_button"),
                                shape = RoundedCornerShape(18.dp),
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = if (timerState.mode.isFocusType) {
                                        MaterialTheme.colorScheme.primary
                                    } else ext.info,
                                    contentColor = MaterialTheme.colorScheme.onPrimary
                                )
                            ) {
                                Icon(Icons.Rounded.PlayArrow, contentDescription = null)
                                Spacer(Modifier.width(8.dp))
                                Text(
                                    text = if (timerState.mode.isFocusType) "Start ${timerState.mode.label}"
                                    else "Start ${timerState.mode.label}",
                                    style = MaterialTheme.typography.labelLarge,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        } else {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                Button(
                                    onClick = { if (isRunning) onPause() else onResume() },
                                    modifier = Modifier
                                        .weight(1.3f)
                                        .height(54.dp)
                                        .testTag("focus_pause_resume_button"),
                                    shape = RoundedCornerShape(16.dp)
                                ) {
                                    Icon(
                                        imageVector = if (isRunning) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                                        contentDescription = null
                                    )
                                    Spacer(Modifier.width(8.dp))
                                    Text(
                                        text = if (isRunning) "Pause" else "Resume",
                                        style = MaterialTheme.typography.labelLarge,
                                        fontWeight = FontWeight.Bold
                                    )
                                }
                                OutlinedButton(
                                    onClick = { showEndConfirmDialog = true },
                                    modifier = Modifier
                                        .weight(1f)
                                        .height(54.dp)
                                        .testTag("focus_end_button"),
                                    shape = RoundedCornerShape(16.dp),
                                    border = BorderStroke(1.dp, ext.divider)
                                ) {
                                    Icon(Icons.Rounded.Stop, contentDescription = null)
                                    Spacer(Modifier.width(6.dp))
                                    Text(if (timerState.mode == TimerMode.STOPWATCH) "Finish" else "End")
                                }
                            }
                        }
                    }
                }
            }

            // Subject quick chips
            item {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    SectionHeader(
                        title = "Subject",
                        actionText = if (timerState.notes.isNotBlank() || timerState.label.isNotBlank()) "Edit note" else "Add note",
                        onAction = { showDetailsDialog = true }
                    )
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        items(defaultSubjects) { subj ->
                            val active = timerState.subject.equals(subj, ignoreCase = true)
                            Surface(
                                modifier = Modifier
                                    .defaultMinSize(minHeight = 42.dp)
                                    .clip(RoundedCornerShape(12.dp))
                                    .clickable {
                                        onUpdateDetails(subj, timerState.label, timerState.notes)
                                    }
                                    .testTag("subject_chip_${subj.lowercase().replace(" ", "_")}"),
                                shape = RoundedCornerShape(12.dp),
                                color = if (active) ext.accentMuted else ext.card,
                                border = BorderStroke(
                                    1.dp,
                                    if (active) MaterialTheme.colorScheme.primary else ext.divider
                                )
                            ) {
                                Box(
                                    contentAlignment = Alignment.Center,
                                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 9.dp)
                                ) {
                                    Text(
                                        text = subj,
                                        style = MaterialTheme.typography.labelMedium,
                                        color = if (active) MaterialTheme.colorScheme.primary
                                        else MaterialTheme.colorScheme.onSurface
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // Auto-block during focus link card
            item {
                LockInCard(
                    modifier = Modifier.fillMaxWidth(),
                    contentPadding = PaddingValues(16.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(
                            modifier = Modifier
                                .weight(1f)
                                .clickable(onClick = onOpenBlocker),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = if (settings.autoBlockDuringFocus) ext.accentMuted else ext.elevated,
                                modifier = Modifier.size(40.dp)
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Icon(
                                        Icons.Rounded.Shield,
                                        contentDescription = null,
                                        tint = if (settings.autoBlockDuringFocus) MaterialTheme.colorScheme.primary
                                        else MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier.size(20.dp)
                                    )
                                }
                            }
                            Column {
                                Text(
                                    text = "Auto-block distracting apps",
                                    style = MaterialTheme.typography.titleMedium,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                Text(
                                    text = when {
                                        !accessibilityEnabled -> "Enable Accessibility service in Block tab"
                                        blockedAppsCount == 0 -> "No apps selected yet · Tap to choose"
                                        else -> "$blockedAppsCount apps blocked while focus runs"
                                    },
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                        Switch(
                            checked = settings.autoBlockDuringFocus,
                            onCheckedChange = onToggleAutoBlock,
                            modifier = Modifier.testTag("focus_autoblock_switch")
                        )
                    }
                }
            }

            // Recent Session History
            item {
                SectionHeader(title = "Recent sessions")
            }

            if (recentSessions.isEmpty()) {
                item {
                    EmptyStatePanel(
                        icon = Icons.Rounded.Timer,
                        title = "No sessions logged yet",
                        subtitle = "Complete a focus block or stopwatch session (1+ minute) to record real progress here."
                    )
                }
            } else {
                item {
                    LockInCard(contentPadding = PaddingValues(vertical = 4.dp)) {
                        recentSessions.take(15).forEachIndexed { idx, session ->
                            SessionHistoryRow(
                                session = session,
                                onDelete = { onDeleteSession(session.id) }
                            )
                            if (idx < minOf(recentSessions.size, 15) - 1) {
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

    if (showEndConfirmDialog) {
        val isSw = timerState.mode == TimerMode.STOPWATCH
        val willRecord = isSw && timerState.elapsedSec >= 60L
        AlertDialog(
            onDismissRequest = { showEndConfirmDialog = false },
            title = { Text(if (isSw) "Finish stopwatch?" else "End session early?") },
            text = {
                Text(
                    when {
                        willRecord -> "Elapsed time (${DateUtils.formatDurationSeconds(timerState.elapsedSec)}) will be saved as a completed focus session."
                        isSw -> "Sessions shorter than 1 minute are not added to productivity statistics."
                        else -> "Incomplete countdowns are marked ended early and are excluded from completed focus totals."
                    }
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        showEndConfirmDialog = false
                        onEnd()
                    },
                    modifier = Modifier.testTag("confirm_end_session_button")
                ) {
                    Text(if (willRecord) "Save & Finish" else "End Session")
                }
            },
            dismissButton = {
                TextButton(onClick = { showEndConfirmDialog = false }) { Text("Keep going") }
            }
        )
    }

    if (showDetailsDialog) {
        SessionDetailsDialog(
            initialSubject = timerState.subject,
            initialLabel = timerState.label,
            initialNotes = timerState.notes,
            onDismiss = { showDetailsDialog = false },
            onSave = { s, l, n ->
                onUpdateDetails(s, l, n)
                showDetailsDialog = false
            }
        )
    }

    if (showCustomizeDialog) {
        CustomizeDurationsDialog(
            settings = settings,
            onDismiss = { showCustomizeDialog = false },
            onSave = { p, sb, lb, cy, cu ->
                onUpdateDurations(p, sb, lb, cy, cu)
                showCustomizeDialog = false
            }
        )
    }
}

@Composable
private fun SessionHistoryRow(
    session: FocusSessionEntity,
    onDelete: () -> Unit
) {
    val ext = LocalLockInColors.current
    val modeLabel = runCatching { TimerMode.valueOf(session.mode).label }.getOrDefault(session.mode)
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text(
                    text = session.subject,
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Surface(
                    shape = RoundedCornerShape(6.dp),
                    color = if (session.isCompleted) ext.accentMuted else ext.elevated
                ) {
                    Text(
                        text = if (session.isCompleted) modeLabel else "Ended early",
                        style = MaterialTheme.typography.labelSmall,
                        color = if (session.isCompleted) MaterialTheme.colorScheme.primary
                        else MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                    )
                }
            }
            if (session.label.isNotBlank()) {
                Text(
                    text = session.label,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            if (session.notes.isNotBlank()) {
                Text(
                    text = session.notes,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Text(
                text = "${DateUtils.shortDateLabel(session.completedAtMillis)} · ${DateUtils.formatClockTime(session.completedAtMillis)}",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                text = DateUtils.formatDurationSeconds(session.actualDurationSec),
                style = MaterialTheme.typography.titleMedium.tabular(),
                color = if (session.isCompleted) MaterialTheme.colorScheme.onSurface
                else MaterialTheme.colorScheme.onSurfaceVariant
            )
            IconButton(
                onClick = onDelete,
                modifier = Modifier.defaultMinSize(48.dp, 48.dp)
            ) {
                Icon(
                    imageVector = Icons.Outlined.DeleteOutline,
                    contentDescription = "Delete session",
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(18.dp)
                )
            }
        }
    }
}

@Composable
private fun SessionDetailsDialog(
    initialSubject: String,
    initialLabel: String,
    initialNotes: String,
    onDismiss: () -> Unit,
    onSave: (String, String, String) -> Unit
) {
    var subject by remember { mutableStateOf(initialSubject) }
    var label by remember { mutableStateOf(initialLabel) }
    var notes by remember { mutableStateOf(initialNotes) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Session details") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                OutlinedTextField(
                    value = subject,
                    onValueChange = { subject = it },
                    label = { Text("Subject") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("session_subject_input")
                )
                OutlinedTextField(
                    value = label,
                    onValueChange = { label = it },
                    label = { Text("Custom label (optional)") },
                    placeholder = { Text("e.g. Chapter 4 problem set") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("session_label_input")
                )
                OutlinedTextField(
                    value = notes,
                    onValueChange = { notes = it },
                    label = { Text("Notes (optional)") },
                    minLines = 2,
                    maxLines = 4,
                    modifier = Modifier.fillMaxWidth().testTag("session_notes_input")
                )
            }
        },
        confirmButton = {
            Button(onClick = { onSave(subject, label, notes) }) { Text("Save") }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}

@Composable
fun CustomizeDurationsDialog(
    settings: UserSettings,
    onDismiss: () -> Unit,
    onSave: (pomo: Int, shortB: Int, longB: Int, cycles: Int, custom: Int) -> Unit
) {
    var pomo by remember { mutableIntStateOf(settings.pomodoroFocusMinutes) }
    var shortB by remember { mutableIntStateOf(settings.shortBreakMinutes) }
    var longB by remember { mutableIntStateOf(settings.longBreakMinutes) }
    var cycles by remember { mutableIntStateOf(settings.sessionsBeforeLongBreak) }
    var custom by remember { mutableIntStateOf(settings.customCountdownMinutes) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Timer durations") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                DurationSliderRow("Pomodoro focus", pomo, 5..90, "min") { pomo = it }
                DurationSliderRow("Short break", shortB, 1..30, "min") { shortB = it }
                DurationSliderRow("Long break", longB, 5..60, "min") { longB = it }
                DurationSliderRow("Focus blocks / long break", cycles, 2..6, "blocks") { cycles = it }
                DurationSliderRow("Custom countdown", custom, 5..180, "min") { custom = it }
            }
        },
        confirmButton = {
            Button(
                onClick = { onSave(pomo, shortB, longB, cycles, custom) },
                modifier = Modifier.testTag("save_durations_button")
            ) {
                Text("Save")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}

@Composable
private fun DurationSliderRow(
    label: String,
    value: Int,
    range: IntRange,
    unit: String,
    onChange: (Int) -> Unit
) {
    Column {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(label, style = MaterialTheme.typography.bodySmall)
            Text(
                "$value $unit",
                style = MaterialTheme.typography.labelLarge.tabular(),
                color = MaterialTheme.colorScheme.primary
            )
        }
        Slider(
            value = value.toFloat(),
            onValueChange = { onChange(it.roundToInt().coerceIn(range.first, range.last)) },
            valueRange = range.first.toFloat()..range.last.toFloat()
        )
    }
}
