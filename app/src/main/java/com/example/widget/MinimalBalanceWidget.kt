package com.example.widget

import android.content.Context
import android.content.Intent
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.glance.GlanceId
import androidx.glance.GlanceModifier
import androidx.glance.action.clickable
import androidx.glance.appwidget.GlanceAppWidget
import androidx.glance.appwidget.GlanceAppWidgetReceiver
import androidx.glance.appwidget.action.actionStartActivity
import androidx.glance.appwidget.cornerRadius
import androidx.glance.appwidget.provideContent
import androidx.glance.background
import androidx.glance.layout.Alignment
import androidx.glance.layout.Box
import androidx.glance.layout.Row
import androidx.glance.layout.Spacer
import androidx.glance.layout.fillMaxSize
import androidx.glance.layout.fillMaxWidth
import androidx.glance.layout.padding
import androidx.glance.layout.width
import androidx.glance.text.FontWeight
import androidx.glance.text.Text
import androidx.glance.text.TextStyle
import androidx.glance.unit.ColorProvider
import com.example.LifeLedgerApp
import com.example.MainActivity
import com.example.core.util.formatRupiah
import com.example.domain.usecase.BalanceCalculator
import kotlinx.coroutines.flow.first

private data class MinimalWidgetSnapshot(
    val enabled: Boolean,
    val personalBalance: Long,
    val masked: Boolean
)

class MinimalBalanceWidget : GlanceAppWidget() {

    override suspend fun provideGlance(context: Context, id: GlanceId) {
        val snapshot = loadSnapshot(context)
        val openHomeIntent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        val openQuickAddIntent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
            putExtra(MainActivity.EXTRA_QUICK_ADD_MODE, "TRANSACTION")
        }

        provideContent {
            Box(
                modifier = GlanceModifier
                    .fillMaxSize()
                    .background(Color(0xFF261E3B))
                    .cornerRadius(16.dp)
                    .padding(horizontal = 12.dp, vertical = 6.dp)
                    .clickable(actionStartActivity(openHomeIntent)),
                contentAlignment = Alignment.CenterStart
            ) {
                if (!snapshot.enabled) {
                    Text(
                        text = "Aktifkan Widget Minimalis di Pengaturan",
                        style = TextStyle(
                            color = ColorProvider(Color(0xFFD1D5DB)),
                            fontSize = 11.sp
                        ),
                        maxLines = 1
                    )
                } else {
                    Row(
                        modifier = GlanceModifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "Saldo: ${formatRupiah(snapshot.personalBalance, snapshot.masked)}",
                            style = TextStyle(
                                color = ColorProvider(Color.White),
                                fontSize = 13.sp,
                                fontWeight = FontWeight.Bold
                            ),
                            modifier = GlanceModifier.defaultWeight(),
                            maxLines = 1
                        )
                        Spacer(modifier = GlanceModifier.width(8.dp))
                        Box(
                            modifier = GlanceModifier
                                .background(Color(0xFF7B61DA))
                                .cornerRadius(999.dp)
                                .padding(horizontal = 12.dp, vertical = 4.dp)
                                .clickable(actionStartActivity(openQuickAddIntent)),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = "+",
                                style = TextStyle(
                                    color = ColorProvider(Color.White),
                                    fontSize = 14.sp,
                                    fontWeight = FontWeight.Bold
                                ),
                                maxLines = 1
                            )
                        }
                    }
                }
            }
        }
    }

    private suspend fun loadSnapshot(context: Context): MinimalWidgetSnapshot {
        val container = (context.applicationContext as LifeLedgerApp).container
        val prefs = container.preferencesStore.preferences.first()
        if (!prefs.minimalWidgetEnabled) {
            return MinimalWidgetSnapshot(enabled = false, personalBalance = 0L, masked = prefs.widgetMaskBalances)
        }
        val accounts = container.database.accountDao().observeActiveAccounts().first()
        val transactions = container.database.transactionDao().observeAll().first()
        val summary = BalanceCalculator.calculate(accounts, transactions)
        return MinimalWidgetSnapshot(
            enabled = true,
            personalBalance = summary.personalBalance,
            masked = prefs.widgetMaskBalances
        )
    }
}

class MinimalBalanceWidgetReceiver : GlanceAppWidgetReceiver() {
    override val glanceAppWidget: GlanceAppWidget = MinimalBalanceWidget()
}
