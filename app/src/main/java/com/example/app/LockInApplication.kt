package com.example.app

import android.app.Application
import android.content.Context
import com.example.analytics.UsageStatsRepository
import com.example.blocker.InstalledAppsRepository
import com.example.blocker.ScheduleAlarmManager
import com.example.data.LockInRepository
import com.example.data.PreferencesManager
import com.example.database.LockInDatabase
import com.example.focus.FocusTimerEngine
import com.example.notifications.NotificationHelper
import com.example.notifications.SoundHapticsManager
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

class LockInApplication : Application() {

    lateinit var container: AppContainer
        private set

    override fun onCreate() {
        super.onCreate()
        container = AppContainer(this)
        container.initialize()
    }
}

class AppContainer(context: Context) {
    private val appContext = context.applicationContext
    private val appScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    val database: LockInDatabase by lazy { LockInDatabase.getInstance(appContext) }
    val preferencesManager: PreferencesManager by lazy { PreferencesManager(appContext) }
    val repository: LockInRepository by lazy { LockInRepository(database, preferencesManager) }
    val notificationHelper: NotificationHelper by lazy { NotificationHelper(appContext) }
    val soundHapticsManager: SoundHapticsManager by lazy { SoundHapticsManager(appContext) }
    val installedAppsRepository: InstalledAppsRepository by lazy { InstalledAppsRepository(appContext) }
    val usageStatsRepository: UsageStatsRepository by lazy {
        UsageStatsRepository(appContext, installedAppsRepository)
    }
    val scheduleAlarmManager: ScheduleAlarmManager by lazy { ScheduleAlarmManager(appContext) }
    val focusTimerEngine: FocusTimerEngine by lazy {
        FocusTimerEngine(
            context = appContext,
            preferencesManager = preferencesManager,
            repository = repository,
            notificationHelper = notificationHelper,
            soundHapticsManager = soundHapticsManager
        )
    }

    fun initialize() {
        notificationHelper.ensureChannels()
        // Touch timer engine so persisted sessions recover promptly on process start
        focusTimerEngine
        appScope.launch {
            repository.ensureAchievementsSeeded()
            repository.syncUserPreferencesMirror()
            val settings = preferencesManager.getSettingsOnce()
            val schedules = repository.getEnabledSchedulesOnce()
            scheduleAlarmManager.syncScheduleAlarms(schedules)
            scheduleAlarmManager.syncDailyReminder(
                enabled = settings.dailyReminderEnabled,
                minuteOfDay = settings.dailyReminderMinuteOfDay
            )
        }
    }
}
