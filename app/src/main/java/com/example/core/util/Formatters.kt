package com.example.core.util

import java.text.NumberFormat
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

private val localeId = Locale("in", "ID")

fun formatRupiah(amount: Long, isPrivacyEnabled: Boolean = false): String {
    if (isPrivacyEnabled) return "Rp ••••••"
    val formatter = NumberFormat.getNumberInstance(localeId)
    val prefix = if (amount < 0) "-Rp " else "Rp "
    return prefix + formatter.format(kotlin.math.abs(amount))
}

fun formatSignedRupiah(amount: Long, isPrivacyEnabled: Boolean = false): String {
    if (isPrivacyEnabled) return "Rp ••••••"
    val formatter = NumberFormat.getNumberInstance(localeId)
    return when {
        amount > 0 -> "+Rp ${formatter.format(amount)}"
        amount < 0 -> "-Rp ${formatter.format(kotlin.math.abs(amount))}"
        else -> "Rp 0"
    }
}

fun formatPrivacyCount(text: String, isPrivacyEnabled: Boolean): String {
    return if (isPrivacyEnabled) "••••" else text
}

fun todayIsoDate(): String = toIsoDate(System.currentTimeMillis())

fun toIsoDate(epochMillis: Long): String {
    return SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date(epochMillis))
}

fun shiftIsoDate(isoDate: String, daysDelta: Int): String {
    val sdf = SimpleDateFormat("yyyy-MM-dd", Locale.US)
    val date = sdf.parse(isoDate) ?: Date()
    val cal = Calendar.getInstance().apply {
        time = date
        add(Calendar.DAY_OF_YEAR, daysDelta)
    }
    return sdf.format(cal.time)
}

fun isoDateToDisplay(isoDate: String): String {
    val parser = SimpleDateFormat("yyyy-MM-dd", Locale.US)
    val date = parser.parse(isoDate) ?: Date()
    return SimpleDateFormat("EEEE, d MMM yyyy", localeId).format(date)
}

fun isoDateToShort(isoDate: String): String {
    val parser = SimpleDateFormat("yyyy-MM-dd", Locale.US)
    val date = parser.parse(isoDate) ?: Date()
    return SimpleDateFormat("d MMM", localeId).format(date)
}

fun formatDateTime(epochMillis: Long): String {
    return SimpleDateFormat("d MMM yyyy • HH:mm", localeId).format(Date(epochMillis))
}

fun formatDateOnly(epochMillis: Long): String {
    return SimpleDateFormat("d MMM yyyy", localeId).format(Date(epochMillis))
}

fun formatTimeOnly(epochMillis: Long): String {
    return SimpleDateFormat("HH:mm", localeId).format(Date(epochMillis))
}

fun greetingByHour(): String {
    val hour = Calendar.getInstance().get(Calendar.HOUR_OF_DAY)
    return when {
        hour in 4..10 -> "Selamat pagi"
        hour in 11..14 -> "Selamat siang"
        hour in 15..17 -> "Selamat sore"
        else -> "Selamat malam"
    }
}

fun moodEmojiAndLabel(level: Int): Pair<String, String> = when (level) {
    1 -> "😣" to "Stres"
    2 -> "😔" to "Lelah"
    3 -> "😐" to "Netral"
    4 -> "🙂" to "Tenang"
    else -> "😄" to "Senang"
}
