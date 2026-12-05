package com.example.database

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

@Dao
interface FocusSessionDao {
    @Query("SELECT * FROM focus_sessions ORDER BY completedAtMillis DESC")
    fun observeAllSessions(): Flow<List<FocusSessionEntity>>

    @Query("SELECT * FROM focus_sessions ORDER BY completedAtMillis DESC LIMIT :limit")
    fun observeRecentSessions(limit: Int = 50): Flow<List<FocusSessionEntity>>

    @Query("SELECT * FROM focus_sessions WHERE dateKey >= :fromDateKey ORDER BY completedAtMillis DESC")
    fun observeSessionsSince(fromDateKey: String): Flow<List<FocusSessionEntity>>

    @Query("SELECT * FROM focus_sessions ORDER BY completedAtMillis DESC")
    suspend fun getAllSessionsOnce(): List<FocusSessionEntity>

    @Query("SELECT COALESCE(SUM(actualDurationSec), 0) FROM focus_sessions WHERE dateKey = :dateKey AND isCompleted = 1 AND mode IN ('POMODORO', 'CUSTOM', 'STOPWATCH')")
    fun observeFocusSecondsForDate(dateKey: String): Flow<Long>

    @Query("SELECT COUNT(*) FROM focus_sessions WHERE dateKey = :dateKey AND isCompleted = 1 AND mode IN ('POMODORO', 'CUSTOM', 'STOPWATCH')")
    fun observeCompletedCountForDate(dateKey: String): Flow<Int>

    @Query("SELECT COALESCE(SUM(actualDurationSec), 0) FROM focus_sessions WHERE isCompleted = 1 AND mode IN ('POMODORO', 'CUSTOM', 'STOPWATCH')")
    fun observeTotalFocusSeconds(): Flow<Long>

    @Query("SELECT COUNT(*) FROM focus_sessions WHERE isCompleted = 1 AND mode IN ('POMODORO', 'CUSTOM', 'STOPWATCH')")
    fun observeTotalCompletedSessions(): Flow<Int>

    @Query("SELECT DISTINCT dateKey FROM focus_sessions WHERE isCompleted = 1 AND actualDurationSec >= 60 AND mode IN ('POMODORO', 'CUSTOM', 'STOPWATCH') ORDER BY dateKey DESC")
    fun observeActiveFocusDates(): Flow<List<String>>

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertSessionIgnoreDuplicate(session: FocusSessionEntity): Long

    @Query("DELETE FROM focus_sessions WHERE id = :id")
    suspend fun deleteSessionById(id: Long)

    @Query("DELETE FROM focus_sessions")
    suspend fun clearAll()
}

@Dao
interface BlockedAppDao {
    @Query("SELECT * FROM blocked_apps ORDER BY appName ASC")
    fun observeAll(): Flow<List<BlockedAppEntity>>

    @Query("SELECT * FROM blocked_apps WHERE isBlocked = 1 ORDER BY appName ASC")
    fun observeBlockedOnly(): Flow<List<BlockedAppEntity>>

    @Query("SELECT * FROM blocked_apps WHERE isBlocked = 1")
    suspend fun getBlockedOnce(): List<BlockedAppEntity>

    @Query("SELECT * FROM blocked_apps")
    suspend fun getAllOnce(): List<BlockedAppEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(app: BlockedAppEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertAll(apps: List<BlockedAppEntity>)

    @Query("DELETE FROM blocked_apps WHERE packageName = :packageName")
    suspend fun deleteByPackage(packageName: String)

    @Query("UPDATE blocked_apps SET isBlocked = 0")
    suspend fun clearAllBlockedFlags()

    @Query("DELETE FROM blocked_apps")
    suspend fun clearAll()
}

@Dao
interface BlockingScheduleDao {
    @Query("SELECT * FROM blocking_schedules ORDER BY startMinuteOfDay ASC")
    fun observeAll(): Flow<List<BlockingScheduleEntity>>

    @Query("SELECT * FROM blocking_schedules WHERE isEnabled = 1")
    suspend fun getEnabledOnce(): List<BlockingScheduleEntity>

    @Query("SELECT * FROM blocking_schedules")
    suspend fun getAllOnce(): List<BlockingScheduleEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(schedule: BlockingScheduleEntity): Long

    @Update
    suspend fun update(schedule: BlockingScheduleEntity)

    @Query("UPDATE blocking_schedules SET isEnabled = :enabled WHERE id = :id")
    suspend fun setEnabled(id: Long, enabled: Boolean)

    @Query("DELETE FROM blocking_schedules WHERE id = :id")
    suspend fun deleteById(id: Long)

    @Query("DELETE FROM blocking_schedules")
    suspend fun clearAll()
}

@Dao
interface BlockedWebsiteDao {
    @Query("SELECT * FROM blocked_websites ORDER BY domain ASC")
    fun observeAll(): Flow<List<BlockedWebsiteEntity>>

    @Query("SELECT * FROM blocked_websites WHERE isEnabled = 1")
    fun observeEnabled(): Flow<List<BlockedWebsiteEntity>>

    @Query("SELECT * FROM blocked_websites WHERE isEnabled = 1")
    suspend fun getEnabledOnce(): List<BlockedWebsiteEntity>

    @Query("SELECT * FROM blocked_websites")
    suspend fun getAllOnce(): List<BlockedWebsiteEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(site: BlockedWebsiteEntity)

    @Query("UPDATE blocked_websites SET isEnabled = :enabled WHERE domain = :domain")
    suspend fun setEnabled(domain: String, enabled: Boolean)

    @Query("DELETE FROM blocked_websites WHERE domain = :domain")
    suspend fun deleteByDomain(domain: String)

    @Query("DELETE FROM blocked_websites")
    suspend fun clearAll()
}

@Dao
interface DailyUsageSummaryDao {
    @Query("SELECT * FROM daily_usage_summaries ORDER BY dateKey DESC LIMIT :limit")
    fun observeRecent(limit: Int = 30): Flow<List<DailyUsageSummaryEntity>>

    @Query("SELECT * FROM daily_usage_summaries ORDER BY dateKey DESC")
    suspend fun getAllOnce(): List<DailyUsageSummaryEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(summary: DailyUsageSummaryEntity)

    @Query("DELETE FROM daily_usage_summaries")
    suspend fun clearAll()
}

@Dao
interface HabitDao {
    @Query("SELECT * FROM habits WHERE isActive = 1 ORDER BY createdAtMillis ASC")
    fun observeActiveHabits(): Flow<List<HabitEntity>>

    @Query("SELECT * FROM habits")
    suspend fun getAllHabitsOnce(): List<HabitEntity>

    @Query("SELECT * FROM habit_completions WHERE dateKey >= :fromDateKey")
    fun observeCompletionsSince(fromDateKey: String): Flow<List<HabitCompletionEntity>>

    @Query("SELECT * FROM habit_completions")
    suspend fun getAllCompletionsOnce(): List<HabitCompletionEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertHabit(habit: HabitEntity): Long

    @Delete
    suspend fun deleteHabit(habit: HabitEntity)

    @Query("DELETE FROM habits WHERE id = :habitId")
    suspend fun deleteHabitById(habitId: Long)

    @Query("SELECT * FROM habit_completions WHERE habitId = :habitId AND dateKey = :dateKey LIMIT 1")
    suspend fun getCompletion(habitId: Long, dateKey: String): HabitCompletionEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertCompletion(completion: HabitCompletionEntity)

    @Query("DELETE FROM habit_completions WHERE habitId = :habitId AND dateKey = :dateKey")
    suspend fun deleteCompletion(habitId: Long, dateKey: String)

    @Query("DELETE FROM habit_completions")
    suspend fun clearAllCompletions()

    @Query("DELETE FROM habits")
    suspend fun clearAllHabits()
}

@Dao
interface AchievementDao {
    @Query("SELECT * FROM achievements ORDER BY isUnlocked DESC, targetValue ASC")
    fun observeAll(): Flow<List<AchievementEntity>>

    @Query("SELECT * FROM achievements")
    suspend fun getAllOnce(): List<AchievementEntity>

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertAllIgnore(achievements: List<AchievementEntity>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertAll(achievements: List<AchievementEntity>)

    @Query("UPDATE achievements SET currentValue = 0, isUnlocked = 0, unlockedAtMillis = NULL")
    suspend fun resetAllProgress()
}

@Dao
interface UserPreferencesDao {
    @Query("SELECT * FROM user_preferences WHERE id = 1")
    fun observe(): Flow<UserPreferencesEntity?>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(prefs: UserPreferencesEntity)

    @Query("DELETE FROM user_preferences")
    suspend fun clearAll()
}
