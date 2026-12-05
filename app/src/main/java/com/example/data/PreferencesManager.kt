package com.example.data

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.emptyPreferences
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.domain.BlockingScreenMode
import com.example.domain.LauncherIconStyle
import com.example.domain.ThemeMode
import com.example.domain.TimerMode
import com.example.domain.TimerStatus
import com.example.domain.UserSettings
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import java.io.IOException

private val Context.lockInDataStore: DataStore<Preferences> by preferencesDataStore(name = "lockin_preferences")

data class PersistedTimerSnapshot(
    val sessionUuid: String = "",
    val mode: TimerMode = TimerMode.POMODORO,
    val status: TimerStatus = TimerStatus.IDLE,
    val plannedDurationSec: Long = 25L * 60L,
    val startedAtWallMillis: Long = 0L,
    val lastResumedWallMillis: Long = 0L,
    val accumulatedElapsedSec: Long = 0L,
    val subject: String = "Deep Work",
    val label: String = "",
    val notes: String = "",
    val completedPomodorosInCycle: Int = 0
)

class PreferencesManager(context: Context) {
    private val dataStore = context.applicationContext.lockInDataStore

    private object Keys {
        val ONBOARDING_COMPLETED = booleanPreferencesKey("onboarding_completed")
        val THEME_MODE = stringPreferencesKey("theme_mode")
        val DAILY_FOCUS_GOAL_MIN = intPreferencesKey("daily_focus_goal_min")
        val WEEKLY_FOCUS_GOAL_MIN = intPreferencesKey("weekly_focus_goal_min")
        val POMODORO_FOCUS_MIN = intPreferencesKey("pomodoro_focus_min")
        val SHORT_BREAK_MIN = intPreferencesKey("short_break_min")
        val LONG_BREAK_MIN = intPreferencesKey("long_break_min")
        val SESSIONS_BEFORE_LONG_BREAK = intPreferencesKey("sessions_before_long_break")
        val CUSTOM_COUNTDOWN_MIN = intPreferencesKey("custom_countdown_min")
        val SOUND_MASTER_MUTED = booleanPreferencesKey("sound_master_muted")
        val SOUND_SESSION_START = booleanPreferencesKey("sound_session_start")
        val SOUND_SESSION_COMPLETE = booleanPreferencesKey("sound_session_complete")
        val SOUND_BREAK_START = booleanPreferencesKey("sound_break_start")
        val SOUND_BUTTON_TAP = booleanPreferencesKey("sound_button_tap")
        val HAPTICS_ENABLED = booleanPreferencesKey("haptics_enabled")
        val BLOCKING_SCREEN_MODE = stringPreferencesKey("blocking_screen_mode")
        val AUTO_BLOCK_FOCUS = booleanPreferencesKey("auto_block_focus")
        val MANUAL_BLOCKING_ACTIVE = booleanPreferencesKey("manual_blocking_active")
        val STRICT_MODE_UNTIL = longPreferencesKey("strict_mode_until")
        val WEBSITE_BLOCKING_ACTIVE = booleanPreferencesKey("website_blocking_active")
        val NOTIFICATIONS_ENABLED = booleanPreferencesKey("notifications_enabled")
        val DAILY_REMINDER_ENABLED = booleanPreferencesKey("daily_reminder_enabled")
        val DAILY_REMINDER_MINUTE = intPreferencesKey("daily_reminder_minute")
        val LAUNCHER_ICON_STYLE = stringPreferencesKey("launcher_icon_style")
        val SELECTED_BLOCKING_GROUP = stringPreferencesKey("selected_blocking_group")
        val USER_DISPLAY_NAME = stringPreferencesKey("user_display_name")

        // Timer persistence
        val TIMER_UUID = stringPreferencesKey("timer_uuid")
        val TIMER_MODE = stringPreferencesKey("timer_mode")
        val TIMER_STATUS = stringPreferencesKey("timer_status")
        val TIMER_PLANNED_SEC = longPreferencesKey("timer_planned_sec")
        val TIMER_STARTED_WALL = longPreferencesKey("timer_started_wall")
        val TIMER_RESUMED_WALL = longPreferencesKey("timer_resumed_wall")
        val TIMER_ACCUMULATED_SEC = longPreferencesKey("timer_accumulated_sec")
        val TIMER_SUBJECT = stringPreferencesKey("timer_subject")
        val TIMER_LABEL = stringPreferencesKey("timer_label")
        val TIMER_NOTES = stringPreferencesKey("timer_notes")
        val TIMER_CYCLE_COUNT = intPreferencesKey("timer_cycle_count")
    }

    private val safeData: Flow<Preferences> = dataStore.data.catch { e ->
        if (e is IOException) emit(emptyPreferences()) else throw e
    }

    val settingsFlow: Flow<UserSettings> = safeData.map { p ->
        UserSettings(
            onboardingCompleted = p[Keys.ONBOARDING_COMPLETED] ?: false,
            themeMode = parseEnum(p[Keys.THEME_MODE], ThemeMode.DARK),
            dailyFocusGoalMinutes = (p[Keys.DAILY_FOCUS_GOAL_MIN] ?: 120).coerceIn(15, 720),
            weeklyFocusGoalMinutes = (p[Keys.WEEKLY_FOCUS_GOAL_MIN] ?: 600).coerceIn(60, 4200),
            pomodoroFocusMinutes = (p[Keys.POMODORO_FOCUS_MIN] ?: 25).coerceIn(1, 180),
            shortBreakMinutes = (p[Keys.SHORT_BREAK_MIN] ?: 5).coerceIn(1, 60),
            longBreakMinutes = (p[Keys.LONG_BREAK_MIN] ?: 15).coerceIn(1, 90),
            sessionsBeforeLongBreak = (p[Keys.SESSIONS_BEFORE_LONG_BREAK] ?: 4).coerceIn(2, 8),
            customCountdownMinutes = (p[Keys.CUSTOM_COUNTDOWN_MIN] ?: 45).coerceIn(1, 300),
            soundMasterMuted = p[Keys.SOUND_MASTER_MUTED] ?: false,
            soundSessionStart = p[Keys.SOUND_SESSION_START] ?: true,
            soundSessionComplete = p[Keys.SOUND_SESSION_COMPLETE] ?: true,
            soundBreakStart = p[Keys.SOUND_BREAK_START] ?: true,
            soundButtonTap = p[Keys.SOUND_BUTTON_TAP] ?: false,
            hapticsEnabled = p[Keys.HAPTICS_ENABLED] ?: true,
            blockingScreenMode = parseEnum(p[Keys.BLOCKING_SCREEN_MODE], BlockingScreenMode.FULL_SCREEN),
            autoBlockDuringFocus = p[Keys.AUTO_BLOCK_FOCUS] ?: true,
            manualBlockingActive = p[Keys.MANUAL_BLOCKING_ACTIVE] ?: false,
            strictModeUntilMillis = p[Keys.STRICT_MODE_UNTIL] ?: 0L,
            websiteBlockingActive = p[Keys.WEBSITE_BLOCKING_ACTIVE] ?: false,
            notificationsEnabled = p[Keys.NOTIFICATIONS_ENABLED] ?: true,
            dailyReminderEnabled = p[Keys.DAILY_REMINDER_ENABLED] ?: false,
            dailyReminderMinuteOfDay = p[Keys.DAILY_REMINDER_MINUTE] ?: (18 * 60),
            launcherIconStyle = parseEnum(p[Keys.LAUNCHER_ICON_STYLE], LauncherIconStyle.DEFAULT),
            selectedBlockingGroup = p[Keys.SELECTED_BLOCKING_GROUP] ?: "All",
            userDisplayName = p[Keys.USER_DISPLAY_NAME] ?: ""
        )
    }

    val timerSnapshotFlow: Flow<PersistedTimerSnapshot> = safeData.map { p ->
        PersistedTimerSnapshot(
            sessionUuid = p[Keys.TIMER_UUID] ?: "",
            mode = parseEnum(p[Keys.TIMER_MODE], TimerMode.POMODORO),
            status = parseEnum(p[Keys.TIMER_STATUS], TimerStatus.IDLE),
            plannedDurationSec = p[Keys.TIMER_PLANNED_SEC] ?: (25L * 60L),
            startedAtWallMillis = p[Keys.TIMER_STARTED_WALL] ?: 0L,
            lastResumedWallMillis = p[Keys.TIMER_RESUMED_WALL] ?: 0L,
            accumulatedElapsedSec = p[Keys.TIMER_ACCUMULATED_SEC] ?: 0L,
            subject = p[Keys.TIMER_SUBJECT] ?: "Deep Work",
            label = p[Keys.TIMER_LABEL] ?: "",
            notes = p[Keys.TIMER_NOTES] ?: "",
            completedPomodorosInCycle = p[Keys.TIMER_CYCLE_COUNT] ?: 0
        )
    }

    suspend fun getSettingsOnce(): UserSettings = settingsFlow.first()
    suspend fun getTimerSnapshotOnce(): PersistedTimerSnapshot = timerSnapshotFlow.first()

    suspend fun setOnboardingCompleted(completed: Boolean) {
        dataStore.edit { it[Keys.ONBOARDING_COMPLETED] = completed }
    }

    suspend fun setThemeMode(mode: ThemeMode) {
        dataStore.edit { it[Keys.THEME_MODE] = mode.name }
    }

    suspend fun setDailyFocusGoal(minutes: Int) {
        dataStore.edit { it[Keys.DAILY_FOCUS_GOAL_MIN] = minutes.coerceIn(15, 720) }
    }

    suspend fun setWeeklyFocusGoal(minutes: Int) {
        dataStore.edit { it[Keys.WEEKLY_FOCUS_GOAL_MIN] = minutes.coerceIn(60, 4200) }
    }

    suspend fun updateTimerDurations(
        pomodoroMin: Int,
        shortBreakMin: Int,
        longBreakMin: Int,
        sessionsBeforeLong: Int,
        customMin: Int
    ) {
        dataStore.edit {
            it[Keys.POMODORO_FOCUS_MIN] = pomodoroMin.coerceIn(1, 180)
            it[Keys.SHORT_BREAK_MIN] = shortBreakMin.coerceIn(1, 60)
            it[Keys.LONG_BREAK_MIN] = longBreakMin.coerceIn(1, 90)
            it[Keys.SESSIONS_BEFORE_LONG_BREAK] = sessionsBeforeLong.coerceIn(2, 8)
            it[Keys.CUSTOM_COUNTDOWN_MIN] = customMin.coerceIn(1, 300)
        }
    }

    suspend fun setSoundMasterMuted(muted: Boolean) {
        dataStore.edit { it[Keys.SOUND_MASTER_MUTED] = muted }
    }

    suspend fun setSoundSessionStart(enabled: Boolean) {
        dataStore.edit { it[Keys.SOUND_SESSION_START] = enabled }
    }

    suspend fun setSoundSessionComplete(enabled: Boolean) {
        dataStore.edit { it[Keys.SOUND_SESSION_COMPLETE] = enabled }
    }

    suspend fun setSoundBreakStart(enabled: Boolean) {
        dataStore.edit { it[Keys.SOUND_BREAK_START] = enabled }
    }

    suspend fun setSoundButtonTap(enabled: Boolean) {
        dataStore.edit { it[Keys.SOUND_BUTTON_TAP] = enabled }
    }

    suspend fun setHapticsEnabled(enabled: Boolean) {
        dataStore.edit { it[Keys.HAPTICS_ENABLED] = enabled }
    }

    suspend fun setBlockingScreenMode(mode: BlockingScreenMode) {
        dataStore.edit { it[Keys.BLOCKING_SCREEN_MODE] = mode.name }
    }

    suspend fun setAutoBlockDuringFocus(enabled: Boolean) {
        dataStore.edit { it[Keys.AUTO_BLOCK_FOCUS] = enabled }
    }

    suspend fun setManualBlockingActive(active: Boolean) {
        dataStore.edit { it[Keys.MANUAL_BLOCKING_ACTIVE] = active }
    }

    suspend fun setStrictModeUntil(untilMillis: Long) {
        dataStore.edit { it[Keys.STRICT_MODE_UNTIL] = untilMillis }
    }

    suspend fun setWebsiteBlockingActive(active: Boolean) {
        dataStore.edit { it[Keys.WEBSITE_BLOCKING_ACTIVE] = active }
    }

    suspend fun setNotificationsEnabled(enabled: Boolean) {
        dataStore.edit { it[Keys.NOTIFICATIONS_ENABLED] = enabled }
    }

    suspend fun setDailyReminder(enabled: Boolean, minuteOfDay: Int? = null) {
        dataStore.edit {
            it[Keys.DAILY_REMINDER_ENABLED] = enabled
            if (minuteOfDay != null) {
                it[Keys.DAILY_REMINDER_MINUTE] = minuteOfDay.coerceIn(0, 1439)
            }
        }
    }

    suspend fun setLauncherIconStyle(style: LauncherIconStyle) {
        dataStore.edit { it[Keys.LAUNCHER_ICON_STYLE] = style.name }
    }

    suspend fun setSelectedBlockingGroup(group: String) {
        dataStore.edit { it[Keys.SELECTED_BLOCKING_GROUP] = group }
    }

    suspend fun setUserDisplayName(name: String) {
        dataStore.edit { it[Keys.USER_DISPLAY_NAME] = name.trim().take(32) }
    }

    suspend fun saveTimerSnapshot(snapshot: PersistedTimerSnapshot) {
        dataStore.edit {
            it[Keys.TIMER_UUID] = snapshot.sessionUuid
            it[Keys.TIMER_MODE] = snapshot.mode.name
            it[Keys.TIMER_STATUS] = snapshot.status.name
            it[Keys.TIMER_PLANNED_SEC] = snapshot.plannedDurationSec
            it[Keys.TIMER_STARTED_WALL] = snapshot.startedAtWallMillis
            it[Keys.TIMER_RESUMED_WALL] = snapshot.lastResumedWallMillis
            it[Keys.TIMER_ACCUMULATED_SEC] = snapshot.accumulatedElapsedSec
            it[Keys.TIMER_SUBJECT] = snapshot.subject
            it[Keys.TIMER_LABEL] = snapshot.label
            it[Keys.TIMER_NOTES] = snapshot.notes
            it[Keys.TIMER_CYCLE_COUNT] = snapshot.completedPomodorosInCycle
        }
    }

    suspend fun resetAllPreferencesKeepOnboarding() {
        dataStore.edit {
            val done = it[Keys.ONBOARDING_COMPLETED] ?: true
            it.clear()
            it[Keys.ONBOARDING_COMPLETED] = done
        }
    }

    private inline fun <reified T : Enum<T>> parseEnum(raw: String?, fallback: T): T {
        if (raw.isNullOrBlank()) return fallback
        return runCatching { enumValueOf<T>(raw) }.getOrDefault(fallback)
    }
}
