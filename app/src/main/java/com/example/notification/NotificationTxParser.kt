package com.example.notification

import com.example.core.model.TransactionType

data class ParsedNotificationTx(
    val type: TransactionType,
    val amount: Long,
    val suggestedTitle: String
)

data class SupportedBankApp(
    val packageName: String,
    val label: String
)

object NotificationTxParser {
    val supportedApps = listOf(
        SupportedBankApp("com.bca", "BCA Mobile / myBCA"),
        SupportedBankApp("id.bmri.livin", "Livin' by Mandiri"),
        SupportedBankApp("id.co.bri.brimo", "BRImo"),
        SupportedBankApp("src.com.bni", "BNI Mobile / wondr"),
        SupportedBankApp("com.jago.digitalBanking", "Bank Jago"),
        SupportedBankApp("id.co.bankbkemobile.digitalbank", "SeaBank"),
        SupportedBankApp("com.gojek.app", "GoPay"),
        SupportedBankApp("ovo.id", "OVO"),
        SupportedBankApp("id.dana", "DANA"),
        SupportedBankApp("com.shopee.id", "ShopeePay")
    )

    private val amountRegex = Regex(
        """(?i)(?:rp\.?\s*|idr\s*)(\d{1,3}(?:[.,]\d{3})+(?:[.,]\d{1,2})?|\d{4,}(?:[.,]\d{1,2})?)"""
    )

    private val incomeKeywords = listOf(
        "diterima", "transfer masuk", "dana masuk", "top up berhasil", "topup berhasil",
        "pembayaran diterima", "cashback", "refund", "menerima", "masuk sebesar",
        "kredit", "berhasil diterima", "setoran", "gaji"
    )

    private val expenseKeywords = listOf(
        "pembayaran", "bayar", "berhasil dikirim", "transfer ke", "kirim uang",
        "debit", "keluar", "terpotong", "transaksi berhasil", "membayar", "tarik tunai",
        "belanja", "qris", "beli", "tagihan", "biaya"
    )

    fun appLabelForPackage(pkg: String): String {
        return supportedApps.firstOrNull { it.packageName == pkg }?.label ?: pkg
    }

    fun parse(title: String, text: String, sourceLabel: String): ParsedNotificationTx? {
        val combined = "$title $text".trim()
        if (combined.isBlank()) return null

        val match = amountRegex.find(combined) ?: return null
        val amount = parseIndonesianAmount(match.groupValues[1]) ?: return null
        if (amount < 100L) return null

        val lower = combined.lowercase()
        val isIncome = incomeKeywords.any { lower.contains(it) }
        val isExpense = expenseKeywords.any { lower.contains(it) }

        // Ignore OTPs / promo messages without transaction direction words
        if (!isIncome && !isExpense) return null
        if (lower.contains("kode otp") || lower.contains("verifikasi") || lower.contains("promo ") || lower.contains("voucher ")) {
            return null
        }

        val type = when {
            isIncome && !lower.contains("transfer ke") && !lower.contains("berhasil dikirim") -> TransactionType.PEMASUKAN
            else -> TransactionType.PENGELUARAN
        }

        val cleanedTitle = title.ifBlank { sourceLabel }
            .replace(Regex("""\s+"""), " ")
            .take(48)
        val suffix = if (type == TransactionType.PEMASUKAN) "Masuk" else "Keluar"
        val suggestedTitle = if (cleanedTitle.contains(sourceLabel, ignoreCase = true)) {
            cleanedTitle
        } else {
            "$sourceLabel ($suffix): $cleanedTitle".take(60)
        }

        return ParsedNotificationTx(
            type = type,
            amount = amount,
            suggestedTitle = suggestedTitle
        )
    }

    private fun parseIndonesianAmount(raw: String): Long? {
        // Strip trailing decimals like ,00 or .00
        val noDecimals = raw.replace(Regex("""[.,]\d{1,2}$"""), "")
        val digits = noDecimals.filter(Char::isDigit)
        return digits.toLongOrNull()
    }
}
