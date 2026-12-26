package com.example.ui.social

import com.example.core.util.HabitMoodInsightsCalculator
import com.example.core.util.moodEmojiAndLabel
import com.example.core.util.todayIsoDate
import com.example.data.local.entity.HabitEntity
import com.example.data.local.entity.HabitLogEntity
import com.example.data.local.entity.MoodLogEntity
import com.example.data.local.entity.ScheduleEntity
import com.example.data.social.ShareableAppCard
import com.example.data.social.SocialConstants
import com.example.ui.activity.MoodVisualPalette
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Locale
import kotlin.math.roundToInt
import org.json.JSONArray
import org.json.JSONObject

object InsightsShareCardBuilder {
    private val idLocale = Locale.forLanguageTag("id-ID")

    fun buildMoodBubbleCard(
        moods: List<MoodLogEntity>,
        allTime: Boolean = false
    ): ShareableAppCard {
        val monthPrefix = todayIsoDate().take(7)
        val filtered = if (allTime) moods else moods.filter { it.logDate.startsWith(monthPrefix) }
        val total = filtered.size
        val counts = (1..5).associateWith { lvl -> filtered.count { it.moodLevel == lvl } }
        val pcts = (1..5).associateWith { lvl ->
            if (total == 0) 0 else ((counts[lvl] ?: 0) * 100.0 / total).roundToInt()
        }
        val dominant = if (total == 0) null
        else counts.entries.maxWithOrNull(compareBy({ it.value }, { it.key }))?.key

        val payloadJson = JSONObject().apply {
            put("scope", if (allTime) "Semua" else "Bulan Ini")
            put("total", total)
            val pctArr = JSONArray()
            (1..5).forEach { lvl -> pctArr.put(pcts[lvl] ?: 0) }
            put("pcts", pctArr)
            val countArr = JSONArray()
            (1..5).forEach { lvl -> countArr.put(counts[lvl] ?: 0) }
            put("counts", countArr)
        }.toString()

        val scopeLabel = if (allTime) "Semua Waktu" else SimpleDateFormat("MMMM yyyy", idLocale)
            .format(Calendar.getInstance().time)
            .replaceFirstChar { it.uppercase() }

        val metric = if (dominant != null) {
            val (emoji, lbl) = moodEmojiAndLabel(dominant)
            "$emoji $lbl (${pcts[dominant] ?: 0}%)"
        } else {
            "Belum ada mood"
        }

        val summaryLine = if (total == 0) {
            "Catat mood harian untuk melihat komposisi warna emosimu."
        } else {
            (5 downTo 1).mapNotNull { lvl ->
                val p = pcts[lvl] ?: 0
                if (p > 0) "${moodEmojiAndLabel(lvl).first} $p%" else null
            }.joinToString(" • ")
        }

        val uniqueDays = filtered.map { it.logDate }.toSet().size
        return ShareableAppCard(
            category = SocialConstants.APP_CARD_MOOD_BUBBLE,
            title = "Mood Bubble • $scopeLabel",
            subtitle = "$total entri ($uniqueDays hari) • $summaryLine",
            metricText = metric,
            payload = payloadJson
        )
    }

    fun buildInsightsSummaryCard(
        habits: List<HabitEntity>,
        habitLogs: List<HabitLogEntity>,
        moods: List<MoodLogEntity>,
        schedules: List<ScheduleEntity> = emptyList(),
        todayIso: String = todayIsoDate()
    ): ShareableAppCard {
        val monthPrefix = todayIso.take(7)
        val insight = HabitMoodInsightsCalculator.calculateForCurrentMonth(habits, habitLogs, moods, todayIso)
        val scheduleNote = HabitMoodInsightsCalculator.computeScheduleCorrelationNote(
            moods = moods,
            scheduleDates = schedules.map { MoodVisualPalette.epochMillisToIsoDate(it.startTime) },
            monthPrefix = monthPrefix
        )
        val avgMoodLabel = insight.avgMoodScore?.let { avg ->
            val (emoji, _) = moodEmojiAndLabel(avg.roundToInt().coerceIn(1, 5))
            "$emoji ${String.format(Locale.US, "%.1f", avg)}/5"
        } ?: "-"

        val correlation = buildString {
            if (!insight.topHabitMoodCorrelation.isNullOrBlank()) {
                append(insight.topHabitMoodCorrelation)
            }
            if (!scheduleNote.isNullOrBlank()) {
                if (isNotEmpty()) append(" ")
                append(scheduleNote)
            }
            if (isEmpty()) {
                append("Terus jaga konsistensi rutinitas & catat mood harian.")
            }
        }

        val payloadJson = JSONObject().apply {
            put("monthLabel", insight.monthLabel)
            put("consistency", insight.consistencyPercent)
            put("productiveDay", insight.mostProductiveDay ?: "-")
            put("avgMood", avgMoodLabel)
            put("completedDays", insight.completedDaysCount)
            put("note", correlation)
        }.toString()

        return ShareableAppCard(
            category = SocialConstants.APP_CARD_INSIGHTS,
            title = "Insights ${insight.monthLabel}",
            subtitle = "Hari produktif: ${insight.mostProductiveDay ?: "-"} • Mood: $avgMoodLabel\n$correlation",
            metricText = "${insight.consistencyPercent}% Konsistensi Rutinitas",
            payload = payloadJson
        )
    }

    fun buildMoodCalendarCard(
        moods: List<MoodLogEntity>,
        isYearView: Boolean = false,
        monthOffset: Int = 0,
        yearOffset: Int = 0
    ): ShareableAppCard {
        val moodByDate = MoodVisualPalette.aggregateMoodsByDate(moods).mapValues { it.value.dominantLevel }
        return if (!isYearView) {
            val cal = Calendar.getInstance().apply {
                set(Calendar.DAY_OF_MONTH, 1)
                add(Calendar.MONTH, monthOffset)
            }
            val year = cal.get(Calendar.YEAR)
            val monthZero = cal.get(Calendar.MONTH)
            val daysInMonth = cal.getActualMaximum(Calendar.DAY_OF_MONTH)
            val leadingBlanks = (cal.get(Calendar.DAY_OF_WEEK) + 5) % 7
            val monthTitle = SimpleDateFormat("MMMM yyyy", idLocale).format(cal.time)
                .replaceFirstChar { it.uppercase() }
            val daysArr = JSONArray()
            var filledCount = 0
            for (d in 1..daysInMonth) {
                val iso = String.format(Locale.US, "%04d-%02d-%02d", year, monthZero + 1, d)
                val lvl = moodByDate[iso] ?: 0
                if (lvl > 0) filledCount++
                daysArr.put(lvl)
            }
            val payloadJson = JSONObject().apply {
                put("mode", "MONTH")
                put("label", monthTitle)
                put("leading", leadingBlanks)
                put("days", daysArr)
            }.toString()
            ShareableAppCard(
                category = SocialConstants.APP_CARD_MOOD_CALENDAR,
                title = "Kalender Warna • $monthTitle",
                subtitle = "$filledCount dari $daysInMonth hari sudah dicatat mood-nya.",
                metricText = "$filledCount/$daysInMonth Hari",
                payload = payloadJson
            )
        } else {
            val year = Calendar.getInstance().get(Calendar.YEAR) + yearOffset
            val monthsArr = JSONArray()
            var filledCount = 0
            val countsByLvl = IntArray(6)
            for (m in 0..11) {
                val cal = Calendar.getInstance().apply {
                    set(Calendar.YEAR, year)
                    set(Calendar.MONTH, m)
                    set(Calendar.DAY_OF_MONTH, 1)
                }
                val daysInMonth = cal.getActualMaximum(Calendar.DAY_OF_MONTH)
                val sb = StringBuilder(daysInMonth)
                for (d in 1..daysInMonth) {
                    val iso = String.format(Locale.US, "%04d-%02d-%02d", year, m + 1, d)
                    val lvl = moodByDate[iso] ?: 0
                    if (lvl in 1..5) {
                        filledCount++
                        countsByLvl[lvl]++
                    }
                    sb.append(lvl)
                }
                monthsArr.put(sb.toString())
            }
            val payloadJson = JSONObject().apply {
                put("mode", "YEAR")
                put("label", "Year in Pixels $year")
                put("months", monthsArr)
                val cArr = JSONArray()
                (1..5).forEach { cArr.put(countsByLvl[it]) }
                put("counts", cArr)
            }.toString()
            ShareableAppCard(
                category = SocialConstants.APP_CARD_MOOD_CALENDAR,
                title = "Year in Pixels • $year",
                subtitle = "Matriks warna mood 12 bulan ($filledCount hari tercatat).",
                metricText = "$filledCount Hari Tercatat",
                payload = payloadJson
            )
        }
    }
}
