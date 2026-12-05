package com.example.domain

import android.graphics.Bitmap
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import java.util.concurrent.TimeUnit

enum class ThemeMode(val label: String) {
    DARK("Dark"),
    LIGHT("Light"),
    SYSTEM("System")
}

enum class TimerMode(val label: String, val isFocusType: Boolean) {
    POMODORO("Pomodoro", true),
    CUSTOM("Custom", true),
    STOPWATCH("Stopwatch", true),
    SHORT_BREAK("Short Break", false),
    LONG_BREAK("Long Break", false)
}

enum class TimerStatus {
    IDLE,
    RUNNING,
    PAUSED
}

enum class BlockingScreenMode(val label: String, val description: String) {
    FULL_SCREEN(
        "Full-Screen Protection",
        "A dedicated calm LOCKIn screen displaying remaining time, focus goal, and return action."
    ),
    MINIMAL(
        "Minimal Reminder",
        "A lightweight translucent reminder card over the paused app with remaining time and return action."
    )
}

enum class LauncherIconStyle(
    val label: String,
    val description: String,
    val aliasClassName: String
) {
    DEFAULT("Obsidian Lime", "Signature dark padlock and focus arc", "com.example.MainActivityDefault"),
    SHIELD("Minimal Shield", "Concentric matte focus rings", "com.example.MainActivityShield"),
    LIGHT("Paper Light", "Clean alabaster icon with green accent", "com.example.MainActivityLight")
}

enum class StatsRange(val label: String, val days: Int) {
    WEEK("7 Days", 7),
    MONTH("30 Days", 30),
    CUSTOM("Custom", 14)
}

data class TimerState(
    val sessionUuid: String = "",
    val mode: TimerMode = TimerMode.POMODORO,
    val status: TimerStatus = TimerStatus.IDLE,
    val plannedDurationSec: Long = 25L * 60L,
    val elapsedSec: Long = 0L,
    val remainingSec: Long = 25L * 60L,
    val subject: String = "Deep Work",
    val label: String = "",
    val notes: String = "",
    val completedPomodorosInCycle: Int = 0,
    val sessionsBeforeLongBreak: Int = 4,
    val startedAtWallMillis: Long = 0L
) {
    val progress: Float
        get() = when {
            mode == TimerMode.STOPWATCH -> {
                if (status == TimerStatus.IDLE) 0f
                else ((elapsedSec % 3600L) / 3600f).coerceIn(0f, 1f)
            }
            plannedDurationSec <= 0L -> 0f
            status == TimerStatus.IDLE -> 0f
            else -> (elapsedSec.toFloat() / plannedDurationSec.toFloat()).coerceIn(0f, 1f)
        }

    val displaySeconds: Long
        get() = if (mode == TimerMode.STOPWATCH) elapsedSec else remainingSec.coerceAtLeast(0L)
}

data class UserSettings(
    val onboardingCompleted: Boolean = false,
    val themeMode: ThemeMode = ThemeMode.DARK,
    val dailyFocusGoalMinutes: Int = 120,
    val weeklyFocusGoalMinutes: Int = 600,
    val pomodoroFocusMinutes: Int = 25,
    val shortBreakMinutes: Int = 5,
    val longBreakMinutes: Int = 15,
    val sessionsBeforeLongBreak: Int = 4,
    val customCountdownMinutes: Int = 45,
    val soundMasterMuted: Boolean = false,
    val soundSessionStart: Boolean = true,
    val soundSessionComplete: Boolean = true,
    val soundBreakStart: Boolean = true,
    val soundButtonTap: Boolean = false,
    val hapticsEnabled: Boolean = true,
    val blockingScreenMode: BlockingScreenMode = BlockingScreenMode.FULL_SCREEN,
    val autoBlockDuringFocus: Boolean = true,
    val manualBlockingActive: Boolean = false,
    val strictModeUntilMillis: Long = 0L,
    val websiteBlockingActive: Boolean = false,
    val notificationsEnabled: Boolean = true,
    val dailyReminderEnabled: Boolean = false,
    val dailyReminderMinuteOfDay: Int = 18 * 60,
    val launcherIconStyle: LauncherIconStyle = LauncherIconStyle.DEFAULT,
    val selectedBlockingGroup: String = "All",
    val userDisplayName: String = ""
) {
    fun isStrictModeActive(nowMillis: Long = System.currentTimeMillis()): Boolean =
        strictModeUntilMillis > nowMillis

    fun strictModeRemainingSec(nowMillis: Long = System.currentTimeMillis()): Long =
        ((strictModeUntilMillis - nowMillis) / 1000L).coerceAtLeast(0L)
}

data class InstalledAppInfo(
    val packageName: String,
    val appName: String,
    val categoryHint: String,
    val icon: Bitmap? = null
)

data class AppUsageInfo(
    val packageName: String,
    val appName: String,
    val usageMillis: Long,
    val launchCount: Int,
    val percentageOfTotal: Float,
    val isDistracting: Boolean = false,
    val icon: Bitmap? = null
)

data class DayUsagePoint(
    val dateKey: String,
    val shortLabel: String,
    val usageMillis: Long,
    val focusMillis: Long = 0L
)

sealed interface UsageSnapshot {
    data object Loading : UsageSnapshot
    data object PermissionMissing : UsageSnapshot
    data class Unavailable(val reason: String) : UsageSnapshot
    data class Available(
        val todayTotalMillis: Long,
        val weekTotalMillis: Long,
        val dailyAverageMillis: Long,
        val todayDistractingMillis: Long,
        val apps: List<AppUsageInfo>,
        val dailySeries: List<DayUsagePoint>,
        val rangeTotalMillis: Long,
        val capturedAtMillis: Long,
        val isDataLikelyDelayed: Boolean = false
    ) : UsageSnapshot
}

data class BlockingEvaluation(
    val isActive: Boolean,
    val reason: String,
    val remainingSec: Long?,
    val isStrictMode: Boolean,
    val activeScheduleName: String? = null,
    val blockWebsites: Boolean = false,
    val allowedGroupFilter: String? = null
)

data class WeeklyFocusDay(
    val dateKey: String,
    val shortDay: String,
    val focusMinutes: Int,
    val sessionsCount: Int,
    val isToday: Boolean
)

data class PermissionStatus(
    val accessibilityEnabled: Boolean,
    val usageAccessGranted: Boolean,
    val notificationsGranted: Boolean,
    val ignoringBatteryOptimizations: Boolean,
    val vpnPrepared: Boolean
)

object DateUtils {
    private val keyFormatter: SimpleDateFormat
        get() = SimpleDateFormat("yyyy-MM-dd", Locale.US)

    private val shortDayFormatter: SimpleDateFormat
        get() = SimpleDateFormat("EEE", Locale.getDefault())

    private val headerDateFormatter: SimpleDateFormat
        get() = SimpleDateFormat("EEEE, MMM d", Locale.getDefault())

    private val shortDateFormatter: SimpleDateFormat
        get() = SimpleDateFormat("MMM d", Locale.getDefault())

    private val timeFormatter: SimpleDateFormat
        get() = SimpleDateFormat("h:mm a", Locale.getDefault())

    fun dateKeyFor(timeMillis: Long = System.currentTimeMillis()): String =
        keyFormatter.format(Date(timeMillis))

    fun dateKeyDaysAgo(daysAgo: Int, baseMillis: Long = System.currentTimeMillis()): String {
        val cal = Calendar.getInstance().apply {
            timeInMillis = baseMillis
            add(Calendar.DAY_OF_YEAR, -daysAgo)
        }
        return keyFormatter.format(cal.time)
    }

    fun startOfDayMillis(timeMillis: Long = System.currentTimeMillis()): Long {
        val cal = Calendar.getInstance().apply {
            timeInMillis = timeMillis
            set(Calendar.HOUR_OF_DAY, 0)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }
        return cal.timeInMillis
    }

    fun startOfDaysAgoMillis(daysAgo: Int, baseMillis: Long = System.currentTimeMillis()): Long {
        val cal = Calendar.getInstance().apply {
            timeInMillis = startOfDayMillis(baseMillis)
            add(Calendar.DAY_OF_YEAR, -daysAgo)
        }
        return cal.timeInMillis
    }

    fun shortDayLabel(daysAgo: Int, baseMillis: Long = System.currentTimeMillis()): String {
        val cal = Calendar.getInstance().apply {
            timeInMillis = baseMillis
            add(Calendar.DAY_OF_YEAR, -daysAgo)
        }
        return shortDayFormatter.format(cal.time).take(3)
    }

    fun shortDateLabel(timeMillis: Long): String = shortDateFormatter.format(Date(timeMillis))

    fun headerDate(timeMillis: Long = System.currentTimeMillis()): String =
        headerDateFormatter.format(Date(timeMillis))

    fun formatClockTime(timeMillis: Long): String = timeFormatter.format(Date(timeMillis))

    fun formatMinuteOfDay(minuteOfDay: Int): String {
        val normalized = ((minuteOfDay % 1440) + 1440) % 1440
        val hour = normalized / 60
        val min = normalized % 60
        val cal = Calendar.getInstance().apply {
            set(Calendar.HOUR_OF_DAY, hour)
            set(Calendar.MINUTE, min)
        }
        return timeFormatter.format(cal.time)
    }

    fun greetingForCurrentHour(nowMillis: Long = System.currentTimeMillis()): String {
        val cal = Calendar.getInstance().apply { timeInMillis = nowMillis }
        return when (cal.get(Calendar.HOUR_OF_DAY)) {
            in 5..11 -> "Good morning"
            in 12..16 -> "Good afternoon"
            in 17..21 -> "Good evening"
            else -> "Late focus"
        }
    }

    fun formatTimerClock(totalSeconds: Long): String {
        val safe = totalSeconds.coerceAtLeast(0L)
        val hours = safe / 3600L
        val minutes = (safe % 3600L) / 60L
        val seconds = safe % 60L
        return if (hours > 0L) {
            String.format(Locale.US, "%d:%02d:%02d", hours, minutes, seconds)
        } else {
            String.format(Locale.US, "%02d:%02d", minutes, seconds)
        }
    }

    fun formatDurationMinutes(totalMinutes: Int): String {
        val safe = totalMinutes.coerceAtLeast(0)
        val hours = safe / 60
        val mins = safe % 60
        return when {
            hours > 0 && mins > 0 -> "${hours}h ${mins}m"
            hours > 0 -> "${hours}h"
            else -> "${mins}m"
        }
    }

    fun formatDurationMillis(millis: Long): String {
        val totalMinutes = TimeUnit.MILLISECONDS.toMinutes(millis.coerceAtLeast(0L)).toInt()
        if (totalMinutes == 0 && millis >= 1000L) {
            val secs = TimeUnit.MILLISECONDS.toSeconds(millis)
            return "${secs}s"
        }
        return formatDurationMinutes(totalMinutes)
    }

    fun formatDurationSeconds(seconds: Long): String {
        val safe = seconds.coerceAtLeast(0L)
        val mins = (safe / 60L).toInt()
        if (mins == 0) return "${safe}s"
        return formatDurationMinutes(mins)
    }

    /** Returns bitmask index 0..6 for Monday..Sunday */
    fun weekdayBitForCalendar(cal: Calendar): Int {
        return when (cal.get(Calendar.DAY_OF_WEEK)) {
            Calendar.MONDAY -> 1 shl 0
            Calendar.TUESDAY -> 1 shl 1
            Calendar.WEDNESDAY -> 1 shl 2
            Calendar.THURSDAY -> 1 shl 3
            Calendar.FRIDAY -> 1 shl 4
            Calendar.SATURDAY -> 1 shl 5
            Calendar.SUNDAY -> 1 shl 6
            else -> 1 shl 0
        }
    }

    fun formatWeekdaysMask(mask: Int): String {
        if (mask == 0b1111111) return "Every day"
        if (mask == 0b0011111) return "Weekdays"
        if (mask == 0b1100000) return "Weekends"
        val names = listOf("Mon", "Tue", "Wed", "Thu", "Fri", "Sat", "Sun")
        val selected = names.indices.filter { (mask and (1 shl it)) != 0 }.map { names[it] }
        return if (selected.isEmpty()) "No days" else selected.joinToString(", ")
    }
}
