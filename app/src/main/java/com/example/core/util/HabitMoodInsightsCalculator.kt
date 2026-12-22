package com.example.core.util

import com.example.data.local.entity.HabitEntity
import com.example.data.local.entity.HabitLogEntity
import com.example.data.local.entity.MoodLogEntity
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Locale
import kotlin.math.roundToInt

data class HabitMoodInsight(
    val monthLabel: String,
    val consistencyPercent: Int,
    val completedDaysCount: Int,
    val expectedSlotsCount: Int,
    val totalCompletions: Int,
    val mostProductiveDay: String?,
    val mostProductiveCount: Int,
    val moodCount: Int,
    val avgMoodScore: Double?,
    val topHabitMoodCorrelation: String?
)

object HabitMoodInsightsCalculator {
    private val localeId = Locale("in", "ID")
    private val weekdayNames = mapOf(
        Calendar.MONDAY to "Senin",
        Calendar.TUESDAY to "Selasa",
        Calendar.WEDNESDAY to "Rabu",
        Calendar.THURSDAY to "Kamis",
        Calendar.FRIDAY to "Jumat",
        Calendar.SATURDAY to "Sabtu",
        Calendar.SUNDAY to "Minggu"
    )

    fun calculateForCurrentMonth(
        habits: List<HabitEntity>,
        habitLogs: List<HabitLogEntity>,
        moods: List<MoodLogEntity>,
        todayIso: String = todayIsoDate()
    ): HabitMoodInsight {
        val monthPrefix = todayIso.take(7)
        val sdf = SimpleDateFormat("yyyy-MM-dd", Locale.US)
        val todayDate = runCatching { sdf.parse(todayIso) }.getOrNull()
        val cal = Calendar.getInstance().apply {
            if (todayDate != null) time = todayDate
        }
        val monthLabel = SimpleDateFormat("MMMM yyyy", localeId).format(cal.time)
        val elapsedDays = cal.get(Calendar.DAY_OF_MONTH).coerceAtLeast(1)

        val activeHabitIds = habits.map { it.id }.toSet()
        val habitNameById = habits.associate { it.id to it.name }

        val monthHabitLogs = habitLogs.filter {
            it.logDate.startsWith(monthPrefix) &&
                it.completed &&
                (activeHabitIds.isEmpty() || it.habitId in activeHabitIds)
        }
        val monthMoods = moods.filter { it.logDate.startsWith(monthPrefix) }
        val moodByDate = monthMoods.associateBy { it.logDate }

        val expectedSlots = (habits.size * elapsedDays).coerceAtLeast(0)
        val uniqueCompletedSlots = monthHabitLogs.map { it.habitId to it.logDate }.toSet().size
        val consistencyPct = if (expectedSlots > 0) {
            ((uniqueCompletedSlots.toDouble() / expectedSlots.toDouble()) * 100.0)
                .roundToInt()
                .coerceIn(0, 100)
        } else {
            0
        }

        // Most productive weekday based on completed habit logs
        val countsByWeekday = mutableMapOf<Int, Int>()
        monthHabitLogs.forEach { log ->
            val d = runCatching { sdf.parse(log.logDate) }.getOrNull() ?: return@forEach
            val c = Calendar.getInstance().apply { time = d }
            val dow = c.get(Calendar.DAY_OF_WEEK)
            countsByWeekday[dow] = (countsByWeekday[dow] ?: 0) + 1
        }
        val bestDayEntry = countsByWeekday.maxByOrNull { it.value }
        val bestDayName = bestDayEntry?.let { weekdayNames[it.key] }
        val bestDayCount = bestDayEntry?.value ?: 0

        // Average mood score
        val avgMood = if (monthMoods.isNotEmpty()) {
            monthMoods.map { it.moodLevel }.average()
        } else null

        // Correlate habits with mood level on the same day
        var bestHabitId: Long? = null
        var bestHabitAvgMood = -1.0
        var bestHabitSample = 0
        var bestHabitTopMoodLabel = "Senang"

        val logsByHabit = monthHabitLogs.groupBy { it.habitId }
        logsByHabit.forEach { (habitId, logs) ->
            val pairedLevels = logs.map { it.logDate }.distinct().mapNotNull { moodByDate[it]?.moodLevel }
            if (pairedLevels.isNotEmpty()) {
                val avg = pairedLevels.average()
                val topLevel = pairedLevels.groupingBy { it }.eachCount().maxByOrNull { it.value }?.key ?: 4
                if (avg > bestHabitAvgMood || (avg == bestHabitAvgMood && pairedLevels.size > bestHabitSample)) {
                    bestHabitAvgMood = avg
                    bestHabitSample = pairedLevels.size
                    bestHabitId = habitId
                    bestHabitTopMoodLabel = moodEmojiAndLabel(topLevel).second
                }
            }
        }

        val correlationText = bestHabitId?.let { hid ->
            val hName = habitNameById[hid] ?: "kebiasaan"
            val scoreFmt = String.format(Locale.US, "%.1f", bestHabitAvgMood)
            "Paling sering merasa $bestHabitTopMoodLabel di hari kamu menyelesaikan \"$hName\" (rata-rata mood $scoreFmt/5 dari $bestHabitSample hari)."
        }

        return HabitMoodInsight(
            monthLabel = monthLabel,
            consistencyPercent = consistencyPct,
            completedDaysCount = monthHabitLogs.map { it.logDate }.toSet().size,
            expectedSlotsCount = expectedSlots,
            totalCompletions = uniqueCompletedSlots,
            mostProductiveDay = bestDayName,
            mostProductiveCount = bestDayCount,
            moodCount = monthMoods.size,
            avgMoodScore = avgMood,
            topHabitMoodCorrelation = correlationText
        )
    }
}
