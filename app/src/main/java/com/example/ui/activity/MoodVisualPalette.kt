package com.example.ui.activity

import androidx.compose.ui.graphics.Color
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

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
}
