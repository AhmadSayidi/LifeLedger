package com.example.notification

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.service.notification.NotificationListenerService
import android.service.notification.StatusBarNotification
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import com.example.LifeLedgerApp
import com.example.MainActivity
import com.example.R
import com.example.core.util.formatRupiah
import com.example.data.local.entity.NotificationTxDraftEntity
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

class BankNotificationListenerService : NotificationListenerService() {
    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    override fun onNotificationPosted(sbn: StatusBarNotification?) {
        val posted = sbn ?: return
        val pkg = posted.packageName ?: return
        if (pkg == applicationContext.packageName) return

        val extras = posted.notification?.extras ?: return
        val title = extras.getCharSequence("android.title")?.toString().orEmpty()
        val text = extras.getCharSequence("android.bigText")?.toString()
            ?: extras.getCharSequence("android.text")?.toString().orEmpty()
        if (title.isBlank() && text.isBlank()) return

        serviceScope.launch {
            runCatching {
                val app = applicationContext as? LifeLedgerApp ?: return@launch
                val prefs = app.container.preferencesStore.preferences.first()
                if (!prefs.notifAutoDetectEnabled) return@launch

                val allowedSet = prefs.notifAllowedPackagesCsv
                    .split(',')
                    .map { it.trim() }
                    .filter { it.isNotEmpty() }
                    .toSet()
                if (pkg !in allowedSet) return@launch

                val appName = NotificationTxParser.appLabelForPackage(pkg)
                val parsed = NotificationTxParser.parse(title, text, appName) ?: return@launch

                val draftDao = app.container.database.notificationTxDraftDao()
                val twoMinutesAgo = System.currentTimeMillis() - 120_000L
                val cleanRaw = text.ifBlank { title }.take(280)
                if (draftDao.countDuplicateRecent(cleanRaw, parsed.amount, twoMinutesAgo) > 0) {
                    return@launch
                }

                val draftId = draftDao.insert(
                    NotificationTxDraftEntity(
                        sourcePackage = pkg,
                        sourceAppName = appName,
                        rawTitle = title.take(100),
                        rawText = cleanRaw,
                        suggestedType = parsed.type.name,
                        amount = parsed.amount,
                        suggestedTitle = parsed.suggestedTitle,
                        status = "PENDING",
                        detectedAt = System.currentTimeMillis()
                    )
                )

                showDraftDetectedNotification(
                    draftId = draftId.toInt(),
                    sourceName = appName,
                    amount = parsed.amount,
                    isIncome = parsed.type.name == "PEMASUKAN"
                )
            }
        }
    }

    private fun showDraftDetectedNotification(
        draftId: Int,
        sourceName: String,
        amount: Long,
        isIncome: Boolean
    ) {
        val manager = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(
                CHANNEL_ID,
                "Draf Transaksi Otomatis",
                NotificationManager.IMPORTANCE_DEFAULT
            ).apply {
                description = "Pemberitahuan saat transaksi terdeteksi dari notifikasi bank/e-wallet"
            }
            manager.createNotificationChannel(channel)
        }

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            ContextCompat.checkSelfPermission(this, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
        ) {
            return
        }

        val openIntent = Intent(this, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        val pi = PendingIntent.getActivity(
            this,
            draftId,
            openIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val dirLabel = if (isIncome) "Uang Masuk" else "Uang Keluar"
        val notif = NotificationCompat.Builder(this, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_launcher_foreground)
            .setContentTitle("Draf Transaksi: $dirLabel ${formatRupiah(amount)}")
            .setContentText("Dari $sourceName — ketuk untuk tinjau & simpan di Home.")
            .setContentIntent(pi)
            .setAutoCancel(true)
            .build()

        NotificationManagerCompat.from(this).notify(9000 + draftId, notif)
    }

    override fun onDestroy() {
        super.onDestroy()
        serviceScope.cancel()
    }

    companion object {
        private const val CHANNEL_ID = "lifeledger_tx_drafts"

        fun isNotificationAccessGranted(context: Context): Boolean {
            val enabled = android.provider.Settings.Secure.getString(
                context.contentResolver,
                "enabled_notification_listeners"
            ).orEmpty()
            return enabled.contains(context.packageName)
        }
    }
}
