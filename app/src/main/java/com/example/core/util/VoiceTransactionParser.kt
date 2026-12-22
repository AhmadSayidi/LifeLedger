package com.example.core.util

import com.example.core.model.TransactionType
import com.example.data.local.entity.AccountEntity
import kotlin.math.roundToLong

data class ParsedVoiceTransaction(
    val type: TransactionType,
    val amount: Long,
    val title: String,
    val accountHint: String?,
    val matchedAccountId: Long?,
    val rawTranscript: String
)

object VoiceTransactionParser {

    private val incomeKeywords = listOf(
        "terima", "dapat", "dapet", "gaji", "bonus", "masuk", "pemasukan",
        "penjualan", "jual", "untung", "laba", "cashback", "hadiah", "honor",
        "bayaran", "dibayar", "refund", "kembalian", "top up masuk", "transfer masuk"
    )
    private val transferKeywords = listOf("transfer ke", "kirim uang", "pindah saldo", "suntik modal", "tarik untung", "prive")

    private val amountRegex = Regex(
        """(?i)(?:rp\.?\s*)?(\d+(?:[.,]\d{1,3})*)\s*(juta|jt|ribu|rb|ratus|k)?\b"""
    )

    fun parse(rawTranscript: String, accounts: List<AccountEntity>): ParsedVoiceTransaction {
        val text = rawTranscript.trim()
        val lower = text.lowercase()

        // 1. Detect transaction type
        val type = when {
            transferKeywords.any { lower.contains(it) } -> TransactionType.TRANSFER
            incomeKeywords.any { lower.contains(it) } -> TransactionType.PEMASUKAN
            else -> TransactionType.PENGELUARAN
        }

        // 2. Extract amount (supports "20 ribu", "1,5 juta", "500rb", "25.000", "setengah juta")
        var amount = 0L
        var matchedSpan: IntRange? = null

        if (lower.contains("setengah juta")) {
            amount = 500_000L
        } else if (lower.contains("seratus ribu")) {
            amount = 100_000L
        } else {
            val match = amountRegex.findAll(lower)
                .mapNotNull { m ->
                    val numRaw = m.groupValues[1]
                    val unit = m.groupValues[2]
                    val parsed = parseNumberWithUnit(numRaw, unit)
                    if (parsed >= 100L) Triple(parsed, m.range, unit.isNotBlank()) else null
                }
                .firstOrNull { it.third } // prefer explicit unit like "ribu"/"juta"
                ?: amountRegex.findAll(lower)
                    .mapNotNull { m ->
                        val parsed = parseNumberWithUnit(m.groupValues[1], m.groupValues[2])
                        if (parsed >= 100L) Triple(parsed, m.range, false) else null
                    }
                    .maxByOrNull { it.first }

            if (match != null) {
                amount = match.first
                matchedSpan = match.second
            }
        }

        // 3. Match account mention (e.g. "pakai tunai", "dari bca", "ke dana", "gopay")
        val matchedAccount = accounts.firstOrNull { acc ->
            val accName = acc.name.trim().lowercase()
            accName.isNotBlank() && lower.contains(accName)
        } ?: when {
            lower.contains("tunai") || lower.contains("cash") ->
                accounts.firstOrNull { it.name.contains("tunai", true) || it.name.contains("kas", true) }
            else -> null
        }

        val accountHint = Regex("""(?i)\b(?:pakai|pake|dari|via|dengan|ke)\s+([a-z0-9\s]{2,20})$""")
            .find(text)
            ?.groupValues
            ?.getOrNull(1)
            ?.trim()

        // 4. Build concise title/description
        var cleaned = text
        if (matchedSpan != null) {
            cleaned = cleaned.removeRange(matchedSpan)
        }
        cleaned = cleaned
            .replace(Regex("""(?i)\b(?:setengah juta|seratus ribu)\b"""), "")
            .replace(Regex("""(?i)\b(?:pakai|pake|dari|via|dengan)\s+[a-z0-9\s]{2,20}$"""), "")
            .replace(Regex("""(?i)\b(?:rp\.?|sebesar|senilai)\b"""), "")
            .replace(Regex("""\s+"""), " ")
            .trim(' ', ',', '.', '-')
            .replaceFirstChar { if (it.isLowerCase()) it.titlecase() else it.toString() }

        return ParsedVoiceTransaction(
            type = type,
            amount = amount,
            title = cleaned.ifBlank { if (type == TransactionType.PEMASUKAN) "Pemasukan Suara" else "Pengeluaran Suara" },
            accountHint = matchedAccount?.name ?: accountHint,
            matchedAccountId = matchedAccount?.id,
            rawTranscript = text
        )
    }

    private fun parseNumberWithUnit(numRaw: String, unit: String): Long {
        val u = unit.lowercase()
        return if (u.isNotBlank()) {
            val normalized = if (numRaw.contains(',') && !numRaw.contains('.')) {
                numRaw.replace(',', '.')
            } else if (numRaw.contains('.') && numRaw.substringAfterLast('.').length <= 2) {
                numRaw.replace(",", "")
            } else {
                numRaw.replace(".", "").replace(",", ".")
            }
            val value = normalized.toDoubleOrNull() ?: return 0L
            val multiplier = when (u) {
                "juta", "jt" -> 1_000_000.0
                "ribu", "rb", "k" -> 1_000.0
                "ratus" -> 100.0
                else -> 1.0
            }
            (value * multiplier).roundToLong()
        } else {
            // Strip thousand separators
            val digitsOnly = numRaw.filter(Char::isDigit)
            digitsOnly.toLongOrNull() ?: 0L
        }
    }
}
