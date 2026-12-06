package com.chronoflip.app.data

import android.content.Context
import androidx.room.Dao
import androidx.room.Database
import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey
import androidx.room.Query
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.Upsert

@Entity(tableName = "alarms", indices = [Index(value = ["triggerAtEpochMs"])])
data class AlarmEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val label: String,
    val hour: Int,
    val minute: Int,
    val triggerAtEpochMs: Long,
    val repeatDaysMask: Int = 0,
    val scheduledDate: String? = null, // ISO-8601 local date for a one-time date alarm
    val enabled: Boolean = true,
    val presetName: String? = null,
    val skipNext: Boolean = false,
    val crescendoEnabled: Boolean = false,
    val crescendoDurationMs: Long = 60_000L
)

@Entity(tableName = "stopwatch_laps", indices = [Index(value = ["sessionId", "lapIndex"], unique = true)])
data class StopwatchLapEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val sessionId: String,
    val lapIndex: Int,
    val elapsedMs: Long
)


@Entity(tableName = "world_clocks", indices = [Index(value = ["sortOrder"])])
data class WorldClockEntity(
    @PrimaryKey val id: String,
    val cityName: String,
    val zoneId: String,
    val sortOrder: Int = 0
)

@Entity(tableName = "pomodoro_sessions", indices = [Index(value = ["startedAtEpochMs"])])
data class PomodoroSessionEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val phase: String,
    val startedAtEpochMs: Long,
    val endedAtEpochMs: Long,
    val completedFocusCount: Int,
    val completed: Boolean,
    @androidx.room.ColumnInfo(defaultValue = "0") val focusDurationMs: Long = 0L
)

@Entity(tableName = "timer_records")
data class TimerRecordEntity(
    @PrimaryKey val id: Int = 1,
    val label: String = "Timer",
    val durationMs: Long,
    val endAtEpochMs: Long = 0L,
    val pausedRemainingMs: Long = 0L,
    val state: String = "READY",
    val updatedAtEpochMs: Long = System.currentTimeMillis()
)

@Dao
interface ChronoDao {
    @Upsert suspend fun upsertAlarm(alarm: AlarmEntity): Long
    @Query("SELECT * FROM alarms WHERE enabled = 1 ORDER BY triggerAtEpochMs") suspend fun activeAlarms(): List<AlarmEntity>
    @Query("SELECT * FROM alarms ORDER BY triggerAtEpochMs") suspend fun allAlarms(): List<AlarmEntity>
    @Query("UPDATE alarms SET skipNext = 1 WHERE id = :id") suspend fun markSkipNext(id: Long)
    @Query("SELECT * FROM world_clocks ORDER BY sortOrder") suspend fun worldClocks(): List<WorldClockEntity>
    @Query("SELECT COUNT(*) FROM world_clocks") suspend fun worldClockCount(): Int
    @Upsert suspend fun upsertWorldClock(clock: WorldClockEntity)
    @Query("DELETE FROM world_clocks WHERE id = :id") suspend fun deleteWorldClock(id: String)
    @Query("SELECT * FROM pomodoro_sessions ORDER BY startedAtEpochMs DESC LIMIT 30") suspend fun recentPomodoroHistory(): List<PomodoroSessionEntity>
    @Upsert suspend fun upsertPomodoroSession(session: PomodoroSessionEntity)
    @Query("SELECT * FROM pomodoro_sessions ORDER BY startedAtEpochMs DESC") suspend fun pomodoroHistory(): List<PomodoroSessionEntity>
    @Query("SELECT * FROM stopwatch_laps ORDER BY sessionId, lapIndex") suspend fun allLaps(): List<StopwatchLapEntity>
    @Query("SELECT * FROM alarms WHERE id = :id LIMIT 1") suspend fun alarm(id: Long): AlarmEntity?
    @Query("UPDATE alarms SET enabled = 0 WHERE id = :id") suspend fun disableAlarm(id: Long)
    @Query("DELETE FROM alarms WHERE id = :id") suspend fun deleteAlarm(id: Long)
    @Upsert suspend fun upsertTimer(timer: TimerRecordEntity)
    @Query("SELECT * FROM timer_records WHERE id = 1 LIMIT 1") suspend fun timer(): TimerRecordEntity?
    @Query("DELETE FROM timer_records WHERE id = 1") suspend fun clearTimer()
    @Upsert suspend fun upsertLap(lap: StopwatchLapEntity)
    @Query("SELECT * FROM stopwatch_laps WHERE sessionId = :sessionId ORDER BY lapIndex") suspend fun laps(sessionId: String): List<StopwatchLapEntity>
    @Query("DELETE FROM stopwatch_laps WHERE sessionId = :sessionId") suspend fun clearLaps(sessionId: String)
    @Query("DELETE FROM alarms") suspend fun clearAlarms()
    @Query("DELETE FROM world_clocks") suspend fun clearWorldClocks()
    @Query("DELETE FROM pomodoro_sessions") suspend fun clearPomodoroHistory()
    @Query("DELETE FROM stopwatch_laps") suspend fun clearAllLaps()
}

@Database(entities = [AlarmEntity::class, StopwatchLapEntity::class, TimerRecordEntity::class, WorldClockEntity::class, PomodoroSessionEntity::class], version = 6, exportSchema = false)
abstract class ChronoDatabase : RoomDatabase() {
    abstract fun chronoDao(): ChronoDao
    companion object {
        @Volatile private var INSTANCE: ChronoDatabase? = null
        fun get(context: Context): ChronoDatabase = INSTANCE ?: synchronized(this) {
            INSTANCE ?: Room.databaseBuilder(context.applicationContext, ChronoDatabase::class.java, "chronoflip.db")
                .addMigrations(object : androidx.room.migration.Migration(1, 2) {
                    override fun migrate(db: androidx.sqlite.db.SupportSQLiteDatabase) {
                        db.execSQL("CREATE TABLE IF NOT EXISTS timer_records (id INTEGER NOT NULL, label TEXT NOT NULL, durationMs INTEGER NOT NULL, endAtEpochMs INTEGER NOT NULL, pausedRemainingMs INTEGER NOT NULL, state TEXT NOT NULL, updatedAtEpochMs INTEGER NOT NULL, PRIMARY KEY(id))")
                    }
                }, object : androidx.room.migration.Migration(2, 3) {
                    override fun migrate(db: androidx.sqlite.db.SupportSQLiteDatabase) {
                        db.execSQL("ALTER TABLE alarms ADD COLUMN repeatDaysMask INTEGER NOT NULL DEFAULT 0")
                    }
                }, object : androidx.room.migration.Migration(3, 4) {
                    override fun migrate(db: androidx.sqlite.db.SupportSQLiteDatabase) {
                        db.execSQL("ALTER TABLE alarms ADD COLUMN scheduledDate TEXT")
                    }
                }, object : androidx.room.migration.Migration(4, 5) {
                    override fun migrate(db: androidx.sqlite.db.SupportSQLiteDatabase) {
                        db.execSQL("ALTER TABLE alarms ADD COLUMN presetName TEXT")
                        db.execSQL("ALTER TABLE alarms ADD COLUMN skipNext INTEGER NOT NULL DEFAULT 0")
                        db.execSQL("ALTER TABLE alarms ADD COLUMN crescendoEnabled INTEGER NOT NULL DEFAULT 0")
                        db.execSQL("ALTER TABLE alarms ADD COLUMN crescendoDurationMs INTEGER NOT NULL DEFAULT 60000")
                        db.execSQL("CREATE TABLE IF NOT EXISTS world_clocks (id TEXT NOT NULL, cityName TEXT NOT NULL, zoneId TEXT NOT NULL, sortOrder INTEGER NOT NULL, PRIMARY KEY(id))")
                        db.execSQL("CREATE INDEX IF NOT EXISTS index_world_clocks_sortOrder ON world_clocks(sortOrder)")
                        db.execSQL("CREATE TABLE IF NOT EXISTS pomodoro_sessions (id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, phase TEXT NOT NULL, startedAtEpochMs INTEGER NOT NULL, endedAtEpochMs INTEGER NOT NULL, completedFocusCount INTEGER NOT NULL, completed INTEGER NOT NULL)")
                        db.execSQL("CREATE INDEX IF NOT EXISTS index_pomodoro_sessions_startedAtEpochMs ON pomodoro_sessions(startedAtEpochMs)")
                    }
                }, object : androidx.room.migration.Migration(5, 6) {
                    override fun migrate(db: androidx.sqlite.db.SupportSQLiteDatabase) {
                        db.execSQL("ALTER TABLE pomodoro_sessions ADD COLUMN focusDurationMs INTEGER NOT NULL DEFAULT 0")
                        db.execSQL("UPDATE pomodoro_sessions SET focusDurationMs = MAX(0, endedAtEpochMs - startedAtEpochMs) WHERE completed = 1")
                    }
                }).build().also { INSTANCE = it }
        }
    }
}
