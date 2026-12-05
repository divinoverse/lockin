package com.example.ui

import android.content.Context
import android.content.Intent
import android.os.Build
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.analytics.SingleAppUsageDetail
import com.example.app.AppContainer
import com.example.blocker.BlockingEvaluator
import com.example.blocker.LockInAccessibilityService
import com.example.blocker.LockInDnsVpnService
import com.example.database.AchievementEntity
import com.example.database.BlockedAppEntity
import com.example.database.BlockedWebsiteEntity
import com.example.database.BlockingScheduleEntity
import com.example.database.DailyUsageSummaryEntity
import com.example.database.FocusSessionEntity
import com.example.database.HabitCompletionEntity
import com.example.database.HabitEntity
import com.example.domain.BlockingEvaluation
import com.example.domain.BlockingScreenMode
import com.example.domain.DateUtils
import com.example.domain.InstalledAppInfo
import com.example.domain.LauncherIconStyle
import com.example.domain.PermissionStatus
import com.example.domain.StatsRange
import com.example.domain.ThemeMode
import com.example.domain.TimerMode
import com.example.domain.TimerState
import com.example.domain.UsageSnapshot
import com.example.domain.UserSettings
import com.example.domain.WeeklyFocusDay
import com.example.focus.CompletedSessionEvent
import com.example.permissions.PermissionHelper
import com.example.settings.LauncherIconManager
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

class LockInViewModel(
    private val appContext: Context,
    val container: AppContainer
) : ViewModel() {

    private val repo = container.repository
    private val prefs = container.preferencesManager
    private val timerEngine = container.focusTimerEngine

    private val _settingsLoaded = MutableStateFlow(false)
    val settingsLoaded: StateFlow<Boolean> = _settingsLoaded.asStateFlow()

    val settings: StateFlow<UserSettings> = prefs.settingsFlow
        .stateIn(viewModelScope, SharingStarted.Eagerly, UserSettings())

    val timerState: StateFlow<TimerState> = timerEngine.timerState
    val lastCompletedEvent: StateFlow<CompletedSessionEvent?> = timerEngine.lastCompletedEvent

    val recentSessions: StateFlow<List<FocusSessionEntity>> = repo.recentSessions
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val sessionsLast30Days: StateFlow<List<FocusSessionEntity>> =
        repo.observeSessionsSince(DateUtils.dateKeyDaysAgo(29))
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val totalFocusSeconds: StateFlow<Long> = repo.totalFocusSeconds
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), 0L)

    val totalCompletedSessions: StateFlow<Int> = repo.totalCompletedSessions
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), 0)

    val currentStreak: StateFlow<Int> = repo.currentStreakDays
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), 0)

    val blockedApps: StateFlow<List<BlockedAppEntity>> = repo.allBlockedApps
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val schedules: StateFlow<List<BlockingScheduleEntity>> = repo.schedules
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val blockedWebsites: StateFlow<List<BlockedWebsiteEntity>> = repo.blockedWebsites
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val habits: StateFlow<List<HabitEntity>> = repo.activeHabits
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val habitCompletionsLast14Days: StateFlow<List<HabitCompletionEntity>> =
        repo.observeHabitCompletionsSince(DateUtils.dateKeyDaysAgo(13))
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val achievements: StateFlow<List<AchievementEntity>> = repo.achievements
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val isAccessibilityLive: StateFlow<Boolean> = LockInAccessibilityService.isConnected
    val isVpnRunning: StateFlow<Boolean> = LockInDnsVpnService.isRunning
    val vpnBlockedCount: StateFlow<Int> = LockInDnsVpnService.blockedQueryCountSession
    val vpnLastError: StateFlow<String?> = LockInDnsVpnService.lastError

    private val _permissions = MutableStateFlow(PermissionHelper.checkAll(appContext))
    val permissions: StateFlow<PermissionStatus> = _permissions.asStateFlow()

    private val _installedApps = MutableStateFlow<List<InstalledAppInfo>>(emptyList())
    val installedApps: StateFlow<List<InstalledAppInfo>> = _installedApps.asStateFlow()

    private val _isLoadingApps = MutableStateFlow(false)
    val isLoadingApps: StateFlow<Boolean> = _isLoadingApps.asStateFlow()

    private val _statsRange = MutableStateFlow(StatsRange.WEEK)
    val statsRange: StateFlow<StatsRange> = _statsRange.asStateFlow()

    private val _customRangeDays = MutableStateFlow(14)
    val customRangeDays: StateFlow<Int> = _customRangeDays.asStateFlow()

    private val _usageSnapshot = MutableStateFlow<UsageSnapshot>(UsageSnapshot.Loading)
    val usageSnapshot: StateFlow<UsageSnapshot> = _usageSnapshot.asStateFlow()

    private val _clockTick = MutableStateFlow(System.currentTimeMillis())

    val todayFocusSeconds: StateFlow<Long> = combine(sessionsLast30Days, _clockTick) { list, now ->
        val today = DateUtils.dateKeyFor(now)
        list.filter {
            it.dateKey == today && it.isCompleted &&
                (it.mode == "POMODORO" || it.mode == "CUSTOM" || it.mode == "STOPWATCH")
        }.sumOf { it.actualDurationSec }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), 0L)

    val todayCompletedSessions: StateFlow<Int> = combine(sessionsLast30Days, _clockTick) { list, now ->
        val today = DateUtils.dateKeyFor(now)
        list.count {
            it.dateKey == today && it.isCompleted &&
                (it.mode == "POMODORO" || it.mode == "CUSTOM" || it.mode == "STOPWATCH")
        }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), 0)

    val weeklyFocusDays: StateFlow<List<WeeklyFocusDay>> =
        combine(sessionsLast30Days, _clockTick) { list, now ->
            val focusOnly = list.filter {
                it.isCompleted && (it.mode == "POMODORO" || it.mode == "CUSTOM" || it.mode == "STOPWATCH")
            }
            (6 downTo 0).map { daysAgo ->
                val key = DateUtils.dateKeyDaysAgo(daysAgo, now)
                val daySessions = focusOnly.filter { it.dateKey == key }
                WeeklyFocusDay(
                    dateKey = key,
                    shortDay = DateUtils.shortDayLabel(daysAgo, now),
                    focusMinutes = (daySessions.sumOf { it.actualDurationSec } / 60L).toInt(),
                    sessionsCount = daySessions.size,
                    isToday = daysAgo == 0
                )
            }
        }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val blockingEvaluation: StateFlow<BlockingEvaluation> = combine(
        settings,
        timerState,
        schedules,
        _clockTick
    ) { s, t, sc, now ->
        BlockingEvaluator.evaluate(s, t, sc, now)
    }.stateIn(
        viewModelScope,
        SharingStarted.WhileSubscribed(5000),
        BlockingEvaluation(false, "Inactive", null, false)
    )

    val blockedAppsCount: StateFlow<Int> = blockedApps.map { list -> list.count { it.isBlocked } }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), 0)

    private val _selectedAppDetail = MutableStateFlow<SingleAppUsageDetail?>(null)
    val selectedAppDetail: StateFlow<SingleAppUsageDetail?> = _selectedAppDetail.asStateFlow()

    private val _isLoadingAppDetail = MutableStateFlow(false)
    val isLoadingAppDetail: StateFlow<Boolean> = _isLoadingAppDetail.asStateFlow()

    private val _snackbarMessage = MutableStateFlow<String?>(null)
    val snackbarMessage: StateFlow<String?> = _snackbarMessage.asStateFlow()

    init {
        viewModelScope.launch {
            prefs.getSettingsOnce()
            _settingsLoaded.value = true
        }
        viewModelScope.launch {
            while (isActive) {
                delay(1000L)
                val now = System.currentTimeMillis()
                _clockTick.value = now
                // Clean up expired Strict Mode flag
                val s = settings.value
                if (s.strictModeUntilMillis in 1..now) {
                    prefs.setStrictModeUntil(0L)
                }
            }
        }
        refreshPermissionsAndUsage()
        loadInstalledApps()
    }

    fun clearSnackbar() {
        _snackbarMessage.value = null
    }

    fun showMessage(msg: String) {
        _snackbarMessage.value = msg
    }

    fun refreshPermissionsAndUsage() {
        _permissions.value = PermissionHelper.checkAll(appContext)
        refreshUsageStats()
    }

    fun refreshUsageStats() {
        viewModelScope.launch {
            val status = PermissionHelper.checkAll(appContext)
            _permissions.value = status
            if (!status.usageAccessGranted) {
                _usageSnapshot.value = UsageSnapshot.PermissionMissing
                return@launch
            }
            val days = when (_statsRange.value) {
                StatsRange.WEEK -> 7
                StatsRange.MONTH -> 30
                StatsRange.CUSTOM -> _customRangeDays.value.coerceIn(1, 30)
            }
            val distractingPkgs = blockedApps.value
                .filter { it.isDistracting || it.isBlocked }
                .map { it.packageName }
                .toHashSet()
            val snapshot = container.usageStatsRepository.loadUsageSnapshot(days, distractingPkgs)
            _usageSnapshot.value = snapshot

            if (snapshot is UsageSnapshot.Available) {
                repo.saveDailyUsageSummary(
                    DailyUsageSummaryEntity(
                        dateKey = DateUtils.dateKeyFor(),
                        totalUsageMillis = snapshot.todayTotalMillis,
                        distractingUsageMillis = snapshot.todayDistractingMillis,
                        focusDurationSec = todayFocusSeconds.value,
                        completedSessions = todayCompletedSessions.value,
                        capturedAtMillis = snapshot.capturedAtMillis
                    )
                )
            }
        }
    }

    fun setStatsRange(range: StatsRange, customDays: Int? = null) {
        _statsRange.value = range
        if (customDays != null) _customRangeDays.value = customDays.coerceIn(1, 30)
        refreshUsageStats()
    }

    fun loadSingleAppDetail(packageName: String) {
        viewModelScope.launch {
            _isLoadingAppDetail.value = true
            val isDistracting = blockedApps.value.any {
                it.packageName == packageName && (it.isDistracting || it.isBlocked)
            }
            _selectedAppDetail.value = container.usageStatsRepository.loadSingleAppHistory(
                packageName = packageName,
                days = 7,
                isDistracting = isDistracting
            )
            _isLoadingAppDetail.value = false
        }
    }

    fun loadInstalledApps(forceRefresh: Boolean = false) {
        if (_isLoadingApps.value) return
        viewModelScope.launch {
            _isLoadingApps.value = true
            _installedApps.value = container.installedAppsRepository.loadLaunchableApps(forceRefresh)
            _isLoadingApps.value = false
        }
    }

    // --- Onboarding & Preferences ---
    fun completeOnboarding(dailyGoalMinutes: Int) {
        viewModelScope.launch {
            prefs.setDailyFocusGoal(dailyGoalMinutes)
            prefs.setWeeklyFocusGoal(dailyGoalMinutes * 5)
            prefs.setOnboardingCompleted(true)
            repo.syncUserPreferencesMirror()
        }
    }

    fun setThemeMode(mode: ThemeMode) {
        viewModelScope.launch {
            prefs.setThemeMode(mode)
            repo.syncUserPreferencesMirror()
            container.soundHapticsManager.onButtonTap(settings.value)
        }
    }

    fun setDailyFocusGoal(minutes: Int) {
        viewModelScope.launch {
            prefs.setDailyFocusGoal(minutes)
            repo.syncUserPreferencesMirror()
        }
    }

    fun setWeeklyFocusGoal(minutes: Int) {
        viewModelScope.launch {
            prefs.setWeeklyFocusGoal(minutes)
            repo.syncUserPreferencesMirror()
        }
    }

    fun setUserDisplayName(name: String) {
        viewModelScope.launch { prefs.setUserDisplayName(name) }
    }

    fun updateTimerDurations(
        pomodoro: Int,
        shortBreak: Int,
        longBreak: Int,
        sessionsBeforeLong: Int,
        customMin: Int
    ) {
        viewModelScope.launch {
            prefs.updateTimerDurations(pomodoro, shortBreak, longBreak, sessionsBeforeLong, customMin)
            showMessage("Timer durations saved")
        }
    }

    fun setSoundMasterMuted(muted: Boolean) = viewModelScope.launch { prefs.setSoundMasterMuted(muted) }
    fun setSoundSessionStart(enabled: Boolean) = viewModelScope.launch { prefs.setSoundSessionStart(enabled) }
    fun setSoundSessionComplete(enabled: Boolean) = viewModelScope.launch { prefs.setSoundSessionComplete(enabled) }
    fun setSoundBreakStart(enabled: Boolean) = viewModelScope.launch { prefs.setSoundBreakStart(enabled) }
    fun setSoundButtonTap(enabled: Boolean) = viewModelScope.launch { prefs.setSoundButtonTap(enabled) }
    fun setHapticsEnabled(enabled: Boolean) = viewModelScope.launch { prefs.setHapticsEnabled(enabled) }
    fun playSoundPreview() = container.soundHapticsManager.playPreviewChime()

    fun setBlockingScreenMode(mode: BlockingScreenMode) {
        viewModelScope.launch {
            prefs.setBlockingScreenMode(mode)
            repo.syncUserPreferencesMirror()
        }
    }

    fun setAutoBlockDuringFocus(enabled: Boolean) = viewModelScope.launch {
        prefs.setAutoBlockDuringFocus(enabled)
    }

    fun setManualBlocking(active: Boolean) {
        viewModelScope.launch {
            prefs.setManualBlockingActive(active)
            container.soundHapticsManager.triggerHapticConfirm(settings.value)
            showMessage(if (active) "Manual app shield enabled" else "Manual app shield paused")
        }
    }

    fun activateStrictMode(durationMinutes: Int) {
        val safe = durationMinutes.coerceIn(5, 480)
        viewModelScope.launch {
            val until = System.currentTimeMillis() + safe * 60_000L
            prefs.setStrictModeUntil(until)
            container.soundHapticsManager.triggerHapticConfirm(settings.value)
            showMessage("Strict Mode active for ${DateUtils.formatDurationMinutes(safe)}")
        }
    }

    fun deactivateStrictMode() {
        viewModelScope.launch {
            prefs.setStrictModeUntil(0L)
            showMessage("Strict Mode ended")
        }
    }

    fun setNotificationsEnabled(enabled: Boolean) = viewModelScope.launch {
        prefs.setNotificationsEnabled(enabled)
    }

    fun setDailyReminder(enabled: Boolean, minuteOfDay: Int? = null) = viewModelScope.launch {
        prefs.setDailyReminder(enabled, minuteOfDay)
        val updated = prefs.getSettingsOnce()
        container.scheduleAlarmManager.syncDailyReminder(
            enabled = updated.dailyReminderEnabled,
            minuteOfDay = updated.dailyReminderMinuteOfDay
        )
    }

    fun setLauncherIcon(style: LauncherIconStyle) {
        viewModelScope.launch {
            val ok = LauncherIconManager.applyLauncherIcon(appContext, style)
            if (ok) {
                prefs.setLauncherIconStyle(style)
                showMessage("Launcher icon updated to ${style.label}. Some launchers take a moment to refresh.")
            } else {
                showMessage("Your launcher could not update the icon automatically.")
            }
        }
    }

    // --- Timer actions ---
    fun selectTimerMode(mode: TimerMode) = timerEngine.selectMode(mode)
    fun setCustomMinutes(min: Int) = timerEngine.setCustomMinutes(min)
    fun setSessionDetails(subject: String, label: String, notes: String) =
        timerEngine.setSubjectAndDetails(subject, label, notes)
    fun startTimer(modeOverride: TimerMode? = null) = timerEngine.startSession(modeOverride)
    fun pauseTimer() = timerEngine.pauseSession()
    fun resumeTimer() = timerEngine.resumeSession()
    fun endTimer() = timerEngine.endSession(saveElapsedIfStopwatch = true)
    fun dismissCompletedEvent() = timerEngine.dismissCompletedBanner()
    fun deleteSession(id: Long) = viewModelScope.launch { repo.deleteSession(id) }

    // --- Blocker actions ---
    fun toggleAppBlocked(app: InstalledAppInfo, currentEntity: BlockedAppEntity?, groupOverride: String? = null) {
        viewModelScope.launch {
            val nowBlocked = currentEntity?.isBlocked ?: false
            val group = groupOverride ?: currentEntity?.groupName ?: app.categoryHint
            repo.toggleAppBlocked(
                packageName = app.packageName,
                appName = app.appName,
                groupName = group,
                currentlyBlocked = nowBlocked,
                isDistracting = currentEntity?.isDistracting ?: true
            )
            container.soundHapticsManager.onButtonTap(settings.value)
        }
    }

    fun updateAppGroup(app: InstalledAppInfo, currentEntity: BlockedAppEntity?, newGroup: String) {
        viewModelScope.launch {
            repo.upsertBlockedApp(
                BlockedAppEntity(
                    packageName = app.packageName,
                    appName = app.appName,
                    groupName = newGroup.trim().ifEmpty { "General" },
                    isBlocked = currentEntity?.isBlocked ?: true,
                    isDistracting = currentEntity?.isDistracting ?: true,
                    updatedAtMillis = System.currentTimeMillis()
                )
            )
        }
    }

    fun toggleAppDistracting(packageName: String, appName: String, currentlyDistracting: Boolean) {
        viewModelScope.launch {
            val existing = blockedApps.value.firstOrNull { it.packageName == packageName }
            repo.upsertBlockedApp(
                BlockedAppEntity(
                    packageName = packageName,
                    appName = appName,
                    groupName = existing?.groupName ?: "General",
                    isBlocked = existing?.isBlocked ?: false,
                    isDistracting = !currentlyDistracting,
                    updatedAtMillis = System.currentTimeMillis()
                )
            )
            refreshUsageStats()
        }
    }

    fun clearAllBlockedApps() {
        viewModelScope.launch {
            repo.clearAllBlockedApps()
            showMessage("Deselected all apps")
        }
    }

    fun saveSchedule(schedule: BlockingScheduleEntity) {
        viewModelScope.launch {
            if (schedule.weekdaysMask == 0) {
                showMessage("Select at least one weekday for this schedule.")
                return@launch
            }
            repo.saveSchedule(schedule)
            val all = repo.getEnabledSchedulesOnce()
            container.scheduleAlarmManager.syncScheduleAlarms(all)
            showMessage("Schedule saved")
        }
    }

    fun setScheduleEnabled(id: Long, enabled: Boolean) {
        viewModelScope.launch {
            repo.setScheduleEnabled(id, enabled)
            val all = repo.getEnabledSchedulesOnce()
            container.scheduleAlarmManager.syncScheduleAlarms(all)
        }
    }

    fun deleteSchedule(id: Long) {
        viewModelScope.launch {
            repo.deleteSchedule(id)
            val all = repo.getEnabledSchedulesOnce()
            container.scheduleAlarmManager.syncScheduleAlarms(all)
            showMessage("Schedule deleted")
        }
    }

    // --- Website blocker ---
    fun addWebsite(rawDomain: String, listName: String): Boolean {
        val normalized = com.example.data.LockInRepository.normalizeDomain(rawDomain) ?: return false
        viewModelScope.launch {
            repo.addOrUpdateWebsite(normalized, listName, enabled = true)
            showMessage("Added $normalized")
        }
        return true
    }

    fun toggleWebsite(domain: String, enabled: Boolean) = viewModelScope.launch {
        repo.setWebsiteEnabled(domain, enabled)
    }

    fun deleteWebsite(domain: String) = viewModelScope.launch {
        repo.deleteWebsite(domain)
    }

    fun startWebsiteVpnService() {
        runCatching {
            val intent = Intent(appContext, LockInDnsVpnService::class.java).apply {
                action = LockInDnsVpnService.ACTION_START
            }
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                appContext.startForegroundService(intent)
            } else {
                appContext.startService(intent)
            }
            showMessage("Local DNS Website Shield starting")
        }.onFailure {
            showMessage("Could not start VPN service: ${it.message}")
        }
    }

    fun stopWebsiteVpnService() {
        runCatching {
            val intent = Intent(appContext, LockInDnsVpnService::class.java).apply {
                action = LockInDnsVpnService.ACTION_STOP
            }
            appContext.startService(intent)
            showMessage("Website Shield disconnected")
        }
    }

    // --- Habits ---
    fun saveHabit(habit: HabitEntity) {
        viewModelScope.launch {
            repo.saveHabit(habit)
            showMessage("Habit saved")
        }
    }

    fun deleteHabit(id: Long) {
        viewModelScope.launch {
            repo.deleteHabit(id)
            showMessage("Habit removed")
        }
    }

    fun toggleHabitToday(habitId: Long, dateKey: String = DateUtils.dateKeyFor()) {
        viewModelScope.launch {
            repo.toggleHabitCompletion(habitId, dateKey)
            container.soundHapticsManager.onButtonTap(settings.value)
        }
    }

    // --- Data Export & Clear ---
    suspend fun buildExportJson(): String = repo.exportLocalDataAsJson()

    fun clearAllLocalData() {
        viewModelScope.launch {
            if (isVpnRunning.value) stopWebsiteVpnService()
            timerEngine.endSession(saveElapsedIfStopwatch = false)
            repo.clearAllLocalData()
            showMessage("All local LOCKIn data cleared")
        }
    }

    class Factory(
        private val context: Context,
        private val container: AppContainer
    ) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            return LockInViewModel(context.applicationContext, container) as T
        }
    }
}
