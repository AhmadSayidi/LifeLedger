package com.example.widget

import android.content.Context
import android.util.Log
import androidx.glance.appwidget.updateAll
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

/**
 * Triggers safe refreshes of all registered LifeLedger Jetpack Glance widgets.
 */
object WidgetUpdater {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    fun refreshAll(context: Context) {
        val appContext = context.applicationContext
        scope.launch {
            refreshAllSuspend(appContext)
        }
    }

    suspend fun refreshAllSuspend(context: Context) {
        val appContext = context.applicationContext
        runCatching {
            LedgyHabitWidget().updateAll(appContext)
        }.onFailure {
            Log.w("WidgetUpdater", "Failed to update LedgyHabitWidget: ${it.message}")
        }
        runCatching {
            QuickFinanceWidget().updateAll(appContext)
        }.onFailure {
            Log.w("WidgetUpdater", "Failed to update QuickFinanceWidget: ${it.message}")
        }
        runCatching {
            DailyBudgetWidget().updateAll(appContext)
        }.onFailure {
            Log.w("WidgetUpdater", "Failed to update DailyBudgetWidget: ${it.message}")
        }
        runCatching {
            MinimalBalanceWidget().updateAll(appContext)
        }.onFailure {
            Log.w("WidgetUpdater", "Failed to update MinimalBalanceWidget: ${it.message}")
        }
    }
}
