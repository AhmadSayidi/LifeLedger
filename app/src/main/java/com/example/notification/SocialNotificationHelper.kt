package com.example.notification

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import com.example.MainActivity
import com.example.R

object SocialNotificationHelper {
    const val CHANNEL_SOCIAL_CHAT = "lifeledger_social_chat"
    const val CHANNEL_SOCIAL_NAME = "Chat & Permintaan Teman"
    const val ROUTE_CHAT = "CHAT"
    const val ROUTE_FRIEND_REQUESTS = "FRIEND_REQUESTS"

    private const val PREFS_NAME = "lifeledger_fcm_prefs"
    private const val KEY_FCM_TOKEN = "fcm_token"

    fun ensureChannel(context: Context) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager
                ?: return
            val existing = manager.getNotificationChannel(CHANNEL_SOCIAL_CHAT)
            if (existing == null) {
                val channel = NotificationChannel(
                    CHANNEL_SOCIAL_CHAT,
                    CHANNEL_SOCIAL_NAME,
                    NotificationManager.IMPORTANCE_HIGH
                ).apply {
                    description = "Notifikasi pesan chat teman baru dan permintaan pertemanan"
                    enableVibration(true)
                }
                manager.createNotificationChannel(channel)
            }
        }
    }

    fun saveCachedToken(context: Context, token: String) {
        context.applicationContext
            .getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .putString(KEY_FCM_TOKEN, token)
            .apply()
    }

    fun getCachedToken(context: Context): String? =
        context.applicationContext
            .getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .getString(KEY_FCM_TOKEN, null)
            ?.takeIf { it.isNotBlank() }

    fun canPostNotifications(context: Context): Boolean {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) return true
        return ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.POST_NOTIFICATIONS
        ) == PackageManager.PERMISSION_GRANTED
    }

    fun showChatNotification(
        context: Context,
        friendUid: String,
        senderName: String,
        messageText: String
    ) {
        if (!canPostNotifications(context)) return
        ensureChannel(context)
        val openIntent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
            putExtra(MainActivity.EXTRA_OPEN_SOCIAL_ROUTE, ROUTE_CHAT)
            putExtra(MainActivity.EXTRA_FRIEND_UID, friendUid)
            putExtra(MainActivity.EXTRA_FRIEND_NAME, senderName)
        }
        val reqCode = (friendUid.hashCode() and 0x7FFF) + 4100
        val pendingIntent = PendingIntent.getActivity(
            context,
            reqCode,
            openIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val notification = NotificationCompat.Builder(context, CHANNEL_SOCIAL_CHAT)
            .setSmallIcon(R.drawable.ic_launcher_foreground)
            .setColor(ContextCompat.getColor(context, R.color.sage_primary))
            .setContentTitle(senderName.ifBlank { "Pesan Baru" })
            .setContentText(messageText.ifBlank { "Mengirim pesan baru di LifeLedger." })
            .setStyle(NotificationCompat.BigTextStyle().bigText(messageText.ifBlank { "Mengirim pesan baru di LifeLedger." }))
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setCategory(NotificationCompat.CATEGORY_MESSAGE)
            .setAutoCancel(true)
            .setContentIntent(pendingIntent)
            .build()

        runCatching {
            NotificationManagerCompat.from(context).notify(reqCode, notification)
        }
    }

    fun showFriendRequestNotification(
        context: Context,
        requestId: String,
        senderName: String,
        bodyText: String
    ) {
        if (!canPostNotifications(context)) return
        ensureChannel(context)
        val openIntent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
            putExtra(MainActivity.EXTRA_OPEN_SOCIAL_ROUTE, ROUTE_FRIEND_REQUESTS)
        }
        val reqCode = (requestId.hashCode() and 0x7FFF) + 5200
        val pendingIntent = PendingIntent.getActivity(
            context,
            reqCode,
            openIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val displayBody = bodyText.ifBlank { "$senderName ingin berteman denganmu di LifeLedger." }
        val notification = NotificationCompat.Builder(context, CHANNEL_SOCIAL_CHAT)
            .setSmallIcon(R.drawable.ic_launcher_foreground)
            .setColor(ContextCompat.getColor(context, R.color.sage_primary))
            .setContentTitle("Permintaan Pertemanan Baru")
            .setContentText(displayBody)
            .setStyle(NotificationCompat.BigTextStyle().bigText(displayBody))
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setCategory(NotificationCompat.CATEGORY_SOCIAL)
            .setAutoCancel(true)
            .setContentIntent(pendingIntent)
            .build()

        runCatching {
            NotificationManagerCompat.from(context).notify(reqCode, notification)
        }
    }
}
