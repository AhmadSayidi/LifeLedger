package com.example.ui.activity

import androidx.compose.ui.graphics.Color
import com.example.data.local.entity.MoodLogEntity
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import kotlin.math.roundToInt

data class DayMoodSummary(
    val logDate: String,
    val dominantLevel: Int,
    val avgScore: Double,
    val entryCount: Int,
    val countsByLevel: Map<Int, Int>,
    val entries: List<MoodLogEntity>,
    val latestMood: MoodLogEntity
)

object MoodVisualPalette {
    // 1=Stres/Buruk (Merah/Pink), 2=Lelah/Sedih (Ungu), 3=Netral (Kuning),
    // 4=Tenang (Biru pastel), 5=Senang/Bagus (Hijau mint)
    fun orbColor(level: Int): Color = when (level) {
        1 -> Color(0xFFF43F5E) // rose/pink-red
        2 -> Color(0xFF8B5CF6) // lavender-purple
        3 -> Color(0xFFF59E0B) // warm amber-yellow
        4 -> Color(0xFF38BDF8) // calm sky blue
        else -> Color(0xFF34D399) // fresh mint green
    }

    fun pastelCellBg(level: Int): Color = when (level) {
        1 -> Color(0xFFFECDD3) // soft rose
        2 -> Color(0xFFDDD6FE) // soft lavender
        3 -> Color(0xFFFEF08A) // soft butter yellow
        4 -> Color(0xFFBAE6FD) // soft sky blue
        else -> Color(0xFFBBF7D0) // soft mint green
    }

    fun onPastelText(level: Int): Color = when (level) {
        1 -> Color(0xFF881337)
        2 -> Color(0xFF4C1D95)
        3 -> Color(0xFF78350F)
        4 -> Color(0xFF0C4A6E)
        else -> Color(0xFF14532D)
    }

    fun shortLabel(level: Int): String = when (level) {
        1 -> "Buruk"
        2 -> "Lelah"
        3 -> "Biasa"
        4 -> "Tenang"
        else -> "Senang"
    }

    fun epochMillisToIsoDate(epochMillis: Long): String {
        return SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date(epochMillis))
    }

    // 6 slots of 4 hours each within a day: 00-03, 04-07, 08-11, 12-15, 16-19, 20-23
    fun slotIndexForTime(epochMillis: Long): Int {
        val hour = Calendar.getInstance().apply { timeInMillis = epochMillis }.get(Calendar.HOUR_OF_DAY)
        return (hour / 4).coerceIn(0, 5)
    }

    fun slotLabel(slotIndex: Int): String = when (slotIndex.coerceIn(0, 5)) {
        0 -> "Dini Hari"
        1 -> "Pagi"
        2 -> "Menjelang Siang"
        3 -> "Siang"
        4 -> "Sore"
        else -> "Malam"
    }

    fun slotShortLabel(slotIndex: Int): String = when (slotIndex.coerceIn(0, 5)) {
        0 -> "Dini"
        1 -> "Pagi"
        2 -> "Pagi+"
        3 -> "Siang"
        4 -> "Sore"
        else -> "Malam"
    }

    fun slotRangeLabel(slotIndex: Int): String = when (slotIndex.coerceIn(0, 5)) {
        0 -> "00:00–03:59"
        1 -> "04:00–07:59"
        2 -> "08:00–11:59"
        3 -> "12:00–15:59"
        4 -> "16:00–19:59"
        else -> "20:00–23:59"
    }

    fun aggregateDayMoods(dayMoods: List<MoodLogEntity>): DayMoodSummary? {
        if (dayMoods.isEmpty()) return null
        val ordered = dayMoods.sortedBy { it.recordedAt }
        val counts = ordered.groupingBy { it.moodLevel.coerceIn(1, 5) }.eachCount()
        val avg = ordered.map { it.moodLevel.coerceIn(1, 5) }.average()
        val roundedAvg = avg.roundToInt().coerceIn(1, 5)
        val maxCount = counts.values.maxOrNull() ?: 0
        val tiedTopLevels = counts.filterValues { it == maxCount }.keys
        // Dominant mood: highest frequency; if tied, prefer rounded average or latest entry in the tie
        val dominant = when {
            tiedTopLevels.size == 1 -> tiedTopLevels.first()
            roundedAvg in tiedTopLevels -> roundedAvg
            else -> ordered.lastOrNull { it.moodLevel.coerceIn(1, 5) in tiedTopLevels }?.moodLevel?.coerceIn(1, 5) ?: roundedAvg
        }
        return DayMoodSummary(
            logDate = ordered.first().logDate,
            dominantLevel = dominant,
            avgScore = avg,
            entryCount = ordered.size,
            countsByLevel = counts,
            entries = ordered,
            latestMood = ordered.last()
        )
    }

    fun aggregateMoodsByDate(moods: List<MoodLogEntity>): Map<String, DayMoodSummary> {
        return moods
            .groupBy { it.logDate }
            .mapNotNull { (date, list) -> aggregateDayMoods(list)?.let { date to it } }
            .toMap()
    }
}
