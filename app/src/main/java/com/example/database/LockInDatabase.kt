package com.example.database

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.sqlite.db.SupportSQLiteDatabase
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

@Database(
    entities = [
        FocusSessionEntity::class,
        BlockedAppEntity::class,
        BlockingScheduleEntity::class,
        BlockedWebsiteEntity::class,
        DailyUsageSummaryEntity::class,
        HabitEntity::class,
        HabitCompletionEntity::class,
        AchievementEntity::class,
        UserPreferencesEntity::class
    ],
    version = 1,
    exportSchema = false
)
abstract class LockInDatabase : RoomDatabase() {
    abstract fun focusSessionDao(): FocusSessionDao
    abstract fun blockedAppDao(): BlockedAppDao
    abstract fun blockingScheduleDao(): BlockingScheduleDao
    abstract fun blockedWebsiteDao(): BlockedWebsiteDao
    abstract fun dailyUsageSummaryDao(): DailyUsageSummaryDao
    abstract fun habitDao(): HabitDao
    abstract fun achievementDao(): AchievementDao
    abstract fun userPreferencesDao(): UserPreferencesDao

    companion object {
        private const val DB_NAME = "lockin_local.db"

        @Volatile
        private var INSTANCE: LockInDatabase? = null

        fun getInstance(context: Context): LockInDatabase {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: buildDatabase(context.applicationContext).also { INSTANCE = it }
            }
        }

        private fun buildDatabase(appContext: Context): LockInDatabase {
            return Room.databaseBuilder(appContext, LockInDatabase::class.java, DB_NAME)
                .addCallback(object : Callback() {
                    override fun onCreate(db: SupportSQLiteDatabase) {
                        super.onCreate(db)
                        CoroutineScope(SupervisorJob() + Dispatchers.IO).launch {
                            INSTANCE?.achievementDao()?.insertAllIgnore(defaultAchievements())
                            INSTANCE?.userPreferencesDao()?.upsert(UserPreferencesEntity())
                        }
                    }
                })
                .build()
        }

        fun defaultAchievements(): List<AchievementEntity> = listOf(
            AchievementEntity(
                code = "first_session",
                title = "First Lock-In",
                description = "Complete your first focus session.",
                iconKey = "bolt",
                targetValue = 1
            ),
            AchievementEntity(
                code = "sessions_4",
                title = "Full Pomodoro Cycle",
                description = "Complete 4 focus sessions in total.",
                iconKey = "timer",
                targetValue = 4
            ),
            AchievementEntity(
                code = "sessions_20",
                title = "Steady Builder",
                description = "Complete 20 focus sessions.",
                iconKey = "layers",
                targetValue = 20
            ),
            AchievementEntity(
                code = "hours_1",
                title = "Deep Hour",
                description = "Accumulate 60 minutes of real completed focus time.",
                iconKey = "schedule",
                targetValue = 60
            ),
            AchievementEntity(
                code = "hours_10",
                title = "Ten-Hour Club",
                description = "Accumulate 10 hours of real completed focus time.",
                iconKey = "workspace_premium",
                targetValue = 600
            ),
            AchievementEntity(
                code = "streak_3",
                title = "Three-Day Momentum",
                description = "Maintain a 3-day focus streak.",
                iconKey = "local_fire_department",
                targetValue = 3
            ),
            AchievementEntity(
                code = "streak_7",
                title = "Unbroken Week",
                description = "Maintain a 7-day focus streak.",
                iconKey = "verified",
                targetValue = 7
            ),
            AchievementEntity(
                code = "shield_setup",
                title = "Boundary Setter",
                description = "Select at least 1 distracting app to block.",
                iconKey = "shield",
                targetValue = 1
            ),
            AchievementEntity(
                code = "habit_7",
                title = "Habit Craft",
                description = "Log 7 habit completions.",
                iconKey = "check_circle",
                targetValue = 7
            )
        )
    }
}
