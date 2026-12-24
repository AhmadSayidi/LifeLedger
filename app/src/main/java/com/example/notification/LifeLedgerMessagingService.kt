package com.example.notification

import com.example.R
import com.google.firebase.Firebase
import com.google.firebase.auth.auth
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.messaging.FirebaseMessagingService
import com.google.firebase.messaging.RemoteMessage
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import kotlinx.coroutines.tasks.await

class LifeLedgerMessagingService : FirebaseMessagingService() {
    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    override fun onNewToken(token: String) {
        super.onNewToken(token)
        SocialNotificationHelper.saveCachedToken(applicationContext, token)
        val uid = runCatching { Firebase.auth.currentUser?.uid }.getOrNull().orEmpty()
        if (uid.isBlank()) return

        serviceScope.launch {
            runCatching {
                val dbId = applicationContext.getString(R.string.firestore_database_id)
                val db = FirebaseFirestore.getInstance(dbId)
                db.collection("users")
                    .document(uid)
                    .update(
                        mapOf(
                            "fcmToken" to token,
                            "fcmTokenUpdatedAt" to FieldValue.serverTimestamp(),
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    )
                    .await()
            }
        }
    }

    override fun onMessageReceived(message: RemoteMessage) {
        super.onMessageReceived(message)
        val data = message.data
        val type = data["type"].orEmpty().uppercase()
        val notifTitle = message.notification?.title.orEmpty()
        val notifBody = message.notification?.body.orEmpty()

        when (type) {
            "CHAT" -> {
                val friendUid = data["friendUid"].orEmpty()
                val senderName = data["senderName"].orEmpty().ifBlank { notifTitle.ifBlank { "Pesan Baru" } }
                val body = data["body"].orEmpty().ifBlank { notifBody.ifBlank { "Mengirim pesan baru." } }
                SocialNotificationHelper.showChatNotification(
                    context = applicationContext,
                    friendUid = friendUid,
                    senderName = senderName,
                    messageText = body
                )
            }
            "FRIEND_REQUEST" -> {
                val reqId = data["requestId"].orEmpty().ifBlank { "req_${System.currentTimeMillis()}" }
                val senderName = data["senderName"].orEmpty().ifBlank { notifTitle.ifBlank { "Teman Baru" } }
                val body = data["body"].orEmpty().ifBlank { notifBody }
                SocialNotificationHelper.showFriendRequestNotification(
                    context = applicationContext,
                    requestId = reqId,
                    senderName = senderName,
                    bodyText = body
                )
            }
            else -> {
                if (notifTitle.isNotBlank() || notifBody.isNotBlank()) {
                    SocialNotificationHelper.showChatNotification(
                        context = applicationContext,
                        friendUid = data["friendUid"].orEmpty(),
                        senderName = notifTitle.ifBlank { "LifeLedger" },
                        messageText = notifBody
                    )
                }
            }
        }
    }
}
