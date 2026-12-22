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
import com.example.core.util.formatRupiah
import com.example.domain.usecase.BalanceCalculator
import kotlinx.coroutines.flow.first

private data class QuickFinanceSnapshot(
    val personalBalance: Long,
    val businessBalance: Long,
    val masked: Boolean
)

class QuickFinanceWidget : GlanceAppWidget() {

    override suspend fun provideGlance(context: Context, id: GlanceId) {
        val snapshot = loadSnapshot(context)

        val txIntent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
            putExtra(MainActivity.EXTRA_QUICK_ADD_MODE, "TRANSACTION")
        }
        val pulsaIntent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
            putExtra(MainActivity.EXTRA_QUICK_ADD_MODE, "PULSA")
        }
        val openHomeIntent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }

        provideContent {
            Box(
                modifier = GlanceModifier
                    .fillMaxSize()
                    .background(ImageProvider(R.drawable.bg_widget_finance_grad))
                    .cornerRadius(22.dp)
                    .padding(horizontal = 14.dp, vertical = 10.dp)
                    .clickable(actionStartActivity(openHomeIntent)),
                contentAlignment = Alignment.CenterStart
            ) {
                Row(
                    modifier = GlanceModifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    // Balances column
                    Column(modifier = GlanceModifier.defaultWeight()) {
                        Text(
                            text = "Pribadi",
                            style = TextStyle(
                                color = ColorProvider(Color(0xCCFFFFFF)),
                                fontSize = 10.sp
                            ),
                            maxLines = 1
                        )
                        Text(
                            text = formatRupiah(snapshot.personalBalance, snapshot.masked),
                            style = TextStyle(
                                color = ColorProvider(Color.White),
                                fontSize = 13.sp,
                                fontWeight = FontWeight.Bold
                            ),
                            maxLines = 1
                        )
                        Spacer(modifier = GlanceModifier.height(2.dp))
                        Text(
                            text = "Bisnis Pulsa: ${formatRupiah(snapshot.businessBalance, snapshot.masked)}",
                            style = TextStyle(
                                color = ColorProvider(Color(0xE6FFFFFF)),
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Medium
                            ),
                            maxLines = 1
                        )
                    }

                    Spacer(modifier = GlanceModifier.width(8.dp))

                    // Quick Action Buttons
                    Column(horizontalAlignment = Alignment.End) {
                        Box(
                            modifier = GlanceModifier
                                .background(Color.White)
                                .cornerRadius(999.dp)
                                .padding(horizontal = 11.dp, vertical = 5.dp)
                                .clickable(actionStartActivity(txIntent)),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = "+ Transaksi",
                                style = TextStyle(
                                    color = ColorProvider(Color(0xFF065F46)),
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.Bold
                                ),
                                maxLines = 1
                            )
                        }
                        Spacer(modifier = GlanceModifier.height(5.dp))
                        Box(
                            modifier = GlanceModifier
                                .background(Color(0x38FFFFFF))
                                .cornerRadius(999.dp)
                                .padding(horizontal = 11.dp, vertical = 5.dp)
                                .clickable(actionStartActivity(pulsaIntent)),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = "+ Pulsa",
                                style = TextStyle(
                                    color = ColorProvider(Color.White),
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
    }

    private suspend fun loadSnapshot(context: Context): QuickFinanceSnapshot {
        val container = (context.applicationContext as LifeLedgerApp).container
        val accounts = container.database.accountDao().observeActiveAccounts().first()
        val transactions = container.database.transactionDao().observeAll().first()
        val prefs = container.preferencesStore.preferences.first()
        val summary = BalanceCalculator.calculate(accounts, transactions)
        return QuickFinanceSnapshot(
            personalBalance = summary.personalBalance,
            businessBalance = summary.businessBalance,
            masked = prefs.widgetMaskBalances
        )
    }
}

class QuickFinanceWidgetReceiver : GlanceAppWidgetReceiver() {
    override val glanceAppWidget: GlanceAppWidget = QuickFinanceWidget()
}
