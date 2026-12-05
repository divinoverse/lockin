package com.example.focus

import android.content.Context
import android.content.Intent
import android.os.Build
import com.example.data.LockInRepository
import com.example.data.PersistedTimerSnapshot
import com.example.data.PreferencesManager
import com.example.database.FocusSessionEntity
import com.example.domain.DateUtils
import com.example.domain.TimerMode
import com.example.domain.TimerState
import com.example.domain.TimerStatus
import com.example.domain.UserSettings
import com.example.notifications.NotificationHelper
import com.example.notifications.SoundHapticsManager
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import java.util.UUID

/**
 * Reliable wall-clock time-based Focus Timer Engine.
 * Computes elapsed/remaining seconds from persisted timestamps rather than relying
 * on a fragile UI-thread counter, recovering cleanly after process death or device reboot.
 */
class FocusTimerEngine(
    private val context: Context,
    private val preferencesManager: PreferencesManager,
    private val repository: LockInRepository,
    private val notificationHelper: NotificationHelper,
    private val soundHapticsManager: SoundHapticsManager
) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    private val stateMutex = Mutex()
    private var tickJob: Job? = null

    private val _timerState = MutableStateFlow(TimerState())
    val timerState: StateFlow<TimerState> = _timerState.asStateFlow()

    private val _lastCompletedEvent = MutableStateFlow<CompletedSessionEvent?>(null)
    val lastCompletedEvent: StateFlow<CompletedSessionEvent?> = _lastCompletedEvent.asStateFlow()

    @Volatile
    private var cachedSnapshot: PersistedTimerSnapshot = PersistedTimerSnapshot()

    @Volatile
    private var cachedSettings: UserSettings = UserSettings()

    init {
        scope.launch {
            preferencesManager.settingsFlow.collect { settings ->
                cachedSettings = settings
                if (cachedSnapshot.status == TimerStatus.IDLE) {
                    val planned = defaultDurationSec(cachedSnapshot.mode, settings)
                    _timerState.value = _timerState.value.copy(
                        plannedDurationSec = planned,
                        remainingSec = planned,
                        sessionsBeforeLongBreak = settings.sessionsBeforeLongBreak
                    )
                }
            }
        }
        scope.launch {
            restoreFromPersistence()
        }
    }

    suspend fun restoreFromPersistence() {
        stateMutex.withLock {
            val settings = preferencesManager.getSettingsOnce()
            cachedSettings = settings
            val snap = preferencesManager.getTimerSnapshotOnce()
            cachedSnapshot = snap

            when (snap.status) {
                TimerStatus.IDLE -> {
                    val planned = defaultDurationSec(snap.mode, settings)
                    _timerState.value = TimerState(
                        mode = snap.mode,
                        status = TimerStatus.IDLE,
                        plannedDurationSec = planned,
                        elapsedSec = 0L,
                        remainingSec = planned,
                        subject = snap.subject.ifBlank { "Deep Work" },
                        label = snap.label,
                        notes = snap.notes,
                        completedPomodorosInCycle = snap.completedPomodorosInCycle,
                        sessionsBeforeLongBreak = settings.sessionsBeforeLongBreak
                    )
                    stopTickLoop()
                }
                TimerStatus.PAUSED -> {
                    val elapsed = snap.accumulatedElapsedSec.coerceAtLeast(0L)
                    val remaining = if (snap.mode == TimerMode.STOPWATCH) 0L
                    else (snap.plannedDurationSec - elapsed).coerceAtLeast(0L)
                    _timerState.value = TimerState(
                        sessionUuid = snap.sessionUuid,
                        mode = snap.mode,
                        status = TimerStatus.PAUSED,
                        plannedDurationSec = snap.plannedDurationSec,
                        elapsedSec = elapsed,
                        remainingSec = remaining,
                        subject = snap.subject.ifBlank { "Deep Work" },
                        label = snap.label,
                        notes = snap.notes,
                        completedPomodorosInCycle = snap.completedPomodorosInCycle,
                        sessionsBeforeLongBreak = settings.sessionsBeforeLongBreak,
                        startedAtWallMillis = snap.startedAtWallMillis
                    )
                    stopTickLoop()
                    startOrUpdateForegroundService()
                }
                TimerStatus.RUNNING -> {
                    val now = System.currentTimeMillis()
                    val deltaSec = ((now - snap.lastResumedWallMillis) / 1000L).coerceAtLeast(0L)
                    val totalElapsed = snap.accumulatedElapsedSec + deltaSec

                    if (snap.mode != TimerMode.STOPWATCH && totalElapsed >= snap.plannedDurationSec) {
                        // Completed while app/device was stopped!
                        completeSessionLocked(
                            snap = snap,
                            actualSec = snap.plannedDurationSec,
                            completedWallMillis = (snap.lastResumedWallMillis +
                                (snap.plannedDurationSec - snap.accumulatedElapsedSec).coerceAtLeast(0L) * 1000L)
                                .coerceAtMost(now),
                            silentRecovery = false
                        )
                    } else {
                        updateRunningUiState(snap, totalElapsed, settings)
                        startTickLoop()
                        startOrUpdateForegroundService()
                    }
                }
            }
        }
    }

    fun selectMode(mode: TimerMode) {
        scope.launch {
            stateMutex.withLock {
                if (cachedSnapshot.status != TimerStatus.IDLE) return@withLock
                val settings = preferencesManager.getSettingsOnce()
                cachedSettings = settings
                val planned = defaultDurationSec(mode, settings)
                val next = cachedSnapshot.copy(mode = mode, plannedDurationSec = planned)
                cachedSnapshot = next
                preferencesManager.saveTimerSnapshot(next)
                _timerState.value = _timerState.value.copy(
                    mode = mode,
                    plannedDurationSec = planned,
                    elapsedSec = 0L,
                    remainingSec = planned,
                    sessionsBeforeLongBreak = settings.sessionsBeforeLongBreak
                )
            }
        }
    }

    fun setSubjectAndDetails(subject: String, label: String, notes: String) {
        scope.launch {
            stateMutex.withLock {
                val cleanSubject = subject.trim().ifEmpty { "Deep Work" }
                val next = cachedSnapshot.copy(
                    subject = cleanSubject,
                    label = label.trim().take(60),
                    notes = notes.trim().take(400)
                )
                cachedSnapshot = next
                preferencesManager.saveTimerSnapshot(next)
                _timerState.value = _timerState.value.copy(
                    subject = next.subject,
                    label = next.label,
                    notes = next.notes
                )
            }
        }
    }

    fun setCustomMinutes(minutes: Int) {
        scope.launch {
            val safe = minutes.coerceIn(1, 300)
            val s = preferencesManager.getSettingsOnce()
            preferencesManager.updateTimerDurations(
                pomodoroMin = s.pomodoroFocusMinutes,
                shortBreakMin = s.shortBreakMinutes,
                longBreakMin = s.longBreakMinutes,
                sessionsBeforeLong = s.sessionsBeforeLongBreak,
                customMin = safe
            )
            stateMutex.withLock {
                if (cachedSnapshot.status == TimerStatus.IDLE && cachedSnapshot.mode == TimerMode.CUSTOM) {
                    val planned = safe * 60L
                    cachedSnapshot = cachedSnapshot.copy(plannedDurationSec = planned)
                    preferencesManager.saveTimerSnapshot(cachedSnapshot)
                    _timerState.value = _timerState.value.copy(
                        plannedDurationSec = planned,
                        remainingSec = planned,
                        elapsedSec = 0L
                    )
                }
            }
        }
    }

    fun startSession(modeOverride: TimerMode? = null) {
        scope.launch {
            stateMutex.withLock {
                val settings = preferencesManager.getSettingsOnce()
                cachedSettings = settings
                val mode = modeOverride ?: cachedSnapshot.mode
                if (cachedSnapshot.status == TimerStatus.RUNNING) return@withLock

                val now = System.currentTimeMillis()
                val planned = if (mode == TimerMode.STOPWATCH) 0L else defaultDurationSec(mode, settings)
                val uuid = UUID.randomUUID().toString()
                val next = cachedSnapshot.copy(
                    sessionUuid = uuid,
                    mode = mode,
                    status = TimerStatus.RUNNING,
                    plannedDurationSec = planned,
                    startedAtWallMillis = now,
                    lastResumedWallMillis = now,
                    accumulatedElapsedSec = 0L
                )
                cachedSnapshot = next
                preferencesManager.saveTimerSnapshot(next)
                updateRunningUiState(next, 0L, settings)
                startTickLoop()
                startOrUpdateForegroundService()

                if (mode.isFocusType) {
                    soundHapticsManager.onSessionStart(settings)
                    notificationHelper.postSessionAlert(
                        title = "Focus started · ${next.subject}",
                        body = if (mode == TimerMode.STOPWATCH) "Stopwatch running. Stay locked in."
                        else "${DateUtils.formatDurationSeconds(planned)} ${mode.label} session active.",
                        enabled = settings.notificationsEnabled
                    )
                } else {
                    soundHapticsManager.onBreakStart(settings)
                    notificationHelper.postSessionAlert(
                        title = "${mode.label} started",
                        body = "Step away and recharge for ${DateUtils.formatDurationSeconds(planned)}.",
                        enabled = settings.notificationsEnabled
                    )
                }
            }
        }
    }

    fun pauseSession() {
        scope.launch {
            stateMutex.withLock {
                if (cachedSnapshot.status != TimerStatus.RUNNING) return@withLock
                val now = System.currentTimeMillis()
                val delta = ((now - cachedSnapshot.lastResumedWallMillis) / 1000L).coerceAtLeast(0L)
                val accumulated = cachedSnapshot.accumulatedElapsedSec + delta
                val next = cachedSnapshot.copy(
                    status = TimerStatus.PAUSED,
                    accumulatedElapsedSec = accumulated,
                    lastResumedWallMillis = now
                )
                cachedSnapshot = next
                preferencesManager.saveTimerSnapshot(next)
                stopTickLoop()
                val remaining = if (next.mode == TimerMode.STOPWATCH) 0L
                else (next.plannedDurationSec - accumulated).coerceAtLeast(0L)
                _timerState.value = _timerState.value.copy(
                    status = TimerStatus.PAUSED,
                    elapsedSec = accumulated,
                    remainingSec = remaining
                )
                soundHapticsManager.onButtonTap(cachedSettings)
                startOrUpdateForegroundService()
            }
        }
    }

    fun resumeSession() {
        scope.launch {
            stateMutex.withLock {
                if (cachedSnapshot.status != TimerStatus.PAUSED) return@withLock
                val now = System.currentTimeMillis()
                val next = cachedSnapshot.copy(
                    status = TimerStatus.RUNNING,
                    lastResumedWallMillis = now
                )
                cachedSnapshot = next
                preferencesManager.saveTimerSnapshot(next)
                updateRunningUiState(next, next.accumulatedElapsedSec, cachedSettings)
                soundHapticsManager.onButtonTap(cachedSettings)
                startTickLoop()
                startOrUpdateForegroundService()
            }
        }
    }

    /**
     * Ends an active session early (or finishes a Stopwatch session).
     * Only records real completed focus time (>= 60 seconds for Stopwatch / completed partial if saved).
     */
    fun endSession(saveElapsedIfStopwatch: Boolean = true) {
        scope.launch {
            stateMutex.withLock {
                val snap = cachedSnapshot
                if (snap.status == TimerStatus.IDLE) return@withLock
                val now = System.currentTimeMillis()
                val runningDelta = if (snap.status == TimerStatus.RUNNING) {
                    ((now - snap.lastResumedWallMillis) / 1000L).coerceAtLeast(0L)
                } else 0L
                val actualElapsed = (snap.accumulatedElapsedSec + runningDelta).coerceAtLeast(0L)

                if (snap.mode == TimerMode.STOPWATCH && saveElapsedIfStopwatch && actualElapsed >= 60L) {
                    completeSessionLocked(snap, actualElapsed, now, silentRecovery = false)
                } else if (snap.mode.isFocusType && actualElapsed >= 60L &&
                    snap.plannedDurationSec > 0L && actualElapsed >= snap.plannedDurationSec
                ) {
                    completeSessionLocked(snap, snap.plannedDurationSec, now, silentRecovery = false)
                } else {
                    // Ended before completion: log non-completed record ONLY if discarded? No, prompt says:
                    // "Only count actual completed focus time in productivity statistics."
                    if (snap.mode.isFocusType && actualElapsed >= 60L) {
                        val uuid = snap.sessionUuid.ifBlank { UUID.randomUUID().toString() }
                        repository.recordSession(
                            FocusSessionEntity(
                                sessionUuid = uuid,
                                mode = snap.mode.name,
                                subject = snap.subject.ifBlank { "Deep Work" },
                                label = snap.label,
                                notes = snap.notes,
                                plannedDurationSec = snap.plannedDurationSec,
                                actualDurationSec = actualElapsed,
                                isCompleted = false,
                                startedAtMillis = snap.startedAtWallMillis.takeIf { it > 0L } ?: (now - actualElapsed * 1000L),
                                completedAtMillis = now,
                                dateKey = DateUtils.dateKeyFor(now)
                            )
                        )
                    }
                    resetToIdleLocked(snap.mode, snap.completedPomodorosInCycle)
                }
                soundHapticsManager.onButtonTap(cachedSettings)
            }
        }
    }

    fun dismissCompletedBanner() {
        _lastCompletedEvent.value = null
    }

    private suspend fun completeSessionLocked(
        snap: PersistedTimerSnapshot,
        actualSec: Long,
        completedWallMillis: Long,
        silentRecovery: Boolean
    ) {
        val settings = cachedSettings
        val uuid = snap.sessionUuid.ifBlank { UUID.randomUUID().toString() }
        val isFocus = snap.mode.isFocusType

        val entity = FocusSessionEntity(
            sessionUuid = uuid,
            mode = snap.mode.name,
            subject = snap.subject.ifBlank { "Deep Work" },
            label = snap.label,
            notes = snap.notes,
            plannedDurationSec = if (snap.mode == TimerMode.STOPWATCH) actualSec else snap.plannedDurationSec,
            actualDurationSec = actualSec,
            isCompleted = true,
            startedAtMillis = snap.startedAtWallMillis.takeIf { it > 0L } ?: (completedWallMillis - actualSec * 1000L),
            completedAtMillis = completedWallMillis,
            dateKey = DateUtils.dateKeyFor(completedWallMillis)
        )
        val inserted = repository.recordSession(entity)

        val nextCycleCount = when {
            snap.mode == TimerMode.POMODORO -> snap.completedPomodorosInCycle + 1
            snap.mode == TimerMode.LONG_BREAK -> 0
            else -> snap.completedPomodorosInCycle
        }

        val suggestedNextMode = when (snap.mode) {
            TimerMode.POMODORO -> {
                if (nextCycleCount > 0 && nextCycleCount % settings.sessionsBeforeLongBreak == 0) {
                    TimerMode.LONG_BREAK
                } else {
                    TimerMode.SHORT_BREAK
                }
            }
            TimerMode.SHORT_BREAK, TimerMode.LONG_BREAK -> TimerMode.POMODORO
            TimerMode.CUSTOM -> TimerMode.CUSTOM
            TimerMode.STOPWATCH -> TimerMode.STOPWATCH
        }

        resetToIdleLocked(suggestedNextMode, nextCycleCount)

        if (inserted && !silentRecovery) {
            soundHapticsManager.onSessionComplete(settings)
            val durationLabel = DateUtils.formatDurationSeconds(actualSec)
            if (isFocus) {
                notificationHelper.postSessionAlert(
                    title = "Focus session completed",
                    body = "$durationLabel of ${snap.subject} saved. Ready for ${suggestedNextMode.label.lowercase()}?",
                    enabled = settings.notificationsEnabled
                )
            } else {
                notificationHelper.postSessionAlert(
                    title = "${snap.mode.label} complete",
                    body = "Recharge finished. Tap to begin your next focus block.",
                    enabled = settings.notificationsEnabled
                )
            }
            _lastCompletedEvent.value = CompletedSessionEvent(
                mode = snap.mode,
                subject = snap.subject,
                actualDurationSec = actualSec,
                suggestedNextMode = suggestedNextMode,
                timestamp = completedWallMillis
            )
        }
    }

    private suspend fun resetToIdleLocked(nextMode: TimerMode, cycleCount: Int) {
        stopTickLoop()
        val settings = cachedSettings
        val planned = defaultDurationSec(nextMode, settings)
        val idleSnap = cachedSnapshot.copy(
            sessionUuid = "",
            mode = nextMode,
            status = TimerStatus.IDLE,
            plannedDurationSec = planned,
            startedAtWallMillis = 0L,
            lastResumedWallMillis = 0L,
            accumulatedElapsedSec = 0L,
            completedPomodorosInCycle = cycleCount
        )
        cachedSnapshot = idleSnap
        preferencesManager.saveTimerSnapshot(idleSnap)
        _timerState.value = TimerState(
            sessionUuid = "",
            mode = nextMode,
            status = TimerStatus.IDLE,
            plannedDurationSec = planned,
            elapsedSec = 0L,
            remainingSec = planned,
            subject = idleSnap.subject.ifBlank { "Deep Work" },
            label = idleSnap.label,
            notes = idleSnap.notes,
            completedPomodorosInCycle = cycleCount,
            sessionsBeforeLongBreak = settings.sessionsBeforeLongBreak
        )
        stopForegroundService()
    }

    private fun updateRunningUiState(
        snap: PersistedTimerSnapshot,
        elapsedSec: Long,
        settings: UserSettings
    ) {
        val remaining = if (snap.mode == TimerMode.STOPWATCH) 0L
        else (snap.plannedDurationSec - elapsedSec).coerceAtLeast(0L)
        _timerState.value = TimerState(
            sessionUuid = snap.sessionUuid,
            mode = snap.mode,
            status = TimerStatus.RUNNING,
            plannedDurationSec = snap.plannedDurationSec,
            elapsedSec = elapsedSec,
            remainingSec = remaining,
            subject = snap.subject.ifBlank { "Deep Work" },
            label = snap.label,
            notes = snap.notes,
            completedPomodorosInCycle = snap.completedPomodorosInCycle,
            sessionsBeforeLongBreak = settings.sessionsBeforeLongBreak,
            startedAtWallMillis = snap.startedAtWallMillis
        )
    }

    private fun startTickLoop() {
        tickJob?.cancel()
        tickJob = scope.launch {
            while (isActive) {
                delay(1000L)
                stateMutex.withLock {
                    val snap = cachedSnapshot
                    if (snap.status != TimerStatus.RUNNING) return@withLock
                    val now = System.currentTimeMillis()
                    val delta = ((now - snap.lastResumedWallMillis) / 1000L).coerceAtLeast(0L)
                    val totalElapsed = snap.accumulatedElapsedSec + delta
                    if (snap.mode != TimerMode.STOPWATCH && totalElapsed >= snap.plannedDurationSec) {
                        completeSessionLocked(snap, snap.plannedDurationSec, now, silentRecovery = false)
                    } else {
                        updateRunningUiState(snap, totalElapsed, cachedSettings)
                    }
                }
            }
        }
    }

    private fun stopTickLoop() {
        tickJob?.cancel()
        tickJob = null
    }

    private fun startOrUpdateForegroundService() {
        runCatching {
            val intent = Intent(context, FocusTimerService::class.java).apply {
                action = FocusTimerService.ACTION_SYNC
            }
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                context.startForegroundService(intent)
            } else {
                context.startService(intent)
            }
        }
    }

    private fun stopForegroundService() {
        runCatching {
            context.stopService(Intent(context, FocusTimerService::class.java))
        }
    }

    companion object {
        fun defaultDurationSec(mode: TimerMode, settings: UserSettings): Long = when (mode) {
            TimerMode.POMODORO -> settings.pomodoroFocusMinutes * 60L
            TimerMode.CUSTOM -> settings.customCountdownMinutes * 60L
            TimerMode.STOPWATCH -> 0L
            TimerMode.SHORT_BREAK -> settings.shortBreakMinutes * 60L
            TimerMode.LONG_BREAK -> settings.longBreakMinutes * 60L
        }
    }
}

data class CompletedSessionEvent(
    val mode: TimerMode,
    val subject: String,
    val actualDurationSec: Long,
    val suggestedNextMode: TimerMode,
    val timestamp: Long
)
