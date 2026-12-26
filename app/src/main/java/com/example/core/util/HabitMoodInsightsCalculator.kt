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
            val hName = habitNameById[hid] ?: "rutinitas"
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

    data class DailyTrendPoint(
        val isoDate: String,
        val shortLabel: String, // e.g., "25" or "25/12"
        val moodLevel: Int?, // 1..5 or null
        val routineAndActivityCount: Int
    )

    fun computeDailyTrendPoints(
        moods: List<MoodLogEntity>,
        habitLogs: List<HabitLogEntity>,
        activeHabitIds: Set<Long>,
        activityDates: List<String>,
        daysCount: Int,
        todayIso: String = todayIsoDate()
    ): List<DailyTrendPoint> {
        val safeDays = daysCount.coerceIn(7, 30)
        val moodByDate = moods.associateBy { it.logDate }
        val habitDoneByDate = habitLogs
            .filter { it.completed && (activeHabitIds.isEmpty() || it.habitId in activeHabitIds) }
            .groupBy { it.logDate }
            .mapValues { (_, list) -> list.map { it.habitId }.toSet().size }
        val actCountByDate = activityDates.groupingBy { it }.eachCount()

        return (safeDays - 1 downTo 0).map { offset ->
            val iso = shiftIsoDate(todayIso, -offset)
            val label = if (safeDays <= 7) {
                iso.takeLast(2).trimStart('0').ifEmpty { iso.takeLast(2) }
            } else {
                "${iso.takeLast(2).trimStart('0')}/${iso.substring(5, 7).trimStart('0')}"
            }
            DailyTrendPoint(
                isoDate = iso,
                shortLabel = label,
                moodLevel = moodByDate[iso]?.moodLevel,
                routineAndActivityCount = (habitDoneByDate[iso] ?: 0) + (actCountByDate[iso] ?: 0)
            )
        }
    }

    fun computeScheduleCorrelationNote(
        moods: List<MoodLogEntity>,
        scheduleDates: List<String>,
        monthPrefix: String
    ): String? {
        val monthMoods = moods.filter { it.logDate.startsWith(monthPrefix) }
        if (monthMoods.isEmpty()) return null
        val busyCounts = scheduleDates.filter { it.startsWith(monthPrefix) }.groupingBy { it }.eachCount()
        val busyMoods = monthMoods.filter { (busyCounts[it.logDate] ?: 0) >= 2 }
        if (busyMoods.size < 2) return null
        val topLvl = busyMoods.groupingBy { it.moodLevel }.eachCount().maxByOrNull { it.value }?.key ?: return null
        val (emoji, label) = moodEmojiAndLabel(topLvl)
        val avgFmt = String.format(Locale.US, "%.1f", busyMoods.map { it.moodLevel }.average())
        return "Saat jadwal padat (≥2 agenda), mood tersering adalah $emoji $label (rata-rata $avgFmt/5 dari ${busyMoods.size} hari)."
    }
}
