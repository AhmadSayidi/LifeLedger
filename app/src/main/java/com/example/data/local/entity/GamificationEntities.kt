package com.example.data.local.entity

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(tableName = "gamification_profile")
data class GamificationProfileEntity(
    @PrimaryKey val id: Int = 1,
    val totalXp: Long = 0L,
    val coins: Long = 0L,
    val streakFreezes: Int = 0, // max 3
    val freezeChestProgress: Int = 0, // 0..4, at 5 chests -> +1 Streak Freeze (if < 3)
    val currentAppStreak: Int = 0,
    val bestAppStreak: Int = 0,
    val lastActiveDate: String = "", // yyyy-MM-dd
    val bestMonthlyXp: Long = 0L,
    val bestMonthlyKey: String = "", // yyyy-MM
    val unlockedCosmeticsCsv: String = "frame_default",
    val equippedFrame: String = "frame_default",
    val lastChestOpenedDate: String = "", // yyyy-MM-dd
    val lastFreezeUsedDate: String = "", // yyyy-MM-dd
    val lastFreezeBannerDismissedDate: String = "", // yyyy-MM-dd
    val updatedAt: Long = System.currentTimeMillis()
)

@Entity(
    tableName = "gamification_events",
    indices = [
        Index("eventDate"),
        Index("eventType")
    ]
)
data class GamificationEventEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val eventDate: String, // yyyy-MM-dd
    val eventType: String, // TX_CREATE, HABIT_DONE, JOURNAL_MOOD, DEBT_PAID, PULSA_SALE, DAILY_CHEST
    val xpAwarded: Int,
    val coinsAwarded: Int,
    val createdAt: Long = System.currentTimeMillis()
)
