package com.example.widget

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.Context
import android.content.Intent
import android.widget.RemoteViews
import com.example.MainActivity
import com.example.R

/**
 * Homescreen Widget skeleton for LifeLedger.
 * Structured with a Glance-ready state contract so upgrading to Jetpack Glance in Phase 2
 * only requires swapping the renderer while keeping the same snapshot fields.
 */
data class LifeLedgerWidgetState(
    val totalBalanceLabel: String,
    val personalLabel: String,
    val businessLabel: String,
    val investmentLabel: String,
    val isMasked: Boolean
)

class LifeLedgerWidgetReceiver : AppWidgetProvider() {
    override fun onUpdate(
        context: Context,
        appWidgetManager: AppWidgetManager,
        appWidgetIds: IntArray
    ) {
        for (appWidgetId in appWidgetIds) {
            val intent = Intent(context, MainActivity::class.java)
            val pendingIntent = PendingIntent.getActivity(
                context,
                0,
                intent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
            val views = RemoteViews(context.packageName, R.layout.widget_lifeledger).apply {
                setTextViewText(R.id.widget_title, "LifeLedger")
                setTextViewText(R.id.widget_subtitle, "Ketuk untuk membuka ringkasan saldo & aktivitas hari ini.")
                setOnClickPendingIntent(R.id.widget_root, pendingIntent)
            }
            appWidgetManager.updateAppWidget(appWidgetId, views)
        }
    }
}
