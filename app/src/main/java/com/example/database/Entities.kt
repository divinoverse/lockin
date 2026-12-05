package com.example.database

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(
    tableName = "focus_sessions",
    indices = [
        Index(value = ["sessionUuid"], unique = true),
        Index(value = ["dateKey"]),
        Index(value = ["startedAtMillis"])
    ]
)
data class FocusSessionEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val sessionUuid: String,
    val mode: String, // TimerMode name
    val subject: String,
    val label: String = "",
    val notes: String = "",
    val plannedDurationSec: Long,
    val actualDurationSec: Long,
    val isCompleted: Boolean,
    val startedAtMillis: Long,
    val completedAtMillis: Long,
    val dateKey: String // yyyy-MM-dd
)

@Entity(
    tableName = "blocked_apps",
    indices = [Index(value = ["groupName"])]
)
data class BlockedAppEntity(
    @PrimaryKey val packageName: String,
    val appName: String,
    val groupName: String = "General",
    val isBlocked: Boolean = true,
    val isDistracting: Boolean = true,
    val updatedAtMillis: Long = System.currentTimeMillis()
)

@Entity(tableName = "blocking_schedules")
data class BlockingScheduleEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val name: String,
    val startMinuteOfDay: Int, // 0..1439
    val endMinuteOfDay: Int,   // 0..1439 (if < start, spans midnight)
    val weekdaysMask: Int,     // bit 0 = Mon .. bit 6 = Sun
    val isEnabled: Boolean = true,
    val blockApps: Boolean = true,
    val blockWebsites: Boolean = false,
    val groupFilter: String = "All",
    val createdAtMillis: Long = System.currentTimeMillis()
)

@Entity(
    tableName = "blocked_websites",
    indices = [Index(value = ["listName"])]
)
data class BlockedWebsiteEntity(
    @PrimaryKey val domain: String,
    val listName: String = "Default",
    val isEnabled: Boolean = true,
    val createdAtMillis: Long = System.currentTimeMillis()
)

@Entity(tableName = "daily_usage_summaries")
data class DailyUsageSummaryEntity(
    @PrimaryKey val dateKey: String,
    val totalUsageMillis: Long,
    val distractingUsageMillis: Long,
    val focusDurationSec: Long,
    val completedSessions: Int,
    val capturedAtMillis: Long = System.currentTimeMillis()
)

@Entity(tableName = "habits")
data class HabitEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val title: String,
    val description: String = "",
    val category: String = "Study",
    val targetLabel: String = "Daily",
    val targetPerWeek: Int = 7,
    val isActive: Boolean = true,
    val createdAtMillis: Long = System.currentTimeMillis()
)

@Entity(
    tableName = "habit_completions",
    foreignKeys = [
        ForeignKey(
            entity = HabitEntity::class,
            parentColumns = ["id"],
            childColumns = ["habitId"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [
        Index(value = ["habitId", "dateKey"], unique = true),
        Index(value = ["dateKey"])
    ]
)
data class HabitCompletionEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val habitId: Long,
    val dateKey: String,
    val isCompleted: Boolean = true,
    val completedAtMillis: Long = System.currentTimeMillis()
)

@Entity(tableName = "achievements")
data class AchievementEntity(
    @PrimaryKey val code: String,
    val title: String,
    val description: String,
    val iconKey: String,
    val targetValue: Int,
    val currentValue: Int = 0,
    val isUnlocked: Boolean = false,
    val unlockedAtMillis: Long? = null
)

@Entity(tableName = "user_preferences")
data class UserPreferencesEntity(
    @PrimaryKey val id: Int = 1,
    val dailyFocusGoalMinutes: Int = 120,
    val weeklyFocusGoalMinutes: Int = 600,
    val themeMode: String = "DARK",
    val blockingScreenMode: String = "FULL_SCREEN",
    val updatedAtMillis: Long = System.currentTimeMillis()
)
