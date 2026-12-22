package com.example.widget

import android.content.Context
import android.content.Intent
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.glance.GlanceId
import androidx.glance.GlanceModifier
import androidx.glance.ImageProvider
import androidx.glance.action.clickable
import androidx.glance.appwidget.GlanceAppWidget
import androidx.glance.appwidget.GlanceAppWidgetReceiver
import androidx.glance.appwidget.action.actionStartActivity
import androidx.glance.appwidget.cornerRadius
import androidx.glance.appwidget.provideContent
import androidx.glance.background
import androidx.glance.layout.Alignment
import androidx.glance.layout.Box
import androidx.glance.layout.Column
import androidx.glance.layout.Row
import androidx.glance.layout.Spacer
import androidx.glance.layout.fillMaxSize
import androidx.glance.layout.fillMaxWidth
import androidx.glance.layout.height
import androidx.glance.layout.padding
import androidx.glance.layout.width
import androidx.glance.text.FontWeight
import androidx.glance.text.Text
import androidx.glance.text.TextStyle
import androidx.glance.unit.ColorProvider
import com.example.LifeLedgerApp
import com.example.MainActivity
import com.example.R
import com.example.core.model.TransactionType
import com.example.core.util.formatRupiah
import com.example.core.util.toIsoDate
import com.example.core.util.todayIsoDate
import com.example.domain.usecase.BalanceCalculator
import kotlinx.coroutines.flow.first
import java.util.Calendar

private data class DailyBudgetSnapshot(
    val dailyLimit: Long,
    val remainingPool: Long,
    val remainingDays: Int,
    val usesBudget: Boolean,
    val masked: Boolean
)

class DailyBudgetWidget : GlanceAppWidget() {

    override suspend fun provideGlance(context: Context, id: GlanceId) {
        val snapshot = loadSnapshot(context)

        val openTxIntent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
            putExtra(MainActivity.EXTRA_QUICK_ADD_MODE, "TRANSACTION")
        }
        val openHomeIntent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }

        val subtitle = when {
            snapshot.masked -> "Ketuk untuk buka LifeLedger"
            snapshot.usesBudget -> "Sisa anggaran ${formatRupiah(snapshot.remainingPool)} • ${snapshot.remainingDays} hari"
            else -> "Estimasi saldo pribadi ÷ ${snapshot.remainingDays} hari"
        }

        provideContent {
            Box(
                modifier = GlanceModifier
                    .fillMaxSize()
                    .background(ImageProvider(R.drawable.bg_widget_indigo_grad))
                    .cornerRadius(22.dp)
                    .padding(horizontal = 14.dp, vertical = 10.dp)
                    .clickable(actionStartActivity(openHomeIntent)),
                contentAlignment = Alignment.CenterStart
            ) {
                Row(
                    modifier = GlanceModifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = GlanceModifier.defaultWeight()) {
                        Text(
                            text = if (snapshot.dailyLimit < 0L) "Anggaran Bulan Ini Melebihi Batas" else "Jatah Aman Hari Ini",
                            style = TextStyle(
                                color = ColorProvider(Color(0xDDFFFFFF)),
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Medium
                            ),
                            maxLines = 1
                        )
                        Spacer(modifier = GlanceModifier.height(2.dp))
                        Text(
                            text = formatRupiah(snapshot.dailyLimit, snapshot.masked),
                            style = TextStyle(
                                color = ColorProvider(if (snapshot.dailyLimit < 0L) Color(0xFFFFD1D1) else Color.White),
                                fontSize = 18.sp,
                                fontWeight = FontWeight.Bold
                            ),
                            maxLines = 1
                        )
                        Spacer(modifier = GlanceModifier.height(2.dp))
                        Text(
                            text = subtitle,
                            style = TextStyle(
                                color = ColorProvider(Color(0xCCFFFFFF)),
                                fontSize = 10.sp
                            ),
                            maxLines = 1
                        )
                    }
                    Spacer(modifier = GlanceModifier.width(8.dp))
                    Box(
                        modifier = GlanceModifier
                            .background(Color.White)
                            .cornerRadius(999.dp)
                            .padding(horizontal = 12.dp, vertical = 8.dp)
                            .clickable(actionStartActivity(openTxIntent)),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = "+ Catat",
                            style = TextStyle(
                                color = ColorProvider(Color(0xFF3730A3)),
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold
                            ),
                            maxLines = 1
                        )
                    }
                }
            }
        }
    }

    private suspend fun loadSnapshot(context: Context): DailyBudgetSnapshot {
        val container = (context.applicationContext as LifeLedgerApp).container
        val db = container.database
        val todayIso = todayIsoDate()
        val monthKey = todayIso.take(7)

        val cal = Calendar.getInstance()
        val daysInMonth = cal.getActualMaximum(Calendar.DAY_OF_MONTH)
        val todayDay = cal.get(Calendar.DAY_OF_MONTH)
        val remainingDays = (daysInMonth - todayDay + 1).coerceAtLeast(1)

        val accounts = db.accountDao().observeActiveAccounts().first()
        val transactions = db.transactionDao().observeAll().first()
        val budgets = db.categoryBudgetDao().getAllOnce().filter { it.monthKey == monthKey }
        val prefs = container.preferencesStore.preferences.first()

        val totalBudget = budgets.sumOf { it.limitAmount }
        return if (totalBudget > 0L) {
            val budgetCatIds = budgets.map { it.categoryId }.toSet()
            val spent = transactions.filter { tx ->
                tx.type == TransactionType.PENGELUARAN &&
                    toIsoDate(tx.occurredAt).startsWith(monthKey) &&
                    tx.categoryId in budgetCatIds
            }.sumOf { it.amount }
            val remaining = totalBudget - spent
            DailyBudgetSnapshot(
                dailyLimit = remaining / remainingDays,
                remainingPool = remaining,
                remainingDays = remainingDays,
                usesBudget = true,
                masked = prefs.widgetMaskBalances
            )
        } else {
            val balanceSummary = BalanceCalculator.calculate(accounts, transactions)
            DailyBudgetSnapshot(
                dailyLimit = balanceSummary.personalBalance / remainingDays,
                remainingPool = balanceSummary.personalBalance,
                remainingDays = remainingDays,
                usesBudget = false,
                masked = prefs.widgetMaskBalances
            )
        }
    }
}

class DailyBudgetWidgetReceiver : GlanceAppWidgetReceiver() {
    override val glanceAppWidget: GlanceAppWidget = DailyBudgetWidget()
}
