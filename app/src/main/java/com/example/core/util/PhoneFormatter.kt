package com.example.core.util

/**
 * Sanitizes Indonesian phone / WhatsApp numbers:
 * - Strips spaces, dashes, parentheses, and any non-digit characters except a leading '+'.
 * - Converts leading "+62" or "62" into "0".
 * Example: "+62 895-1343-1107" -> "089513431107".
 */
fun sanitizeIndonesianPhone(raw: String): String {
    val trimmed = raw.trim()
    if (trimmed.isEmpty()) return ""
    val hasLeadingPlus = trimmed.startsWith("+")
    val digitsOnly = trimmed.filter { it.isDigit() }
    if (digitsOnly.isEmpty()) return ""

    return when {
        hasLeadingPlus && digitsOnly.startsWith("62") -> "0" + digitsOnly.removePrefix("62")
        digitsOnly.startsWith("62") && digitsOnly.length > 3 -> "0" + digitsOnly.removePrefix("62")
        else -> digitsOnly
    }
}
