package com.example.data.export

import android.content.Context
import android.graphics.Color
import android.graphics.Paint
import android.graphics.pdf.PdfDocument
import com.example.core.model.TransactionType
import com.example.core.util.LocalDownloadsWriter
import com.example.core.util.formatRupiah
import com.example.core.util.toIsoDate
import com.example.data.local.entity.CategoryEntity
import com.example.data.local.entity.PulsaTransactionEntity
import com.example.data.local.entity.TransactionEntity
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

data class CategoryExpenseSlice(
    val categoryName: String,
    val totalAmount: Long,
    val shareFraction: Float
)

data class MonthlyReportData(
    val monthKey: String, // yyyy-MM
    val monthLabel: String,
    val totalIncome: Long,
    val totalExpense: Long,
    val netCashflow: Long,
    val totalTransferAdminFee: Long,
    val topExpenseCategories: List<CategoryExpenseSlice>,
    val pulsaCountSuccess: Int,
    val pulsaOmzet: Long,
    val pulsaModal: Long,
    val pulsaNetProfit: Long,
    val transactionCount: Int
)

object MonthlyReportCalculator {
    private val localeId = Locale("in", "ID")

    fun monthLabel(monthKey: String): String {
        val date = SimpleDateFormat("yyyy-MM", Locale.US).parse(monthKey) ?: Date()
        return SimpleDateFormat("MMMM yyyy", localeId).format(date)
    }

    fun calculate(
        monthKey: String,
        transactions: List<TransactionEntity>,
        categories: List<CategoryEntity>,
        pulsaTransactions: List<PulsaTransactionEntity>,
        cycleStartDay: Int = 1
    ): MonthlyReportData {
        val cycle = com.example.core.util.BillingCycleHelper.cycleForMonthKey(monthKey, cycleStartDay)
        val catMap = categories.associateBy { it.id }
        val monthTx = transactions.filter { cycle.contains(toIsoDate(it.occurredAt)) }
        val totalIncome = monthTx.filter { it.type == TransactionType.PEMASUKAN }.sumOf { it.amount }
        val totalExpense = monthTx.filter { it.type == TransactionType.PENGELUARAN }.sumOf { it.amount }
        val totalAdminFee = monthTx
            .filter { it.type == TransactionType.TRANSFER }
            .sumOf { it.adminFeeAmount }

        val groupedExpense = monthTx
            .filter { it.type == TransactionType.PENGELUARAN }
            .groupBy { it.categoryId?.let { cid -> catMap[cid]?.name } ?: "Lainnya" }
            .mapValues { (_, list) -> list.sumOf { it.amount } }
            .entries
            .sortedByDescending { it.value }
            .take(5)
            .map { (name, amount) ->
                CategoryExpenseSlice(
                    categoryName = name,
                    totalAmount = amount,
                    shareFraction = if (totalExpense > 0L) amount.toFloat() / totalExpense.toFloat() else 0f
                )
            }

        val monthPulsaSuccess = pulsaTransactions.filter {
            cycle.contains(toIsoDate(it.transactionDate)) &&
                it.status.equals("Sukses", ignoreCase = true) &&
                !it.isPricePending
        }
        val pulsaOmzet = monthPulsaSuccess.sumOf { it.price }
        val pulsaModal = monthPulsaSuccess.sumOf { it.costPrice ?: it.price }
        val pulsaNetProfit = pulsaOmzet - pulsaModal - totalAdminFee

        return MonthlyReportData(
            monthKey = monthKey,
            monthLabel = if (cycleStartDay.coerceIn(1, 28) == 1) monthLabel(monthKey) else "${monthLabel(monthKey)} (${cycle.displayRange})",
            totalIncome = totalIncome,
            totalExpense = totalExpense,
            netCashflow = totalIncome - totalExpense,
            totalTransferAdminFee = totalAdminFee,
            topExpenseCategories = groupedExpense,
            pulsaCountSuccess = monthPulsaSuccess.size,
            pulsaOmzet = pulsaOmzet,
            pulsaModal = pulsaModal,
            pulsaNetProfit = pulsaNetProfit,
            transactionCount = monthTx.size
        )
    }
}

object MonthlyReportExporter {

    suspend fun exportCsv(context: Context, report: MonthlyReportData): Result<String> =
        withContext(Dispatchers.IO) {
            val csv = buildString {
                appendLine("Laporan Bulanan LifeLedger,${csvEscape(report.monthLabel)}")
                appendLine("Metrik,Nominal (Rp)")
                appendLine("Total Pemasukan,${report.totalIncome}")
                appendLine("Total Pengeluaran,${report.totalExpense}")
                appendLine("Arus Kas Bersih,${report.netCashflow}")
                appendLine("Total Transaksi,${report.transactionCount}")
                appendLine()
                appendLine("Bisnis Pulsa (${report.pulsaCountSuccess} transaksi sukses),Nominal (Rp)")
                appendLine("Total Omzet,${report.pulsaOmzet}")
                appendLine("Total Modal,${report.pulsaModal}")
                appendLine("Total Biaya Admin (ADM) Transfer,${report.totalTransferAdminFee}")
                appendLine("Laba Bersih Pulsa,${report.pulsaNetProfit}")
                appendLine()
                appendLine("Kategori Pengeluaran Terbesar,Nominal (Rp),Porsi (%)")
                report.topExpenseCategories.forEach { slice ->
                    val pct = String.format(Locale.US, "%.1f", slice.shareFraction * 100f)
                    appendLine("${csvEscape(slice.categoryName)},${slice.totalAmount},$pct")
                }
            }
            val fileName = "lifeledger_laporan_${report.monthKey}.csv"
            LocalDownloadsWriter.writeText(context, fileName, "text/csv", csv)
        }

    suspend fun exportPdf(context: Context, report: MonthlyReportData): Result<String> =
        withContext(Dispatchers.IO) {
            val fileName = "lifeledger_laporan_${report.monthKey}.pdf"
            LocalDownloadsWriter.writeBytes(context, fileName, "application/pdf") { stream ->
                val pdf = PdfDocument()
                val pageInfo = PdfDocument.PageInfo.Builder(595, 842, 1).create()
                val page = pdf.startPage(pageInfo)
                val canvas = page.canvas

                val titlePaint = Paint().apply {
                    color = Color.parseColor("#2A4B3D")
                    textSize = 22f
                    isFakeBoldText = true
                }
                val sectionPaint = Paint().apply {
                    color = Color.parseColor("#2A4B3D")
                    textSize = 14f
                    isFakeBoldText = true
                }
                val bodyPaint = Paint().apply {
                    color = Color.parseColor("#1D2421")
                    textSize = 12f
                }
                val mutedPaint = Paint().apply {
                    color = Color.parseColor("#5C6862")
                    textSize = 10f
                }
                val barIncomePaint = Paint().apply { color = Color.parseColor("#2E7D5B") }
                val barExpensePaint = Paint().apply { color = Color.parseColor("#C24A3E") }

                var y = 56f
                canvas.drawText("LifeLedger — Laporan Bulanan", 40f, y, titlePaint)
                y += 22f
                canvas.drawText("Periode: ${report.monthLabel} (${report.monthKey})", 40f, y, mutedPaint)
                y += 32f

                // Cashflow section
                canvas.drawText("Ringkasan Keuangan Pribadi", 40f, y, sectionPaint)
                y += 20f
                canvas.drawText("Total Pemasukan: ${formatRupiah(report.totalIncome)}", 48f, y, bodyPaint)
                y += 18f
                canvas.drawText("Total Pengeluaran: ${formatRupiah(report.totalExpense)}", 48f, y, bodyPaint)
                y += 18f
                canvas.drawText("Arus Kas Bersih: ${formatRupiah(report.netCashflow)}", 48f, y, bodyPaint)
                y += 24f

                // Simple horizontal bar comparison
                val maxVal = maxOf(report.totalIncome, report.totalExpense, 1L).toFloat()
                val maxBarW = 460f
                val inW = (report.totalIncome.toFloat() / maxVal) * maxBarW
                val outW = (report.totalExpense.toFloat() / maxVal) * maxBarW
                canvas.drawRect(48f, y, 48f + inW, y + 14f, barIncomePaint)
                y += 20f
                canvas.drawRect(48f, y, 48f + outW, y + 14f, barExpensePaint)
                y += 34f

                // Pulsa section
                canvas.drawText("Ringkasan Laba Bersih Bisnis Pulsa", 40f, y, sectionPaint)
                y += 20f
                canvas.drawText("Transaksi Sukses: ${report.pulsaCountSuccess}", 48f, y, bodyPaint)
                y += 18f
                canvas.drawText("Total Omzet: ${formatRupiah(report.pulsaOmzet)}", 48f, y, bodyPaint)
                y += 18f
                canvas.drawText("Total Modal: ${formatRupiah(report.pulsaModal)}", 48f, y, bodyPaint)
                y += 18f
                canvas.drawText("Total Biaya Admin (ADM) Transfer: ${formatRupiah(report.totalTransferAdminFee)}", 48f, y, bodyPaint)
                y += 18f
                canvas.drawText("Laba Bersih: ${formatRupiah(report.pulsaNetProfit)}", 48f, y, sectionPaint)
                y += 32f

                // Top Expense Categories
                canvas.drawText("Kategori Pengeluaran Terbesar", 40f, y, sectionPaint)
                y += 20f
                if (report.topExpenseCategories.isEmpty()) {
                    canvas.drawText("Belum ada pengeluaran pada bulan ini.", 48f, y, mutedPaint)
                } else {
                    report.topExpenseCategories.forEach { slice ->
                        val pct = String.format(Locale.US, "%.1f%%", slice.shareFraction * 100f)
                        canvas.drawText(
                            "- ${slice.categoryName}: ${formatRupiah(slice.totalAmount)} ($pct)",
                            48f,
                            y,
                            bodyPaint
                        )
                        y += 18f
                    }
                }

                pdf.finishPage(page)
                pdf.writeTo(stream)
                pdf.close()
            }
        }

    private fun csvEscape(raw: String): String {
        val escaped = raw.replace("\"", "\"\"")
        return if (escaped.contains(',') || escaped.contains('"') || escaped.contains('\n')) {
            "\"$escaped\""
        } else {
            escaped
        }
    }
}
