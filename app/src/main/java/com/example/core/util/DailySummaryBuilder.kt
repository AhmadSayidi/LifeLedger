package com.example.core.util

import com.example.core.model.TransactionType
import com.example.data.local.entity.HabitEntity
import com.example.data.local.entity.HabitLogEntity
import com.example.data.local.entity.MoodLogEntity
import com.example.data.local.entity.PulsaTransactionEntity
import com.example.data.local.entity.TransactionEntity

data class DailySummaryData(
    val isoDate: String,
    val displayDate: String,
    val incomeToday: Long,
    val expenseToday: Long,
    val netToday: Long,
    val txCountToday: Int,
    val pulsaProfitToday: Long,
    val pulsaCountToday: Int,
    val habitsDone: Int,
    val habitsTotal: Int,
    val moodEmoji: String,
    val moodLabel: String,
    val hasMood: Boolean
)

object DailySummaryBuilder {

    fun build(
        isoDate: String = todayIsoDate(),
        transactions: List<TransactionEntity>,
        pulsaTransactions: List<PulsaTransactionEntity>,
        habits: List<HabitEntity>,
        habitLogs: List<HabitLogEntity>,
        latestMoodToday: MoodLogEntity?
    ): DailySummaryData {
        val todayTx = transactions.filter { toIsoDate(it.occurredAt) == isoDate }
        val incomeToday = todayTx.filter { it.type == TransactionType.PEMASUKAN }.sumOf { it.amount }
        val expenseToday = todayTx.filter { it.type == TransactionType.PENGELUARAN }.sumOf { it.amount }
        val transferAdminToday = todayTx.filter { it.type == TransactionType.TRANSFER }.sumOf { it.adminFeeAmount }

        val todayPulsa = pulsaTransactions.filter {
            toIsoDate(it.transactionDate) == isoDate &&
                it.status.equals("Sukses", ignoreCase = true) &&
                !it.isPricePending
        }
        val pulsaOmzet = todayPulsa.sumOf { it.price }
        val pulsaModal = todayPulsa.sumOf { it.costPrice ?: it.price }
        val pulsaProfit = pulsaOmzet - pulsaModal - transferAdminToday

        val doneIds = habitLogs
            .filter { it.logDate == isoDate && it.completed }
            .map { it.habitId }
            .toSet()
        val habitsDone = habits.count { it.id in doneIds }

        val (moodEmoji, moodLabel) = if (latestMoodToday != null && latestMoodToday.logDate == isoDate) {
            moodEmojiAndLabel(latestMoodToday.moodLevel)
        } else {
            "—" to "Belum dicatat"
        }

        return DailySummaryData(
            isoDate = isoDate,
            displayDate = isoDateToDisplay(isoDate),
            incomeToday = incomeToday,
            expenseToday = expenseToday,
            netToday = incomeToday - expenseToday,
            txCountToday = todayTx.size,
            pulsaProfitToday = pulsaProfit,
            pulsaCountToday = todayPulsa.size,
            habitsDone = habitsDone,
            habitsTotal = habits.size,
            moodEmoji = moodEmoji,
            moodLabel = moodLabel,
            hasMood = latestMoodToday != null && latestMoodToday.logDate == isoDate
        )
    }

    fun formatAsPlainText(summary: DailySummaryData): String = buildString {
        appendLine("Rekap Harian LifeLedger (${summary.displayDate})")
        appendLine("• Uang Masuk: ${formatRupiah(summary.incomeToday)}")
        appendLine("• Uang Keluar: ${formatRupiah(summary.expenseToday)}")
        appendLine("• Selisih Bersih: ${formatSignedRupiah(summary.netToday)}")
        appendLine("• Laba Bisnis Pulsa (${summary.pulsaCountToday} sukses): ${formatSignedRupiah(summary.pulsaProfitToday)}")
        appendLine("• Rutinitas: ${summary.habitsDone}/${summary.habitsTotal} selesai")
        append("• Mood Hari Ini: ${if (summary.hasMood) "${summary.moodEmoji} ${summary.moodLabel}" else summary.moodLabel}")
    }
}
