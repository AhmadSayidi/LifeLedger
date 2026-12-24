package com.example.data.local.entity

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey
import com.example.core.model.RepeatRule
import com.example.core.model.SchedulePriority

@Entity(
    tableName = "mood_logs",
    indices = [Index(value = ["logDate"], unique = true), Index("recordedAt")]
)
data class MoodLogEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val moodLevel: Int, // 1..5
    val moodLabel: String,
    val tags: String = "",
    val note: String = "",
    val logDate: String, // YYYY-MM-DD
    val recordedAt: Long = System.currentTimeMillis()
)

@Entity(
    tableName = "activity_logs",
    indices = [Index("logDate"), Index("startedAt")]
)
data class ActivityLogEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val title: String,
    val category: String,
    val durationMinutes: Int,
    val energyLevel: Int? = null,
    val note: String = "",
    val logDate: String, // YYYY-MM-DD
    val startedAt: Long = System.currentTimeMillis()
)

@Entity(
    tableName = "schedules",
    indices = [Index("startTime"), Index("isCompleted")]
)
data class ScheduleEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val title: String,
    val description: String = "",
    val startTime: Long,
    val endTime: Long? = null,
    val reminderMinutesBefore: Int? = 30,
    val priority: SchedulePriority = SchedulePriority.SEDANG,
    val isCompleted: Boolean = false,
    val repeatRule: RepeatRule = RepeatRule.NONE
)

@Entity(tableName = "habits")
data class HabitEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    val description: String = "",
    val iconName: String = "calm",
    val colorHex: String = "#6E56CF",
    val targetPerWeek: Int = 7,
    val targetPeriod: String = "DAILY", // DAILY, WEEKLY, MONTHLY
    val targetCount: Int = 1,
    val reminderTime: String? = null, // HH:mm
    val alarmEnabled: Boolean = false,
    val alarmRepeatDays: String = "1,2,3,4,5,6,7", // 1=Sen .. 7=Min
    val alarmSoundEnabled: Boolean = true,
    val alarmVibrateEnabled: Boolean = true,
    val currentStreak: Int = 0,
    val bestStreak: Int = 0,
    val freezeCount: Int = 2,
    val freezeUsedCount: Int = 0,
    val isArchived: Boolean = false,
    val createdAt: Long = System.currentTimeMillis()
)

@Entity(
    tableName = "habit_logs",
    foreignKeys = [
        ForeignKey(
            entity = HabitEntity::class,
            parentColumns = ["id"],
            childColumns = ["habitId"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [
        Index(value = ["habitId", "logDate"], unique = true),
        Index("logDate")
    ]
)
data class HabitLogEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val habitId: Long,
    val logDate: String, // YYYY-MM-DD
    val completed: Boolean = true,
    val isFrozen: Boolean = false,
    val freezeReason: String = "", // "", "LIBUR", "SAKIT", "CUTI"
    val progressCount: Int = 0,
    val completedAt: Long = System.currentTimeMillis()
)

@Entity(
    tableName = "journal_entries",
    indices = [Index(value = ["entryDate"], unique = true)]
)
data class JournalEntryEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val entryDate: String, // YYYY-MM-DD
    val title: String,
    val content: String,
    val gratitudeNote: String = "",
    val moodLevel: Int? = null,
    val tags: String = "",
    val updatedAt: Long = System.currentTimeMillis()
)
