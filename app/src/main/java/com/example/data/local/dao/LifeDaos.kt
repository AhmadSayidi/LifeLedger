package com.example.data.local.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import com.example.data.local.entity.ActivityLogEntity
import com.example.data.local.entity.HabitEntity
import com.example.data.local.entity.HabitLogEntity
import com.example.data.local.entity.JournalEntryEntity
import com.example.data.local.entity.MoodLogEntity
import com.example.data.local.entity.ScheduleEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface MoodLogDao {
    @Query("SELECT * FROM mood_logs ORDER BY recordedAt DESC, id DESC")
    fun observeAll(): Flow<List<MoodLogEntity>>

    @Query("SELECT * FROM mood_logs WHERE logDate = :logDate ORDER BY recordedAt DESC LIMIT 1")
    fun observeLatestForDate(logDate: String): Flow<MoodLogEntity?>

    @Query("SELECT * FROM mood_logs ORDER BY recordedAt DESC")
    suspend fun getAllOnce(): List<MoodLogEntity>

    @Query("SELECT * FROM mood_logs WHERE logDate = :logDate LIMIT 1")
    suspend fun getForDate(logDate: String): MoodLogEntity?

    @Query("SELECT * FROM mood_logs WHERE logDate = :logDate ORDER BY recordedAt ASC")
    suspend fun getAllForDate(logDate: String): List<MoodLogEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(mood: MoodLogEntity): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAll(moods: List<MoodLogEntity>)

    @Update
    suspend fun update(mood: MoodLogEntity)

    @Query("DELETE FROM mood_logs WHERE id = :id")
    suspend fun deleteById(id: Long)

    @Query("DELETE FROM mood_logs")
    suspend fun deleteAll()
}

@Dao
interface ActivityLogDao {
    @Query("SELECT * FROM activity_logs ORDER BY startedAt DESC, id DESC")
    fun observeAll(): Flow<List<ActivityLogEntity>>

    @Query("SELECT * FROM activity_logs ORDER BY startedAt DESC")
    suspend fun getAllOnce(): List<ActivityLogEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(activity: ActivityLogEntity): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAll(activities: List<ActivityLogEntity>)

    @Query("DELETE FROM activity_logs WHERE id = :id")
    suspend fun deleteById(id: Long)

    @Query("DELETE FROM activity_logs")
    suspend fun deleteAll()
}

@Dao
interface ScheduleDao {
    @Query("SELECT * FROM schedules ORDER BY isCompleted ASC, startTime ASC")
    fun observeAll(): Flow<List<ScheduleEntity>>

    @Query("SELECT * FROM schedules WHERE isCompleted = 0 ORDER BY startTime ASC LIMIT :limit")
    fun observeUpcoming(limit: Int): Flow<List<ScheduleEntity>>

    @Query("SELECT * FROM schedules ORDER BY startTime ASC")
    suspend fun getAllOnce(): List<ScheduleEntity>

    @Query("SELECT * FROM schedules WHERE id = :id LIMIT 1")
    suspend fun getById(id: Long): ScheduleEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(schedule: ScheduleEntity): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAll(schedules: List<ScheduleEntity>)

    @Update
    suspend fun update(schedule: ScheduleEntity)

    @Query("UPDATE schedules SET isCompleted = :completed WHERE id = :id")
    suspend fun setCompleted(id: Long, completed: Boolean)

    @Query("DELETE FROM schedules WHERE id = :id")
    suspend fun deleteById(id: Long)

    @Query("DELETE FROM schedules")
    suspend fun deleteAll()
}

@Dao
interface HabitDao {
    @Query("SELECT * FROM habits WHERE isArchived = 0 ORDER BY id ASC")
    fun observeActiveHabits(): Flow<List<HabitEntity>>

    @Query("SELECT * FROM habits ORDER BY id ASC")
    suspend fun getAllHabitsOnce(): List<HabitEntity>

    @Query("SELECT * FROM habit_logs ORDER BY logDate DESC")
    fun observeAllLogs(): Flow<List<HabitLogEntity>>

    @Query("SELECT * FROM habit_logs ORDER BY logDate DESC")
    suspend fun getAllLogsOnce(): List<HabitLogEntity>

    @Query("SELECT * FROM habit_logs WHERE habitId = :habitId AND (completed = 1 OR isFrozen = 1) ORDER BY logDate DESC")
    suspend fun getProtectedLogsForHabit(habitId: Long): List<HabitLogEntity>

    @Query("SELECT * FROM habit_logs WHERE habitId = :habitId AND logDate = :logDate LIMIT 1")
    suspend fun getLogForDate(habitId: Long, logDate: String): HabitLogEntity?

    @Query("SELECT * FROM habits WHERE id = :habitId LIMIT 1")
    suspend fun getHabitById(habitId: Long): HabitEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertHabit(habit: HabitEntity): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertHabits(habits: List<HabitEntity>): List<Long>

    @Update
    suspend fun updateHabit(habit: HabitEntity)

    @Query("UPDATE habits SET currentStreak = :currentStreak, bestStreak = :bestStreak WHERE id = :habitId")
    suspend fun updateStreaks(habitId: Long, currentStreak: Int, bestStreak: Int)

    @Query("UPDATE habits SET freezeCount = :freezeCount, freezeUsedCount = :freezeUsedCount WHERE id = :habitId")
    suspend fun updateFreezeTokens(habitId: Long, freezeCount: Int, freezeUsedCount: Int)

    @Query(
        """
        UPDATE habits
        SET reminderTime = :reminderTime,
            alarmEnabled = :alarmEnabled,
            alarmRepeatDays = :alarmRepeatDays,
            alarmSoundEnabled = :alarmSoundEnabled,
            alarmVibrateEnabled = :alarmVibrateEnabled
        WHERE id = :habitId
        """
    )
    suspend fun updateAlarmSettings(
        habitId: Long,
        reminderTime: String?,
        alarmEnabled: Boolean,
        alarmRepeatDays: String,
        alarmSoundEnabled: Boolean,
        alarmVibrateEnabled: Boolean
    )

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertLog(log: HabitLogEntity): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertLogs(logs: List<HabitLogEntity>)

    @Query("DELETE FROM habit_logs WHERE habitId = :habitId AND logDate = :logDate")
    suspend fun deleteLog(habitId: Long, logDate: String)

    @Query("DELETE FROM habits WHERE id = :id")
    suspend fun deleteHabitById(id: Long)

    @Query("DELETE FROM habit_logs")
    suspend fun deleteAllLogs()

    @Query("DELETE FROM habits")
    suspend fun deleteAllHabits()
}

@Dao
interface JournalDao {
    @Query("SELECT * FROM journal_entries ORDER BY entryDate DESC")
    fun observeAll(): Flow<List<JournalEntryEntity>>

    @Query("SELECT * FROM journal_entries WHERE entryDate = :date LIMIT 1")
    fun observeByDate(date: String): Flow<JournalEntryEntity?>

    @Query("SELECT * FROM journal_entries ORDER BY entryDate DESC")
    suspend fun getAllOnce(): List<JournalEntryEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(entry: JournalEntryEntity): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAll(entries: List<JournalEntryEntity>)

    @Query("DELETE FROM journal_entries WHERE id = :id")
    suspend fun deleteById(id: Long)

    @Query("DELETE FROM journal_entries")
    suspend fun deleteAll()
}
