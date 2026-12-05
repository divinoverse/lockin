package com.example.blocker

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.example.app.LockInApplication
import com.example.database.BlockingScheduleEntity
import com.example.domain.DateUtils
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import java.util.Calendar

/**
 * Coordinates battery-friendly AlarmManager notifications for blocking schedules and daily reminders.
 * Uses setAndAllowWhileIdle (no restricted SCHEDULE_EXACT_ALARM permission required).
 * Real-time blocking enforcement inside LockInAccessibilityService evaluates schedules dynamically.
 */
class ScheduleAlarmManager(private val context: Context) {

    companion object {
        const val EXTRA_TYPE = "extra_alarm_type"
        const val EXTRA_SCHEDULE_NAME = "extra_schedule_name"
        const val TYPE_SCHEDULE_START = "schedule_start"
        const val TYPE_DAILY_REMINDER = "daily_reminder"
        private const val REQUEST_DAILY_REMINDER = 9000
    }

    fun syncScheduleAlarms(schedules: List<BlockingScheduleEntity>) {
        val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as? AlarmManager ?: return
        schedules.forEach { schedule ->
            val requestCode = (4000 + (schedule.id % 4000)).toInt()
            val intent = Intent(context, ScheduleAlarmReceiver::class.java).apply {
                putExtra(EXTRA_TYPE, TYPE_SCHEDULE_START)
                putExtra(EXTRA_SCHEDULE_NAME, schedule.name)
            }
            val pi = PendingIntent.getBroadcast(
                context,
                requestCode,
                intent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
            alarmManager.cancel(pi)
            if (!schedule.isEnabled || schedule.weekdaysMask == 0) return@forEach

            val nextTrigger = nextOccurrenceMillis(schedule.startMinuteOfDay, schedule.weekdaysMask)
                ?: return@forEach
            runCatching {
                alarmManager.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, nextTrigger, pi)
            }
        }
    }

    fun syncDailyReminder(enabled: Boolean, minuteOfDay: Int) {
        val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as? AlarmManager ?: return
        val intent = Intent(context, ScheduleAlarmReceiver::class.java).apply {
            putExtra(EXTRA_TYPE, TYPE_DAILY_REMINDER)
        }
        val pi = PendingIntent.getBroadcast(
            context,
            REQUEST_DAILY_REMINDER,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        alarmManager.cancel(pi)
        if (!enabled) return

        val next = nextOccurrenceMillis(minuteOfDay, 0b1111111) ?: return
        runCatching {
            alarmManager.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, next, pi)
        }
    }

    private fun nextOccurrenceMillis(minuteOfDay: Int, weekdaysMask: Int): Long? {
        val now = System.currentTimeMillis()
        val hour = (minuteOfDay / 60).coerceIn(0, 23)
        val min = (minuteOfDay % 60).coerceIn(0, 59)

        for (dayOffset in 0..7) {
            val cal = Calendar.getInstance().apply {
                timeInMillis = now
                add(Calendar.DAY_OF_YEAR, dayOffset)
                set(Calendar.HOUR_OF_DAY, hour)
                set(Calendar.MINUTE, min)
                set(Calendar.SECOND, 0)
                set(Calendar.MILLISECOND, 0)
            }
            val bit = DateUtils.weekdayBitForCalendar(cal)
            if ((weekdaysMask and bit) != 0 && cal.timeInMillis > now + 5_000L) {
                return cal.timeInMillis
            }
        }
        return null
    }
}

class ScheduleAlarmReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent?) {
        val app = context.applicationContext as? LockInApplication ?: return
        val pending = goAsync()
        CoroutineScope(Dispatchers.IO).launch {
            try {
                val container = app.container
                val settings = container.preferencesManager.getSettingsOnce()
                when (intent?.getStringExtra(ScheduleAlarmManager.EXTRA_TYPE)) {
                    ScheduleAlarmManager.TYPE_SCHEDULE_START -> {
                        val name = intent.getStringExtra(ScheduleAlarmManager.EXTRA_SCHEDULE_NAME) ?: "Focus Schedule"
                        container.notificationHelper.postScheduleAlert(
                            title = "Scheduled blocking active",
                            body = "$name is now guarding your selected apps.",
                            enabled = settings.notificationsEnabled
                        )
                        val schedules = container.repository.getEnabledSchedulesOnce()
                        container.scheduleAlarmManager.syncScheduleAlarms(schedules)
                    }
                    ScheduleAlarmManager.TYPE_DAILY_REMINDER -> {
                        if (settings.dailyReminderEnabled) {
                            container.notificationHelper.postDailyReminder(
                                goalMinutes = settings.dailyFocusGoalMinutes,
                                enabled = settings.notificationsEnabled
                            )
                            container.scheduleAlarmManager.syncDailyReminder(
                                enabled = true,
                                minuteOfDay = settings.dailyReminderMinuteOfDay
                            )
                        }
                    }
                }
            } finally {
                pending.finish()
            }
        }
    }
}

class BootRecoveryReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent?) {
        val action = intent?.action ?: return
        if (action != Intent.ACTION_BOOT_COMPLETED &&
            action != Intent.ACTION_TIMEZONE_CHANGED &&
            action != Intent.ACTION_TIME_CHANGED
        ) return

        val app = context.applicationContext as? LockInApplication ?: return
        val pending = goAsync()
        CoroutineScope(Dispatchers.IO).launch {
            try {
                val container = app.container
                container.focusTimerEngine.restoreFromPersistence()
                val settings = container.preferencesManager.getSettingsOnce()
                val schedules = container.repository.getEnabledSchedulesOnce()
                container.scheduleAlarmManager.syncScheduleAlarms(schedules)
                container.scheduleAlarmManager.syncDailyReminder(
                    enabled = settings.dailyReminderEnabled,
                    minuteOfDay = settings.dailyReminderMinuteOfDay
                )
            } finally {
                pending.finish()
            }
        }
    }
}
