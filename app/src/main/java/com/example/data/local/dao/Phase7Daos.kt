package com.example.data.local.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import com.example.data.local.entity.NotificationTxDraftEntity
import com.example.data.local.entity.PulsaCostHistoryEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface PulsaCostHistoryDao {
    @Query("SELECT * FROM pulsa_cost_history ORDER BY recordedAt DESC")
    fun observeAll(): Flow<List<PulsaCostHistoryEntity>>

    @Query("SELECT * FROM pulsa_cost_history ORDER BY recordedAt DESC")
    suspend fun getAllOnce(): List<PulsaCostHistoryEntity>

    @Query("SELECT * FROM pulsa_cost_history WHERE productKey = :key ORDER BY recordedAt DESC LIMIT 1")
    suspend fun getLatestForKey(key: String): PulsaCostHistoryEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(entry: PulsaCostHistoryEntity): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAll(entries: List<PulsaCostHistoryEntity>)

    @Query("DELETE FROM pulsa_cost_history")
    suspend fun deleteAll()
}

@Dao
interface NotificationTxDraftDao {
    @Query("SELECT * FROM notification_tx_drafts WHERE status = 'PENDING' ORDER BY detectedAt DESC")
    fun observePending(): Flow<List<NotificationTxDraftEntity>>

    @Query("SELECT * FROM notification_tx_drafts ORDER BY detectedAt DESC LIMIT 50")
    suspend fun getAllOnce(): List<NotificationTxDraftEntity>

    @Query("SELECT COUNT(*) FROM notification_tx_drafts WHERE rawText = :rawText AND amount = :amount AND detectedAt >= :sinceMillis")
    suspend fun countDuplicateRecent(rawText: String, amount: Long, sinceMillis: Long): Int

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(draft: NotificationTxDraftEntity): Long

    @Query("UPDATE notification_tx_drafts SET status = :status WHERE id = :id")
    suspend fun updateStatus(id: Long, status: String)

    @Query("DELETE FROM notification_tx_drafts WHERE id = :id")
    suspend fun deleteById(id: Long)

    @Query("DELETE FROM notification_tx_drafts")
    suspend fun deleteAll()
}
