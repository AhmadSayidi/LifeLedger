package com.example.core.util

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.net.Uri
import java.net.URLEncoder

object WhatsAppHelper {

    /**
     * Converts an Indonesian phone number (e.g. "089513431107" or "+62 895-1343-1107")
     * into wa.me international format ("6289513431107").
     */
    fun toWaMeDigits(phone: String): String {
        val local = sanitizeIndonesianPhone(phone)
        if (local.isBlank()) return ""
        return if (local.startsWith("0")) {
            "62" + local.removePrefix("0")
        } else {
            local
        }
    }

    fun buildPiutangReminderMessage(
        personName: String,
        remainingAmount: Long,
        dueDateMillis: Long?
    ): String {
        val formattedAmount = formatRupiah(remainingAmount).removePrefix("Rp ").trim()
        val dueText = dueDateMillis?.let { formatDateOnly(it) } ?: "sesuai kesepakatan"
        return "Halo $personName, sekadar mengingatkan ada catatan tagihan sebesar Rp $formattedAmount dengan jatuh tempo $dueText. Terima kasih ya!"
    }

    /**
     * Opens WhatsApp via wa.me link. Returns true if an activity was launched successfully.
     */
    fun openPiutangReminder(
        context: Context,
        phoneNumber: String,
        personName: String,
        remainingAmount: Long,
        dueDateMillis: Long?
    ): Boolean {
        val waDigits = toWaMeDigits(phoneNumber)
        if (waDigits.isBlank()) return false
        val message = buildPiutangReminderMessage(personName, remainingAmount, dueDateMillis)
        val encoded = URLEncoder.encode(message, "UTF-8")
        val uri = Uri.parse("https://wa.me/$waDigits?text=$encoded")
        val intent = Intent(Intent.ACTION_VIEW, uri).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        return try {
            context.startActivity(intent)
            true
        } catch (_: ActivityNotFoundException) {
            false
        }
    }
}
