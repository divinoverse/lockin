package com.example.blocker

import android.accessibilityservice.AccessibilityService
import android.content.Intent
import android.view.accessibility.AccessibilityEvent
import com.example.app.LockInApplication
import com.example.database.BlockedAppEntity
import com.example.database.BlockingScheduleEntity
import com.example.domain.BlockingScreenMode
import com.example.domain.TimerState
import com.example.domain.UserSettings
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

/**
 * Minimal, privacy-preserving AccessibilityService for user-authorized distraction blocking.
 *
 * Strictly listens ONLY to TYPE_WINDOW_STATE_CHANGED to identify the foreground package name.
 * Does NOT read window contents, keystrokes, messages, notifications, or passwords.
 * Never transmits any data off-device. Never blocks emergency calls or Android Settings.
 */
class LockInAccessibilityService : AccessibilityService() {

    private var scope: CoroutineScope? = null

    @Volatile
    private var latestSettings: UserSettings = UserSettings()

    @Volatile
    private var latestTimer: TimerState = TimerState()

    @Volatile
    private var latestBlockedApps: List<BlockedAppEntity> = emptyList()

    @Volatile
    private var latestSchedules: List<BlockingScheduleEntity> = emptyList()

    private var lastBlockedPackage: String = ""
    private var lastBlockTriggeredMillis: Long = 0L

    companion object {
        private val _isConnected = MutableStateFlow(false)
        val isConnected: StateFlow<Boolean> = _isConnected.asStateFlow()

        private const val DEBOUNCE_MS = 950L
    }

    override fun onServiceConnected() {
        super.onServiceConnected()
        _isConnected.value = true
        scope?.cancel()
        val newScope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
        scope = newScope

        val app = application as? LockInApplication ?: return
        val container = app.container

        newScope.launch {
            container.preferencesManager.settingsFlow.collect { latestSettings = it }
        }
        newScope.launch {
            container.focusTimerEngine.timerState.collect { latestTimer = it }
        }
        newScope.launch {
            container.repository.blockedAppsOnly.collect { latestBlockedApps = it }
        }
        newScope.launch {
            container.repository.schedules.collect { latestSchedules = it }
        }
    }

    override fun onAccessibilityEvent(event: AccessibilityEvent?) {
        if (event == null || event.eventType != AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED) return
        val foregroundPackage = event.packageName?.toString()?.takeIf { it.isNotBlank() } ?: return
        if (foregroundPackage == packageName) return

        val now = System.currentTimeMillis()
        val evaluation = BlockingEvaluator.evaluate(
            settings = latestSettings,
            timerState = latestTimer,
            schedules = latestSchedules,
            nowMillis = now
        )
        val blockedEntry = BlockingEvaluator.shouldBlockPackage(
            packageName = foregroundPackage,
            ownPackageName = packageName,
            blockedApps = latestBlockedApps,
            evaluation = evaluation
        ) ?: return

        // Debounce to prevent repeated rapid launches on multi-window/dialog transitions
        if (foregroundPackage == lastBlockedPackage && (now - lastBlockTriggeredMillis) < DEBOUNCE_MS) {
            return
        }
        lastBlockedPackage = foregroundPackage
        lastBlockTriggeredMillis = now

        val targetClass = when (latestSettings.blockingScreenMode) {
            BlockingScreenMode.FULL_SCREEN -> BlockOverlayActivity::class.java
            BlockingScreenMode.MINIMAL -> MinimalBlockOverlayActivity::class.java
        }

        val overlayIntent = Intent(this, targetClass).apply {
            addFlags(
                Intent.FLAG_ACTIVITY_NEW_TASK or
                    Intent.FLAG_ACTIVITY_CLEAR_TOP or
                    Intent.FLAG_ACTIVITY_SINGLE_TOP
            )
            putExtra(BlockOverlayActivity.EXTRA_BLOCKED_APP_NAME, blockedEntry.appName)
            putExtra(BlockOverlayActivity.EXTRA_BLOCKED_PACKAGE, blockedEntry.packageName)
            putExtra(BlockOverlayActivity.EXTRA_REASON, evaluation.reason)
            putExtra(BlockOverlayActivity.EXTRA_REMAINING_SEC, evaluation.remainingSec ?: -1L)
            putExtra(BlockOverlayActivity.EXTRA_GOAL_MIN, latestSettings.dailyFocusGoalMinutes)
            putExtra(BlockOverlayActivity.EXTRA_IS_PREVIEW, false)
        }
        runCatching { startActivity(overlayIntent) }
    }

    override fun onInterrupt() {
        // Keep connection state clean without crashing
    }

    override fun onUnbind(intent: Intent?): Boolean {
        _isConnected.value = false
        scope?.cancel()
        scope = null
        return super.onUnbind(intent)
    }

    override fun onDestroy() {
        _isConnected.value = false
        scope?.cancel()
        scope = null
        super.onDestroy()
    }
}
