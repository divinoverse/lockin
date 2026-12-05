package com.example.ui.profile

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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Flag
import androidx.compose.material.icons.rounded.Layers
import androidx.compose.material.icons.rounded.LocalFireDepartment
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.Timer
import androidx.compose.material.icons.rounded.Verified
import androidx.compose.material.icons.rounded.WorkspacePremium
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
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
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.LockInRepository
import com.example.database.AchievementEntity
import com.example.database.HabitCompletionEntity
import com.example.database.HabitEntity
import com.example.domain.DateUtils
import com.example.domain.UserSettings
import com.example.ui.components.AnimatedStreakPill
import com.example.ui.components.EmptyStatePanel
import com.example.ui.components.LockInCard
import com.example.ui.components.SectionHeader
import com.example.ui.theme.LocalLockInColors
import com.example.ui.theme.tabular
import java.util.Locale
import kotlin.math.roundToInt

@Composable
fun ProfileScreen(
    settings: UserSettings,
    streakDays: Int,
    totalFocusSeconds: Long,
    totalCompletedSessions: Int,
    todayFocusSeconds: Long,
    weeklyFocusMinutes: Int,
    habits: List<HabitEntity>,
    habitCompletions: List<HabitCompletionEntity>,
    achievements: List<AchievementEntity>,
    bottomPadding: PaddingValues,
    onOpenSettings: () -> Unit,
    onUpdateGoals: (dailyMin: Int, weeklyMin: Int) -> Unit,
    onSaveHabit: (HabitEntity) -> Unit,
    onDeleteHabit: (Long) -> Unit,
    onToggleHabit: (Long, String) -> Unit
) {
    val ext = LocalLockInColors.current
    var showHabitDialog by remember { mutableStateOf(false) }
    var editingHabit by remember { mutableStateOf<HabitEntity?>(null) }
    var showGoalsDialog by remember { mutableStateOf(false) }

    val totalHoursText = remember(totalFocusSeconds) {
        val hours = totalFocusSeconds.toDouble() / 3600.0
        if (hours < 10.0) String.format(Locale.US, "%.1fh", hours)
        else String.format(Locale.US, "%.0fh", hours)
    }

    val last7Days = remember {
        (6 downTo 0).map { offset ->
            DateUtils.dateKeyDaysAgo(offset) to DateUtils.shortDayLabel(offset).first().toString()
        }
    }
    val todayKey = DateUtils.dateKeyFor()
    val unlockedCount = remember(achievements) { achievements.count { it.isUnlocked } }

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
                            text = "PROFILE & HABITS",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Text(
                            text = settings.userDisplayName.ifBlank { "Your Space" },
                            style = MaterialTheme.typography.headlineLarge,
                            color = MaterialTheme.colorScheme.onBackground
                        )
                    }
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = ext.card,
                        border = BorderStroke(1.dp, ext.divider)
                    ) {
                        Row(
                            modifier = Modifier
                                .defaultMinSize(minHeight = 44.dp)
                                .clickable(onClick = onOpenSettings)
                                .padding(horizontal = 12.dp, vertical = 8.dp)
                                .testTag("profile_settings_button"),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Icon(
                                Icons.Rounded.Settings,
                                contentDescription = "Settings",
                                modifier = Modifier.size(18.dp)
                            )
                            Text("Settings", style = MaterialTheme.typography.labelLarge)
                        }
                    }
                }
            }

            // Hero Summary Card
            item {
                LockInCard(contentPadding = PaddingValues(20.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Surface(
                                shape = CircleShape,
                                color = ext.accentMuted,
                                modifier = Modifier.size(48.dp)
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Text(
                                        text = settings.userDisplayName.firstOrNull()?.uppercase() ?: "L",
                                        style = MaterialTheme.typography.headlineSmall,
                                        color = MaterialTheme.colorScheme.primary
                                    )
                                }
                            }
                            Column {
                                Text(
                                    text = "LOCKIn Local Profile",
                                    style = MaterialTheme.typography.titleMedium
                                )
                                Text(
                                    text = "Offline-first · No account required",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                        AnimatedStreakPill(streakDays = streakDays)
                    }

                    Spacer(Modifier.height(20.dp))

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        ProfileStatColumn("Total focus", totalHoursText, Modifier.weight(1f))
                        ProfileStatColumn("Sessions", totalCompletedSessions.toString(), Modifier.weight(1f))
                        ProfileStatColumn("Badges", "$unlockedCount/${achievements.size}", Modifier.weight(1f))
                    }
                }
            }

            // Study Goals Card
            item {
                val todayMin = (todayFocusSeconds / 60L).toInt()
                val dailyPct = (todayMin.toFloat() / settings.dailyFocusGoalMinutes.coerceAtLeast(1)).coerceIn(0f, 1f)
                val weeklyPct = (weeklyFocusMinutes.toFloat() / settings.weeklyFocusGoalMinutes.coerceAtLeast(1)).coerceIn(0f, 1f)

                LockInCard {
                    SectionHeader(
                        title = "Study goals",
                        actionText = "Edit",
                        onAction = { showGoalsDialog = true }
                    )
                    Spacer(Modifier.height(14.dp))
                    GoalProgressBar(
                        label = "Daily target",
                        detail = "${DateUtils.formatDurationMinutes(todayMin)} / ${DateUtils.formatDurationMinutes(settings.dailyFocusGoalMinutes)}",
                        progress = dailyPct
                    )
                    Spacer(Modifier.height(14.dp))
                    GoalProgressBar(
                        label = "Weekly target",
                        detail = "${DateUtils.formatDurationMinutes(weeklyFocusMinutes)} / ${DateUtils.formatDurationMinutes(settings.weeklyFocusGoalMinutes)}",
                        progress = weeklyPct
                    )
                }
            }

            // HABITS SECTION
            item {
                SectionHeader(
                    title = "Habits",
                    actionText = "+ New habit",
                    onAction = {
                        editingHabit = null
                        showHabitDialog = true
                    }
                )
            }

            if (habits.isEmpty()) {
                item {
                    EmptyStatePanel(
                        icon = Icons.Rounded.Flag,
                        title = "Build consistent focus habits",
                        subtitle = "Create daily or weekly commitments like \"Study for 2 hours\", \"Avoid social media before noon\", or \"Complete 4 Pomodoros\".",
                        actionLabel = "Add first habit",
                        onAction = {
                            editingHabit = null
                            showHabitDialog = true
                        }
                    )
                }
            } else {
                items(habits, key = { it.id }) { habit ->
                    val datesForHabit = remember(habitCompletions, habit.id) {
                        habitCompletions.filter { it.habitId == habit.id && it.isCompleted }
                            .map { it.dateKey }.toSet()
                    }
                    val doneToday = datesForHabit.contains(todayKey)
                    val habitStreak = remember(datesForHabit) {
                        LockInRepository.computeStreak(datesForHabit.sortedDescending())
                    }

                    LockInCard(
                        contentPadding = PaddingValues(16.dp),
                        borderColor = if (doneToday) MaterialTheme.colorScheme.primary.copy(alpha = 0.4f) else ext.divider
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Surface(
                                modifier = Modifier
                                    .size(44.dp)
                                    .defaultMinSize(48.dp, 48.dp)
                                    .clip(CircleShape)
                                    .clickable { onToggleHabit(habit.id, todayKey) }
                                    .testTag("habit_toggle_${habit.id}"),
                                shape = CircleShape,
                                color = if (doneToday) MaterialTheme.colorScheme.primary else ext.elevated
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Icon(
                                        imageVector = Icons.Rounded.Check,
                                        contentDescription = "Mark ${habit.title} complete",
                                        tint = if (doneToday) MaterialTheme.colorScheme.onPrimary
                                        else MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier.size(20.dp)
                                    )
                                }
                            }
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = habit.title,
                                    style = MaterialTheme.typography.titleMedium,
                                    color = MaterialTheme.colorScheme.onSurface,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = "${habit.category} · ${habit.targetPerWeek}x/week" +
                                        if (habitStreak > 0) " · ${habitStreak}d streak" else "",
                                    style = MaterialTheme.typography.bodySmall.tabular(),
                                    color = if (habitStreak > 0) MaterialTheme.colorScheme.primary
                                    else MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            IconButton(
                                onClick = {
                                    editingHabit = habit
                                    showHabitDialog = true
                                },
                                modifier = Modifier.defaultMinSize(48.dp, 48.dp)
                            ) {
                                Icon(
                                    Icons.Outlined.Edit,
                                    contentDescription = "Edit habit",
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                            IconButton(
                                onClick = { onDeleteHabit(habit.id) },
                                modifier = Modifier.defaultMinSize(48.dp, 48.dp)
                            ) {
                                Icon(
                                    Icons.Outlined.DeleteOutline,
                                    contentDescription = "Delete habit",
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                        }

                        if (habit.description.isNotBlank()) {
                            Spacer(Modifier.height(6.dp))
                            Text(
                                text = habit.description,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }

                        Spacer(Modifier.height(12.dp))
                        // 7-day interactive weekly calendar strip
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            last7Days.forEach { (dateKey, letter) ->
                                val completed = datesForHabit.contains(dateKey)
                                val isToday = dateKey == todayKey
                                Column(
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.spacedBy(4.dp),
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(10.dp))
                                        .clickable { onToggleHabit(habit.id, dateKey) }
                                        .padding(horizontal = 6.dp, vertical = 4.dp)
                                ) {
                                    Text(
                                        text = letter,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = if (isToday) MaterialTheme.colorScheme.onSurface
                                        else MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                    Box(
                                        modifier = Modifier
                                            .size(22.dp)
                                            .clip(CircleShape)
                                            .background(
                                                if (completed) MaterialTheme.colorScheme.primary
                                                else ext.elevated
                                            ),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        if (completed) {
                                            Icon(
                                                Icons.Rounded.Check,
                                                contentDescription = null,
                                                tint = MaterialTheme.colorScheme.onPrimary,
                                                modifier = Modifier.size(13.dp)
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // ACHIEVEMENTS COLLECTION
            item {
                SectionHeader(title = "Achievements ($unlockedCount/${achievements.size})")
            }

            item {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    achievements.chunked(2).forEach { pair ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            pair.forEach { ach ->
                                AchievementBadgeCard(ach, Modifier.weight(1f))
                            }
                            if (pair.size == 1) Spacer(Modifier.weight(1f))
                        }
                    }
                }
            }
        }
    }

    if (showHabitDialog) {
        HabitEditorDialog(
            initial = editingHabit,
            onDismiss = { showHabitDialog = false },
            onSave = { h ->
                onSaveHabit(h)
                showHabitDialog = false
            }
        )
    }

    if (showGoalsDialog) {
        GoalsEditorDialog(
            initialDaily = settings.dailyFocusGoalMinutes,
            initialWeekly = settings.weeklyFocusGoalMinutes,
            onDismiss = { showGoalsDialog = false },
            onSave = { d, w ->
                onUpdateGoals(d, w)
                showGoalsDialog = false
            }
        )
    }
}

@Composable
private fun ProfileStatColumn(label: String, value: String, modifier: Modifier = Modifier) {
    Column(modifier = modifier, horizontalAlignment = Alignment.Start) {
        Text(
            text = value,
            style = MaterialTheme.typography.headlineMedium.tabular(),
            color = MaterialTheme.colorScheme.onSurface
        )
        Text(
            text = label,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

@Composable
private fun GoalProgressBar(label: String, detail: String, progress: Float) {
    val ext = LocalLockInColors.current
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(label, style = MaterialTheme.typography.bodyMedium)
            Text(
                detail,
                style = MaterialTheme.typography.labelMedium.tabular(),
                color = MaterialTheme.colorScheme.primary
            )
        }
        LinearProgressIndicator(
            progress = { progress },
            modifier = Modifier
                .fillMaxWidth()
                .height(8.dp)
                .clip(RoundedCornerShape(100.dp)),
            color = MaterialTheme.colorScheme.primary,
            trackColor = ext.elevated,
            strokeCap = StrokeCap.Round
        )
    }
}

@Composable
private fun AchievementBadgeCard(ach: AchievementEntity, modifier: Modifier = Modifier) {
    val ext = LocalLockInColors.current
    val progress = (ach.currentValue.toFloat() / ach.targetValue.coerceAtLeast(1).toFloat()).coerceIn(0f, 1f)
    LockInCard(
        modifier = modifier,
        containerColor = if (ach.isUnlocked) ext.card else ext.secondaryBackground,
        borderColor = if (ach.isUnlocked) MaterialTheme.colorScheme.primary.copy(alpha = 0.45f) else ext.divider,
        contentPadding = PaddingValues(14.dp),
        cornerRadius = 18.dp
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Surface(
                shape = CircleShape,
                color = if (ach.isUnlocked) ext.accentMuted else ext.elevated,
                modifier = Modifier.size(36.dp)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = if (ach.isUnlocked) iconForKey(ach.iconKey) else Icons.Rounded.Lock,
                        contentDescription = null,
                        tint = if (ach.isUnlocked) MaterialTheme.colorScheme.primary
                        else MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(18.dp)
                    )
                }
            }
            Text(
                text = "${ach.currentValue}/${ach.targetValue}",
                style = MaterialTheme.typography.labelSmall.tabular(),
                color = if (ach.isUnlocked) MaterialTheme.colorScheme.primary
                else MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        Spacer(Modifier.height(10.dp))
        Text(
            text = ach.title,
            style = MaterialTheme.typography.titleSmall,
            color = MaterialTheme.colorScheme.onSurface,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
        Spacer(Modifier.height(2.dp))
        Text(
            text = ach.description,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis
        )
        Spacer(Modifier.height(10.dp))
        LinearProgressIndicator(
            progress = { progress },
            modifier = Modifier
                .fillMaxWidth()
                .height(4.dp)
                .clip(RoundedCornerShape(100.dp)),
            color = if (ach.isUnlocked) MaterialTheme.colorScheme.primary
            else MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.4f),
            trackColor = ext.elevated,
            strokeCap = StrokeCap.Round
        )
    }
}

private fun iconForKey(key: String): ImageVector = when (key) {
    "bolt" -> Icons.Rounded.Bolt
    "timer" -> Icons.Rounded.Timer
    "layers" -> Icons.Rounded.Layers
    "schedule" -> Icons.Rounded.Schedule
    "workspace_premium" -> Icons.Rounded.WorkspacePremium
    "local_fire_department" -> Icons.Rounded.LocalFireDepartment
    "verified" -> Icons.Rounded.Verified
    "shield" -> Icons.Rounded.Shield
    else -> Icons.Rounded.CheckCircle
}

@Composable
private fun HabitEditorDialog(
    initial: HabitEntity?,
    onDismiss: () -> Unit,
    onSave: (HabitEntity) -> Unit
) {
    val ext = LocalLockInColors.current
    var title by remember { mutableStateOf(initial?.title ?: "") }
    var description by remember { mutableStateOf(initial?.description ?: "") }
    var category by remember { mutableStateOf(initial?.category ?: "Study") }
    var targetPerWeek by remember { mutableIntStateOf(initial?.targetPerWeek ?: 7) }
    val categories = listOf("Study", "Wellbeing", "Reading", "Coding", "Routine")

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (initial == null) "New habit" else "Edit habit") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                OutlinedTextField(
                    value = title,
                    onValueChange = { title = it },
                    label = { Text("Habit title") },
                    placeholder = { Text("e.g. Complete 4 focus sessions") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("habit_title_input")
                )
                OutlinedTextField(
                    value = description,
                    onValueChange = { description = it },
                    label = { Text("Note (optional)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    categories.take(4).forEach { cat ->
                        val active = category == cat
                        Surface(
                            modifier = Modifier
                                .clip(RoundedCornerShape(8.dp))
                                .clickable { category = cat },
                            shape = RoundedCornerShape(8.dp),
                            color = if (active) ext.accentMuted else ext.elevated
                        ) {
                            Text(
                                text = cat,
                                style = MaterialTheme.typography.labelSmall,
                                color = if (active) MaterialTheme.colorScheme.primary
                                else MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.padding(horizontal = 9.dp, vertical = 6.dp)
                            )
                        }
                    }
                }
                Column {
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text("Weekly frequency", style = MaterialTheme.typography.bodySmall)
                        Text(
                            "$targetPerWeek days / week",
                            style = MaterialTheme.typography.labelLarge.tabular(),
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                    Slider(
                        value = targetPerWeek.toFloat(),
                        onValueChange = { targetPerWeek = it.roundToInt().coerceIn(1, 7) },
                        valueRange = 1f..7f
                    )
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    onSave(
                        HabitEntity(
                            id = initial?.id ?: 0L,
                            title = title.trim(),
                            description = description.trim(),
                            category = category,
                            targetPerWeek = targetPerWeek
                        )
                    )
                },
                enabled = title.trim().isNotEmpty(),
                modifier = Modifier.testTag("save_habit_button")
            ) {
                Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(4.dp))
                Text("Save")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}

@Composable
private fun GoalsEditorDialog(
    initialDaily: Int,
    initialWeekly: Int,
    onDismiss: () -> Unit,
    onSave: (Int, Int) -> Unit
) {
    var daily by remember { mutableIntStateOf(initialDaily) }
    var weekly by remember { mutableIntStateOf(initialWeekly) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Study goals") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
                Column {
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text("Daily focus target", style = MaterialTheme.typography.bodySmall)
                        Text(
                            DateUtils.formatDurationMinutes(daily),
                            style = MaterialTheme.typography.labelLarge.tabular(),
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                    Slider(
                        value = daily.toFloat(),
                        onValueChange = { daily = ((it / 15f).roundToInt() * 15).coerceIn(15, 480) },
                        valueRange = 15f..480f
                    )
                }
                Column {
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text("Weekly focus target", style = MaterialTheme.typography.bodySmall)
                        Text(
                            DateUtils.formatDurationMinutes(weekly),
                            style = MaterialTheme.typography.labelLarge.tabular(),
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                    Slider(
                        value = weekly.toFloat(),
                        onValueChange = { weekly = ((it / 30f).roundToInt() * 30).coerceIn(60, 2400) },
                        valueRange = 60f..2400f
                    )
                }
            }
        },
        confirmButton = {
            Button(onClick = { onSave(daily, weekly) }) { Text("Save") }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}
