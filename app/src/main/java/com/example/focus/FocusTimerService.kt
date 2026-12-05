package com.example.focus

import android.app.NotificationManager
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.IBinder
import androidx.core.app.ServiceCompat
import com.example.app.LockInApplication
import com.example.domain.TimerStatus
import com.example.notifications.NotificationHelper
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.launch

class FocusTimerService : Service() {

    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    private var observerJob: Job? = null

    companion object {
        const val ACTION_SYNC = "com.example.focus.ACTION_SYNC"
        const val ACTION_PAUSE = "com.example.focus.ACTION_PAUSE"
        const val ACTION_RESUME = "com.example.focus.ACTION_RESUME"
        const val ACTION_STOP = "com.example.focus.ACTION_STOP"
    }

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        val container = (application as LockInApplication).container
        val engine = container.focusTimerEngine
        val notifHelper = container.notificationHelper

        // Immediately enter foreground with current state to comply with Android 12+/14+ FGS rules
        val currentState = engine.timerState.value
        val notification = notifHelper.buildOngoingTimerNotification(
            state = currentState,
            blockingActive = currentState.mode.isFocusType && currentState.status == TimerStatus.RUNNING
        )
        runCatching {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
                ServiceCompat.startForeground(
                    this,
                    NotificationHelper.NOTIF_ID_TIMER_ONGOING,
                    notification,
                    ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE
                )
            } else {
                startForeground(NotificationHelper.NOTIF_ID_TIMER_ONGOING, notification)
            }
        }

        when (intent?.action) {
            ACTION_PAUSE -> engine.pauseSession()
            ACTION_RESUME -> engine.resumeSession()
            ACTION_STOP -> {
                engine.endSession(saveElapsedIfStopwatch = true)
                stopSelfSafely()
                return START_NOT_STICKY
            }
            ACTION_SYNC, null -> {
                if (currentState.status == TimerStatus.IDLE) {
                    serviceScope.launch { engine.restoreFromPersistence() }
                }
            }
        }

        ensureObserving()
        return START_STICKY
    }

    private fun ensureObserving() {
        if (observerJob != null) return
        val container = (application as LockInApplication).container
        val notifManager = getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager
        observerJob = serviceScope.launch {
            combine(
                container.focusTimerEngine.timerState,
                container.preferencesManager.settingsFlow
            ) { state, settings -> state to settings }
                .collect { (state, settings) ->
                    if (state.status == TimerStatus.IDLE) {
                        stopSelfSafely()
                    } else {
                        val blocking = settings.autoBlockDuringFocus &&
                            state.mode.isFocusType &&
                            state.status == TimerStatus.RUNNING
                        val notif = container.notificationHelper.buildOngoingTimerNotification(
                            state = state,
                            blockingActive = blocking
                        )
                        runCatching {
                            notifManager?.notify(NotificationHelper.NOTIF_ID_TIMER_ONGOING, notif)
                        }
                    }
                }
        }
    }

    private fun stopSelfSafely() {
        runCatching {
            ServiceCompat.stopForeground(this, ServiceCompat.STOP_FOREGROUND_REMOVE)
        }
        stopSelf()
    }

    override fun onDestroy() {
        observerJob?.cancel()
        serviceScope.cancel()
        super.onDestroy()
    }
}
