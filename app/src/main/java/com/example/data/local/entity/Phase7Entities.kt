package com.example.data.local.entity

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(
    tableName = "pulsa_cost_history",
    indices = [Index("productKey"), Index("recordedAt")]
)
data class PulsaCostHistoryEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val productKey: String,
    val product: String,
    val provider: String,
    val nominal: String,
    val oldCost: Long,
    val newCost: Long,
    val diffAmount: Long, // newCost - oldCost
    val source: String = "MANUAL", // EXCEL or MANUAL
    val recordedAt: Long = System.currentTimeMillis()
)

@Entity(
    tableName = "notification_tx_drafts",
    indices = [Index("status"), Index("detectedAt")]
)
data class NotificationTxDraftEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val sourcePackage: String,
    val sourceAppName: String,
    val rawTitle: String,
    val rawText: String,
    val suggestedType: String, // PEMASUKAN or PENGELUARAN
    val amount: Long,
    val suggestedTitle: String,
    val status: String = "PENDING", // PENDING, SAVED, DISMISSED
    val detectedAt: Long = System.currentTimeMillis()
)

fun buildPulsaProductKey(provider: String, product: String, nominal: String): String {
    return listOf(
        provider.trim().lowercase(),
        product.trim().lowercase(),
        nominal.trim().lowercase()
    ).joinToString("|")
}
