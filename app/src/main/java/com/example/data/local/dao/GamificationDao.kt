package com.example.data.local.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import com.example.data.local.entity.GamificationEventEntity
import com.example.data.local.entity.GamificationProfileEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface GamificationDao {
    @Query("SELECT * FROM gamification_profile WHERE id = 1 LIMIT 1")
    fun observeProfile(): Flow<GamificationProfileEntity?>

    @Query("SELECT * FROM gamification_profile WHERE id = 1 LIMIT 1")
    suspend fun getProfileOnce(): GamificationProfileEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertProfile(profile: GamificationProfileEntity)

    @Query("SELECT * FROM gamification_events ORDER BY createdAt DESC, id DESC")
    fun observeAllEvents(): Flow<List<GamificationEventEntity>>

    @Query("SELECT * FROM gamification_events ORDER BY createdAt DESC, id DESC")
    suspend fun getAllEventsOnce(): List<GamificationEventEntity>

    @Query("SELECT COUNT(*) FROM gamification_events WHERE eventDate = :date AND eventType = :type")
    suspend fun countEventsForDateAndType(date: String, type: String): Int

    @Query("SELECT COALESCE(SUM(xpAwarded), 0) FROM gamification_events WHERE eventDate = :date")
    suspend fun sumXpForDate(date: String): Int

    @Query("SELECT COALESCE(SUM(xpAwarded), 0) FROM gamification_events WHERE eventDate LIKE :monthPrefix")
    suspend fun sumXpForMonth(monthPrefix: String): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertEvent(event: GamificationEventEntity): Long

    @Query("DELETE FROM gamification_events WHERE eventDate = :date")
    suspend fun deleteEventsForDate(date: String)

    @Query("DELETE FROM gamification_events")
    suspend fun deleteAllEvents()

    @Query("DELETE FROM gamification_profile")
    suspend fun deleteProfile()
}
