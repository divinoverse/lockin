package com.example.data

import com.example.database.AchievementEntity
import com.example.database.BlockedAppEntity
import com.example.database.BlockedWebsiteEntity
import com.example.database.BlockingScheduleEntity
import com.example.database.DailyUsageSummaryEntity
import com.example.database.FocusSessionEntity
import com.example.database.HabitCompletionEntity
import com.example.database.HabitEntity
import com.example.database.LockInDatabase
import com.example.database.UserPreferencesEntity
import com.example.domain.DateUtils
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import org.json.JSONArray
import org.json.JSONObject

class LockInRepository(
    private val db: LockInDatabase,
    private val preferencesManager: PreferencesManager
) {
    private val sessionDao = db.focusSessionDao()
    private val blockedAppDao = db.blockedAppDao()
    private val scheduleDao = db.blockingScheduleDao()
    private val websiteDao = db.blockedWebsiteDao()
    private val usageDao = db.dailyUsageSummaryDao()
    private val habitDao = db.habitDao()
    private val achievementDao = db.achievementDao()
    private val userPrefsDao = db.userPreferencesDao()

    val allSessions: Flow<List<FocusSessionEntity>> = sessionDao.observeAllSessions()
    val recentSessions: Flow<List<FocusSessionEntity>> = sessionDao.observeRecentSessions(60)
    val totalFocusSeconds: Flow<Long> = sessionDao.observeTotalFocusSeconds()
    val totalCompletedSessions: Flow<Int> = sessionDao.observeTotalCompletedSessions()
    val activeFocusDates: Flow<List<String>> = sessionDao.observeActiveFocusDates()

    val currentStreakDays: Flow<Int> = activeFocusDates.map { computeStreak(it) }

    val allBlockedApps: Flow<List<BlockedAppEntity>> = blockedAppDao.observeAll()
    val blockedAppsOnly: Flow<List<BlockedAppEntity>> = blockedAppDao.observeBlockedOnly()
    val schedules: Flow<List<BlockingScheduleEntity>> = scheduleDao.observeAll()
    val blockedWebsites: Flow<List<BlockedWebsiteEntity>> = websiteDao.observeAll()
    val enabledWebsites: Flow<List<BlockedWebsiteEntity>> = websiteDao.observeEnabled()
    val recentUsageSummaries: Flow<List<DailyUsageSummaryEntity>> = usageDao.observeRecent(30)
    val activeHabits: Flow<List<HabitEntity>> = habitDao.observeActiveHabits()
    val achievements: Flow<List<AchievementEntity>> = achievementDao.observeAll()

    fun observeFocusSecondsForDate(dateKey: String): Flow<Long> =
        sessionDao.observeFocusSecondsForDate(dateKey)

    fun observeCompletedCountForDate(dateKey: String): Flow<Int> =
        sessionDao.observeCompletedCountForDate(dateKey)

    fun observeSessionsSince(fromDateKey: String): Flow<List<FocusSessionEntity>> =
        sessionDao.observeSessionsSince(fromDateKey)

    fun observeHabitCompletionsSince(fromDateKey: String): Flow<List<HabitCompletionEntity>> =
        habitDao.observeCompletionsSince(fromDateKey)

    suspend fun ensureAchievementsSeeded() {
        achievementDao.insertAllIgnore(LockInDatabase.defaultAchievements())
    }

    suspend fun recordSession(session: FocusSessionEntity): Boolean {
        val insertedId = sessionDao.insertSessionIgnoreDuplicate(session)
        if (insertedId > 0L) {
            reevaluateAchievements()
            return true
        }
        return false
    }

    suspend fun deleteSession(id: Long) {
        sessionDao.deleteSessionById(id)
        reevaluateAchievements()
    }

    suspend fun toggleAppBlocked(
        packageName: String,
        appName: String,
        groupName: String,
        currentlyBlocked: Boolean,
        isDistracting: Boolean = true
    ) {
        blockedAppDao.upsert(
            BlockedAppEntity(
                packageName = packageName,
                appName = appName,
                groupName = groupName,
                isBlocked = !currentlyBlocked,
                isDistracting = isDistracting,
                updatedAtMillis = System.currentTimeMillis()
            )
        )
        reevaluateAchievements()
    }

    suspend fun upsertBlockedApp(entity: BlockedAppEntity) {
        blockedAppDao.upsert(entity)
        reevaluateAchievements()
    }

    suspend fun clearAllBlockedApps() {
        blockedAppDao.clearAllBlockedFlags()
    }

    suspend fun getBlockedAppsOnce(): List<BlockedAppEntity> = blockedAppDao.getBlockedOnce()

    suspend fun saveSchedule(schedule: BlockingScheduleEntity): Long = scheduleDao.upsert(schedule)

    suspend fun setScheduleEnabled(id: Long, enabled: Boolean) = scheduleDao.setEnabled(id, enabled)

    suspend fun deleteSchedule(id: Long) = scheduleDao.deleteById(id)

    suspend fun getEnabledSchedulesOnce(): List<BlockingScheduleEntity> = scheduleDao.getEnabledOnce()

    suspend fun addOrUpdateWebsite(rawDomain: String, listName: String = "Default", enabled: Boolean = true): Boolean {
        val normalized = normalizeDomain(rawDomain) ?: return false
        websiteDao.upsert(
            BlockedWebsiteEntity(
                domain = normalized,
                listName = listName.trim().ifEmpty { "Default" },
                isEnabled = enabled,
                createdAtMillis = System.currentTimeMillis()
            )
        )
        return true
    }

    suspend fun setWebsiteEnabled(domain: String, enabled: Boolean) = websiteDao.setEnabled(domain, enabled)

    suspend fun deleteWebsite(domain: String) = websiteDao.deleteByDomain(domain)

    suspend fun getEnabledWebsitesOnce(): List<BlockedWebsiteEntity> = websiteDao.getEnabledOnce()

    suspend fun saveDailyUsageSummary(summary: DailyUsageSummaryEntity) {
        usageDao.upsert(summary)
    }

    suspend fun saveHabit(habit: HabitEntity): Long = habitDao.upsertHabit(habit)

    suspend fun deleteHabit(id: Long) = habitDao.deleteHabitById(id)

    suspend fun toggleHabitCompletion(habitId: Long, dateKey: String = DateUtils.dateKeyFor()) {
        val existing = habitDao.getCompletion(habitId, dateKey)
        if (existing != null && existing.isCompleted) {
            habitDao.deleteCompletion(habitId, dateKey)
        } else {
            habitDao.upsertCompletion(
                HabitCompletionEntity(
                    habitId = habitId,
                    dateKey = dateKey,
                    isCompleted = true,
                    completedAtMillis = System.currentTimeMillis()
                )
            )
        }
        reevaluateAchievements()
    }

    suspend fun syncUserPreferencesMirror() {
        val s = preferencesManager.getSettingsOnce()
        userPrefsDao.upsert(
            UserPreferencesEntity(
                id = 1,
                dailyFocusGoalMinutes = s.dailyFocusGoalMinutes,
                weeklyFocusGoalMinutes = s.weeklyFocusGoalMinutes,
                themeMode = s.themeMode.name,
                blockingScreenMode = s.blockingScreenMode.name,
                updatedAtMillis = System.currentTimeMillis()
            )
        )
    }

    /**
     * Evaluates every achievement strictly against real recorded database rows.
     * Never awards achievements from fabricated or incomplete state.
     */
    suspend fun reevaluateAchievements() {
        ensureAchievementsSeeded()
        val existing = achievementDao.getAllOnce()
        val sessions = sessionDao.getAllSessionsOnce()
        val focusSessions = sessions.filter {
            it.isCompleted && (it.mode == "POMODORO" || it.mode == "CUSTOM" || it.mode == "STOPWATCH")
        }
        val completedCount = focusSessions.size
        val totalFocusMinutes = (focusSessions.sumOf { it.actualDurationSec } / 60L).toInt()
        val activeDates = focusSessions.filter { it.actualDurationSec >= 60L }
            .map { it.dateKey }.distinct().sortedDescending()
        val streak = computeStreak(activeDates)
        val blockedCount = blockedAppDao.getBlockedOnce().size
        val habitCompletions = habitDao.getAllCompletionsOnce().count { it.isCompleted }
        val now = System.currentTimeMillis()

        val updated = existing.map { ach ->
            val current = when (ach.code) {
                "first_session", "sessions_4", "sessions_20" -> completedCount
                "hours_1", "hours_10" -> totalFocusMinutes
                "streak_3", "streak_7" -> streak
                "shield_setup" -> blockedCount
                "habit_7" -> habitCompletions
                else -> ach.currentValue
            }
            val unlocked = ach.isUnlocked || current >= ach.targetValue
            ach.copy(
                currentValue = current.coerceAtMost(ach.targetValue),
                isUnlocked = unlocked,
                unlockedAtMillis = if (unlocked) (ach.unlockedAtMillis ?: now) else null
            )
        }
        achievementDao.upsertAll(updated)
    }

    suspend fun exportLocalDataAsJson(): String {
        val settings = preferencesManager.getSettingsOnce()
        val root = JSONObject()
        root.put("app", "LOCKIn")
        root.put("exportedAtMillis", System.currentTimeMillis())
        root.put("settings", JSONObject().apply {
            put("themeMode", settings.themeMode.name)
            put("dailyFocusGoalMinutes", settings.dailyFocusGoalMinutes)
            put("weeklyFocusGoalMinutes", settings.weeklyFocusGoalMinutes)
            put("pomodoroFocusMinutes", settings.pomodoroFocusMinutes)
            put("shortBreakMinutes", settings.shortBreakMinutes)
            put("longBreakMinutes", settings.longBreakMinutes)
            put("blockingScreenMode", settings.blockingScreenMode.name)
        })

        val sessionsArr = JSONArray()
        sessionDao.getAllSessionsOnce().forEach { s ->
            sessionsArr.put(JSONObject().apply {
                put("uuid", s.sessionUuid)
                put("mode", s.mode)
                put("subject", s.subject)
                put("label", s.label)
                put("notes", s.notes)
                put("plannedDurationSec", s.plannedDurationSec)
                put("actualDurationSec", s.actualDurationSec)
                put("isCompleted", s.isCompleted)
                put("startedAtMillis", s.startedAtMillis)
                put("completedAtMillis", s.completedAtMillis)
                put("dateKey", s.dateKey)
            })
        }
        root.put("focusSessions", sessionsArr)

        val appsArr = JSONArray()
        blockedAppDao.getAllOnce().forEach { a ->
            appsArr.put(JSONObject().apply {
                put("packageName", a.packageName)
                put("appName", a.appName)
                put("groupName", a.groupName)
                put("isBlocked", a.isBlocked)
                put("isDistracting", a.isDistracting)
            })
        }
        root.put("blockedApps", appsArr)

        val schedArr = JSONArray()
        scheduleDao.getAllOnce().forEach { sc ->
            schedArr.put(JSONObject().apply {
                put("name", sc.name)
                put("startMinuteOfDay", sc.startMinuteOfDay)
                put("endMinuteOfDay", sc.endMinuteOfDay)
                put("weekdaysMask", sc.weekdaysMask)
                put("isEnabled", sc.isEnabled)
                put("blockApps", sc.blockApps)
                put("blockWebsites", sc.blockWebsites)
            })
        }
        root.put("blockingSchedules", schedArr)

        val webArr = JSONArray()
        websiteDao.getAllOnce().forEach { w ->
            webArr.put(JSONObject().apply {
                put("domain", w.domain)
                put("listName", w.listName)
                put("isEnabled", w.isEnabled)
            })
        }
        root.put("blockedWebsites", webArr)

        val habitsArr = JSONArray()
        habitDao.getAllHabitsOnce().forEach { h ->
            habitsArr.put(JSONObject().apply {
                put("id", h.id)
                put("title", h.title)
                put("description", h.description)
                put("category", h.category)
                put("targetPerWeek", h.targetPerWeek)
            })
        }
        root.put("habits", habitsArr)

        val completionsArr = JSONArray()
        habitDao.getAllCompletionsOnce().forEach { c ->
            completionsArr.put(JSONObject().apply {
                put("habitId", c.habitId)
                put("dateKey", c.dateKey)
                put("completedAtMillis", c.completedAtMillis)
            })
        }
        root.put("habitCompletions", completionsArr)

        val usageArr = JSONArray()
        usageDao.getAllOnce().forEach { u ->
            usageArr.put(JSONObject().apply {
                put("dateKey", u.dateKey)
                put("totalUsageMillis", u.totalUsageMillis)
                put("distractingUsageMillis", u.distractingUsageMillis)
                put("focusDurationSec", u.focusDurationSec)
                put("completedSessions", u.completedSessions)
            })
        }
        root.put("dailyUsageSummaries", usageArr)

        return root.toString(2)
    }

    suspend fun clearAllLocalData() {
        sessionDao.clearAll()
        blockedAppDao.clearAll()
        scheduleDao.clearAll()
        websiteDao.clearAll()
        usageDao.clearAll()
        habitDao.clearAllCompletions()
        habitDao.clearAllHabits()
        achievementDao.resetAllProgress()
        preferencesManager.resetAllPreferencesKeepOnboarding()
        syncUserPreferencesMirror()
    }

    companion object {
        fun computeStreak(sortedDescDateKeys: List<String>, nowMillis: Long = System.currentTimeMillis()): Int {
            if (sortedDescDateKeys.isEmpty()) return 0
            val dateSet = sortedDescDateKeys.toHashSet()
            val today = DateUtils.dateKeyDaysAgo(0, nowMillis)
            val yesterday = DateUtils.dateKeyDaysAgo(1, nowMillis)
            var offset = when {
                dateSet.contains(today) -> 0
                dateSet.contains(yesterday) -> 1
                else -> return 0
            }
            var count = 0
            while (dateSet.contains(DateUtils.dateKeyDaysAgo(offset, nowMillis))) {
                count++
                offset++
            }
            return count
        }

        fun normalizeDomain(raw: String): String? {
            val cleaned = raw.trim().lowercase()
                .removePrefix("https://")
                .removePrefix("http://")
                .removePrefix("www.")
                .substringBefore("/")
                .substringBefore("?")
                .substringBefore("#")
                .substringBefore(":")
                .trim('.')
            if (cleaned.length < 4 || !cleaned.contains('.')) return null
            val validRegex = Regex("^[a-z0-9]([a-z0-9-]{0,61}[a-z0-9])?(\\.[a-z0-9]([a-z0-9-]{0,61}[a-z0-9])?)+$")
            return if (validRegex.matches(cleaned)) cleaned else null
        }
    }
}
