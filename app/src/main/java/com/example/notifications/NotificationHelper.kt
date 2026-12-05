package com.example.notifications

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import com.example.MainActivity
import com.example.R
import com.example.domain.DateUtils
import com.example.domain.TimerState
import com.example.domain.TimerStatus
import com.example.focus.FocusTimerService
import com.example.permissions.PermissionHelper

class NotificationHelper(private val context: Context) {

    companion object {
        const val CHANNEL_TIMER_ONGOING = "lockin_timer_ongoing"
        const val CHANNEL_TIMER_ALERTS = "lockin_timer_alerts"
        const val CHANNEL_BLOCKER = "lockin_blocker"
        const val CHANNEL_REMINDERS = "lockin_reminders"

        const val NOTIF_ID_TIMER_ONGOING = 1001
        const val NOTIF_ID_TIMER_ALERT = 1002
        const val NOTIF_ID_VPN_ONGOING = 1003
        const val NOTIF_ID_SCHEDULE = 1004
        const val NOTIF_ID_DAILY_REMINDER = 1005
    }

    fun ensureChannels() {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return
        val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager
            ?: return

        val channels = listOf(
            NotificationChannel(
                CHANNEL_TIMER_ONGOING,
                context.getString(R.string.channel_timer_ongoing_name),
                NotificationManager.IMPORTANCE_LOW
            ).apply {
                description = context.getString(R.string.channel_timer_ongoing_desc)
                setShowBadge(false)
            },
            NotificationChannel(
                CHANNEL_TIMER_ALERTS,
                context.getString(R.string.channel_timer_alerts_name),
                NotificationManager.IMPORTANCE_HIGH
            ).apply {
                description = context.getString(R.string.channel_timer_alerts_desc)
                enableVibration(true)
            },
            NotificationChannel(
                CHANNEL_BLOCKER,
                context.getString(R.string.channel_blocker_name),
                NotificationManager.IMPORTANCE_LOW
            ).apply {
                description = context.getString(R.string.channel_blocker_desc)
                setShowBadge(false)
            },
            NotificationChannel(
                CHANNEL_REMINDERS,
                context.getString(R.string.channel_reminders_name),
                NotificationManager.IMPORTANCE_DEFAULT
            ).apply {
                description = context.getString(R.string.channel_reminders_desc)
            }
        )
        manager.createNotificationChannels(channels)
    }

    fun buildOngoingTimerNotification(state: TimerState, blockingActive: Boolean): Notification {
        ensureChannels()
        val openIntent = PendingIntent.getActivity(
            context,
            10,
            Intent(context, MainActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
            },
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val clock = DateUtils.formatTimerClock(state.displaySeconds)
        val statusLabel = if (state.status == TimerStatus.PAUSED) "Paused" else state.mode.label
        val title = "$statusLabel · $clock"
        val shieldNote = if (blockingActive) " · Shield active" else ""
        val contentText = buildString {
            append(state.subject)
            if (state.label.isNotBlank()) append(" — ${state.label}")
            append(shieldNote)
        }

        val toggleAction = if (state.status == TimerStatus.RUNNING) {
            NotificationCompat.Action.Builder(
                android.R.drawable.ic_media_pause,
                "Pause",
                servicePendingIntent(FocusTimerService.ACTION_PAUSE, 11)
            ).build()
        } else {
            NotificationCompat.Action.Builder(
                android.R.drawable.ic_media_play,
                "Resume",
                servicePendingIntent(FocusTimerService.ACTION_RESUME, 12)
            ).build()
        }

        val stopAction = NotificationCompat.Action.Builder(
            android.R.drawable.ic_menu_close_clear_cancel,
            "End",
            servicePendingIntent(FocusTimerService.ACTION_STOP, 13)
        ).build()

        return NotificationCompat.Builder(context, CHANNEL_TIMER_ONGOING)
            .setSmallIcon(android.R.drawable.ic_lock_idle_alarm)
            .setContentTitle(title)
            .setContentText(contentText)
            .setContentIntent(openIntent)
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setSilent(true)
            .setCategory(NotificationCompat.CATEGORY_PROGRESS)
            .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
            .addAction(toggleAction)
            .addAction(stopAction)
            .build()
    }

    fun buildVpnOngoingNotification(blockedCount: Int, disconnectPendingIntent: PendingIntent): Notification {
        ensureChannels()
        val openIntent = PendingIntent.getActivity(
            context,
            20,
            Intent(context, MainActivity::class.java),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        return NotificationCompat.Builder(context, CHANNEL_BLOCKER)
            .setSmallIcon(android.R.drawable.ic_lock_lock)
            .setContentTitle("LOCKIn Website Shield active")
            .setContentText("Local on-device DNS filter · $blockedCount domains enabled")
            .setContentIntent(openIntent)
            .setOngoing(true)
            .setSilent(true)
            .addAction(
                android.R.drawable.ic_menu_close_clear_cancel,
                "Disconnect",
                disconnectPendingIntent
            )
            .build()
    }

    fun postSessionAlert(title: String, body: String, enabled: Boolean) {
        if (!enabled || !PermissionHelper.hasNotificationPermission(context)) return
        ensureChannels()
        val openIntent = PendingIntent.getActivity(
            context,
            30,
            Intent(context, MainActivity::class.java),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        val notification = NotificationCompat.Builder(context, CHANNEL_TIMER_ALERTS)
            .setSmallIcon(android.R.drawable.ic_lock_idle_alarm)
            .setContentTitle(title)
            .setContentText(body)
            .setAutoCancel(true)
            .setContentIntent(openIntent)
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .build()
        runCatching {
            NotificationManagerCompat.from(context).notify(NOTIF_ID_TIMER_ALERT, notification)
        }
    }

    fun postScheduleAlert(title: String, body: String, enabled: Boolean) {
        if (!enabled || !PermissionHelper.hasNotificationPermission(context)) return
        ensureChannels()
        val notification = NotificationCompat.Builder(context, CHANNEL_BLOCKER)
            .setSmallIcon(android.R.drawable.ic_lock_lock)
            .setContentTitle(title)
            .setContentText(body)
            .setAutoCancel(true)
            .build()
        runCatching {
            NotificationManagerCompat.from(context).notify(NOTIF_ID_SCHEDULE, notification)
        }
    }

    fun postDailyReminder(goalMinutes: Int, enabled: Boolean) {
        if (!enabled || !PermissionHelper.hasNotificationPermission(context)) return
        ensureChannels()
        val openIntent = PendingIntent.getActivity(
            context,
            40,
            Intent(context, MainActivity::class.java),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        val notification = NotificationCompat.Builder(context, CHANNEL_REMINDERS)
            .setSmallIcon(android.R.drawable.ic_lock_idle_alarm)
            .setContentTitle("Time to LOCKIn")
            .setContentText("Your daily target is ${DateUtils.formatDurationMinutes(goalMinutes)}. Start a quick focus block.")
            .setAutoCancel(true)
            .setContentIntent(openIntent)
            .build()
        runCatching {
            NotificationManagerCompat.from(context).notify(NOTIF_ID_DAILY_REMINDER, notification)
        }
    }

    private fun servicePendingIntent(action: String, requestCode: Int): PendingIntent {
        val intent = Intent(context, FocusTimerService::class.java).apply { this.action = action }
        return PendingIntent.getService(
            context,
            requestCode,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
    }
}
