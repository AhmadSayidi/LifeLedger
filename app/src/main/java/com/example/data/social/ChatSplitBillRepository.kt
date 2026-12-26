package com.example.data.social

import android.content.Context
import com.example.R
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.snapshots
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await

class ChatSplitBillRepository(private val db: FirebaseFirestore) {
    constructor(context: Context) : this(
        FirebaseFirestore.getInstance(
            context.applicationContext.getString(R.string.firestore_database_id)
        )
    )

    private val auth: FirebaseAuth
        get() = FirebaseAuth.getInstance()

    private fun requireUserId(): String =
        auth.currentUser?.uid?.takeIf { it.isNotBlank() }
            ?: throw IllegalStateException("Silakan masuk dengan Google terlebih dahulu.")

    private suspend fun ensureAuthenticatedUid(forceRefresh: Boolean = false): String {
        val user = auth.currentUser
            ?: throw IllegalStateException("Sesi login belum aktif. Silakan masuk dengan Google terlebih dahulu.")
        if (forceRefresh) {
            user.getIdToken(true).await()
        } else {
            runCatching { user.getIdToken(false).await() }
                .onFailure { user.getIdToken(true).await() }
        }
        return user.uid.takeIf { it.isNotBlank() }
            ?: throw IllegalStateException("Sesi login tidak valid. Silakan login ulang.")
    }

    private fun isPermissionDenied(error: Throwable): Boolean =
        generateSequence(error) { it.cause }
            .filterIsInstance<FirebaseFirestoreException>()
            .any { it.code == FirebaseFirestoreException.Code.PERMISSION_DENIED }

    fun observeMessages(chatId: String, uid: String): Flow<List<RemoteChatMessage>> = flow {
        if (chatId.isBlank() || uid.isBlank()) {
            emit(emptyList())
            return@flow
        }
        val activeUid = runCatching { ensureAuthenticatedUid(forceRefresh = false) }.getOrElse { err ->
            throw err
        }
        if (activeUid != uid) {
            throw IllegalStateException("Sesi login berubah. Silakan buka ulang chat.")
        }
        val path = "chats/$chatId/messages"
        emitAll(
            db.collection("chats")
                .document(chatId)
                .collection("messages")
                .whereArrayContains("participantUids", activeUid)
                .snapshots()
                .map { snapshot ->
                    snapshot.documents.mapNotNull { doc ->
                        parseChatMessage(doc)
                    }.sortedBy { it.createdAt?.toDate()?.time ?: Long.MAX_VALUE }
                }
                .catch { error ->
                    val fsError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (fsError == null && error is CancellationException) throw error
                    if (auth.currentUser?.uid == uid) {
                        handleFirestoreError(fsError ?: error, OperationType.LIST, path)
                    }
                    throw error
                }
        )
    }

    fun observeChatLastReadAt(chatId: String, friendUid: String): Flow<Long?> = flow {
        if (chatId.isBlank() || friendUid.isBlank()) {
            emit(null)
            return@flow
        }
        emitAll(
            db.collection("chats")
                .document(chatId)
                .snapshots()
                .map { snapshot ->
                    if (!snapshot.exists()) return@map null
                    val rawMap = snapshot.get("lastReadAt") as? Map<*, *>
                    val ts = rawMap?.get(friendUid) as? com.google.firebase.Timestamp
                    ts?.toDate()?.time
                }
                .catch { error ->
                    if (error is CancellationException) throw error
                    emit(null)
                }
        )
    }

    suspend fun markChatRead(chatId: String) {
        val uid = runCatching { ensureAuthenticatedUid(forceRefresh = false) }.getOrNull() ?: return
        if (chatId.isBlank()) return
        runCatching {
            db.collection("chats").document(chatId)
                .update("lastReadAt.$uid", FieldValue.serverTimestamp())
                .await()
        }
    }

    fun observeChatSummaries(uid: String): Flow<List<RemoteChatSummary>> = flow {
        if (uid.isBlank()) {
            emit(emptyList())
            return@flow
        }
        emitAll(
            db.collection("chats")
                .whereArrayContains("participantUids", uid)
                .snapshots()
                .map { snapshot ->
                    snapshot.documents.mapNotNull { doc ->
                        try {
                            val data = doc.getData(DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) ?: return@mapNotNull null
                            @Suppress("UNCHECKED_CAST")
                            val participants = (data["participantUids"] as? List<*>)?.mapNotNull { it as? String } ?: emptyList()
                            val updatedTs = data["updatedAt"] as? com.google.firebase.Timestamp
                            val rawReadMap = data["lastReadAt"] as? Map<*, *> ?: emptyMap<Any, Any>()
                            val readMap = rawReadMap.entries.mapNotNull { (k, v) ->
                                val key = k as? String ?: return@mapNotNull null
                                val ts = (v as? com.google.firebase.Timestamp)?.toDate()?.time ?: return@mapNotNull null
                                key to ts
                            }.toMap()
                            RemoteChatSummary(
                                chatId = doc.id,
                                participantUids = participants,
                                lastMessageText = data["lastMessageText"] as? String ?: "",
                                lastMessageType = data["lastMessageType"] as? String ?: SocialConstants.MSG_TEXT,
                                lastSenderUid = data["lastSenderUid"] as? String ?: "",
                                updatedAtMillis = updatedTs?.toDate()?.time ?: 0L,
                                lastReadAtByUser = readMap
                            )
                        } catch (_: Exception) {
                            null
                        }
                    }
                }
                .catch { error ->
                    if (error is CancellationException) throw error
                    emit(emptyList())
                }
        )
    }

    fun observeSplitBills(uid: String): Flow<List<RemoteSplitBill>> = flow {
        if (uid.isBlank()) {
            emit(emptyList())
            return@flow
        }
        val path = "splitBills"
        emitAll(
            db.collection("splitBills")
                .whereArrayContains("participantUids", uid)
                .snapshots()
                .map { snapshot ->
                    snapshot.documents.mapNotNull { doc ->
                        parseSplitBill(doc)
                    }.sortedByDescending { it.createdAt?.toDate()?.time ?: 0L }
                }
                .catch { error ->
                    val fsError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (fsError == null && error is CancellationException) throw error
                    if (auth.currentUser?.uid == uid) {
                        handleFirestoreError(fsError ?: error, OperationType.LIST, path)
                    }
                    throw error
                }
        )
    }

    suspend fun sendChatMessage(
        friendUid: String,
        senderName: String,
        messageType: String,
        text: String,
        moodLevel: Int? = null,
        moodLabel: String? = null,
        splitBillId: String? = null,
        splitBillTitle: String? = null,
        splitBillTotal: Long? = null,
        mediaUrl: String? = null,
        mediaPath: String? = null,
        mediaDurationMs: Long? = null,
        replyToMessageId: String? = null,
        replyToSenderName: String? = null,
        replyToText: String? = null,
        replyToType: String? = null,
        cardCategory: String? = null,
        cardTitle: String? = null,
        cardSubtitle: String? = null,
        cardMetric: String? = null,
        cardPayload: String? = null,
        cardHideAmount: Boolean = false,
        transferId: String? = null,
        transferAmount: Long? = null,
        transferStatus: String? = null,
        transferAccountId: Long? = null,
        transferAccountName: String? = null,
        transferReceiverUid: String? = null
    ): Result<String> {
        var path = "chats"
        return try {
            val uid = ensureAuthenticatedUid(forceRefresh = false)
            require(friendUid.isNotBlank() && friendUid != uid) { "Teman tujuan tidak valid." }
            val safeText = text.trim().take(500)
            val previewText = when (messageType) {
                SocialConstants.MSG_MOOD -> "Mood: ${moodLabel ?: "Harian"}"
                SocialConstants.MSG_SPLIT_BILL -> "Split Bill: ${splitBillTitle ?: safeText}"
                SocialConstants.MSG_TRANSFER -> {
                    val amt = transferAmount ?: 0L
                    "💸 Transfer ${com.example.core.util.formatRupiah(amt)}"
                }
                SocialConstants.MSG_IMAGE -> if (safeText.isNotBlank()) "📷 $safeText" else "📷 Foto"
                SocialConstants.MSG_VOICE -> "🎤 Voice Note (${SocialMediaHelper.formatDurationMmSs(mediaDurationMs ?: 0L)})"
                SocialConstants.MSG_STICKER -> {
                    if (CustomStickerStore.isCustomStickerText(safeText)) {
                        "Stiker Kustom"
                    } else {
                        val sticker = ChatStickerPack.findById(safeText)
                        if (sticker != null) "${sticker.emoji} Stiker: ${sticker.label}" else "Stiker"
                    }
                }
                SocialConstants.MSG_APP_CARD -> {
                    val title = cardTitle?.trim().orEmpty().ifBlank { safeText.ifBlank { "Kartu Momen" } }
                    val metric = cardMetric?.trim().orEmpty()
                    if (metric.isNotEmpty() && !cardHideAmount) "$title • $metric" else title
                }
                else -> safeText
            }.take(300)
            if ((messageType == SocialConstants.MSG_TEXT || messageType == SocialConstants.MSG_STICKER) && safeText.isEmpty()) {
                return Result.failure(IllegalArgumentException("Pesan tidak boleh kosong."))
            }

            val participants = listOf(uid, friendUid).sorted()
            val chatId = SocialConstants.buildChatId(uid, friendUid)
            val chatRef = db.collection("chats").document(chatId)
            val msgRef = chatRef.collection("messages").document()
            val msgPayload = hashMapOf<String, Any>(
                "senderUid" to uid,
                "senderName" to SocialUtils.sanitizeDisplayName(senderName),
                "participantUids" to participants,
                "messageType" to messageType,
                "text" to safeText,
                "reactions" to emptyMap<String, String>(),
                "createdAt" to FieldValue.serverTimestamp()
            )
            moodLevel?.let { msgPayload["moodLevel"] = it.coerceIn(1, 5).toLong() }
            moodLabel?.trim()?.take(40)?.takeIf { it.isNotEmpty() }?.let { msgPayload["moodLabel"] = it }
            splitBillId?.trim()?.take(128)?.takeIf { it.isNotEmpty() }?.let { msgPayload["splitBillId"] = it }
            splitBillTitle?.trim()?.take(100)?.takeIf { it.isNotEmpty() }?.let { msgPayload["splitBillTitle"] = it }
            splitBillTotal?.let { msgPayload["splitBillTotal"] = it.coerceIn(0L, 1_100_000_000L) }
            mediaUrl?.trim()?.take(900_000)?.takeIf { it.isNotEmpty() }?.let { msgPayload["mediaUrl"] = it }
            mediaPath?.trim()?.take(300)?.takeIf { it.isNotEmpty() }?.let { msgPayload["mediaPath"] = it }
            mediaDurationMs?.let { msgPayload["mediaDurationMs"] = it.coerceIn(0L, 60_000L) }
            replyToMessageId?.trim()?.take(128)?.takeIf { it.isNotEmpty() }?.let { msgPayload["replyToMessageId"] = it }
            replyToSenderName?.trim()?.take(60)?.takeIf { it.isNotEmpty() }?.let { msgPayload["replyToSenderName"] = it }
            replyToText?.trim()?.take(200)?.takeIf { it.isNotEmpty() }?.let { msgPayload["replyToText"] = it }
            replyToType?.trim()?.take(24)?.takeIf { it.isNotEmpty() }?.let { msgPayload["replyToType"] = it }
            cardCategory?.trim()?.take(24)?.takeIf { it.isNotEmpty() }?.let { msgPayload["cardCategory"] = it }
            cardTitle?.trim()?.take(100)?.takeIf { it.isNotEmpty() }?.let { msgPayload["cardTitle"] = it }
            cardSubtitle?.trim()?.take(240)?.takeIf { it.isNotEmpty() }?.let { msgPayload["cardSubtitle"] = it }
            cardMetric?.trim()?.take(80)?.takeIf { it.isNotEmpty() }?.let { msgPayload["cardMetric"] = it }
            cardPayload?.trim()?.take(16_000)?.takeIf { it.isNotEmpty() }?.let { msgPayload["cardPayload"] = it }
            if (messageType == SocialConstants.MSG_APP_CARD) {
                msgPayload["cardHideAmount"] = cardHideAmount
            }
            transferId?.trim()?.take(128)?.takeIf { it.isNotEmpty() }?.let { msgPayload["transferId"] = it }
            transferAmount?.let { msgPayload["transferAmount"] = it.coerceIn(0L, 10_000_000_000L) }
            transferStatus?.trim()?.take(24)?.takeIf { it.isNotEmpty() }?.let { msgPayload["transferStatus"] = it }
            transferAccountId?.let { msgPayload["transferAccountId"] = it }
            transferAccountName?.trim()?.take(60)?.takeIf { it.isNotEmpty() }?.let { msgPayload["transferAccountName"] = it }
            transferReceiverUid?.trim()?.take(128)?.takeIf { it.isNotEmpty() }?.let { msgPayload["transferReceiverUid"] = it }

            suspend fun writeChatAndMessage() {
                path = chatRef.path
                upsertChatRoomHeader(chatRef, participants, previewText, messageType, uid)
                path = msgRef.path
                msgRef.set(msgPayload).await()
            }

            try {
                writeChatAndMessage()
            } catch (e: Exception) {
                if (e is CancellationException) throw e
                if (isPermissionDenied(e)) {
                    // Refresh ID token once and retry
                    ensureAuthenticatedUid(forceRefresh = true)
                    writeChatAndMessage()
                } else {
                    throw e
                }
            }
            Result.success(msgRef.id)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    private suspend fun upsertChatRoomHeader(
        chatRef: com.google.firebase.firestore.DocumentReference,
        participants: List<String>,
        previewText: String,
        messageType: String,
        uid: String
    ) {
        val chatSnap = chatRef.get().await()
        if (chatSnap.exists()) {
            chatRef.update(
                mapOf(
                    "lastMessageText" to previewText,
                    "lastMessageType" to messageType,
                    "lastSenderUid" to uid,
                    "lastReadAt.$uid" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
        } else {
            chatRef.set(
                mapOf(
                    "participantUids" to participants,
                    "lastMessageText" to previewText,
                    "lastMessageType" to messageType,
                    "lastSenderUid" to uid,
                    "lastReadAt" to mapOf(uid to FieldValue.serverTimestamp()),
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
        }
    }

    suspend fun uploadAndSendChatImage(
        friendUid: String,
        senderName: String,
        jpegBytes: ByteArray,
        caption: String,
        onProgress: (Float) -> Unit
    ): Result<String> {
        auth.currentUser?.uid?.takeIf { it.isNotBlank() }
            ?: return Result.failure(IllegalStateException("Silakan masuk dengan Google terlebih dahulu."))
        if (jpegBytes.size > SocialMediaHelper.MAX_MEDIA_RAW_BYTES) {
            return Result.failure(IllegalArgumentException("Ukuran foto masih terlalu besar untuk disimpan di Firestore."))
        }
        onProgress(0.45f)
        val dataUri = SocialMediaHelper.encodeImageToDataUri(jpegBytes)
        if (dataUri.length > 880_000) {
            return Result.failure(IllegalArgumentException("Data foto melebihi batas aman dokumen Firestore."))
        }
        onProgress(0.75f)
        val result = sendChatMessage(
            friendUid = friendUid,
            senderName = senderName,
            messageType = SocialConstants.MSG_IMAGE,
            text = caption.take(240),
            mediaUrl = dataUri
        )
        if (result.isSuccess) onProgress(1f)
        return result
    }

    suspend fun uploadAndSendVoiceNote(
        friendUid: String,
        senderName: String,
        audioFile: File,
        durationMs: Long,
        onProgress: (Float) -> Unit
    ): Result<String> {
        auth.currentUser?.uid?.takeIf { it.isNotBlank() }
            ?: return Result.failure(IllegalStateException("Silakan masuk dengan Google terlebih dahulu."))
        val bytes = runCatching { audioFile.readBytes() }.getOrElse { return Result.failure(it) }
        if (bytes.size > SocialMediaHelper.MAX_MEDIA_RAW_BYTES) {
            return Result.failure(IllegalArgumentException("Voice note terlalu panjang (maks ${SocialMediaHelper.MAX_VOICE_DURATION_MS / 1000} detik)."))
        }
        onProgress(0.45f)
        val dataUri = SocialMediaHelper.encodeAudioToDataUri(bytes)
        if (dataUri.length > 880_000) {
            return Result.failure(IllegalArgumentException("Data voice note melebihi batas aman dokumen Firestore."))
        }
        onProgress(0.75f)
        val result = sendChatMessage(
            friendUid = friendUid,
            senderName = senderName,
            messageType = SocialConstants.MSG_VOICE,
            text = "",
            mediaUrl = dataUri,
            mediaDurationMs = durationMs.coerceIn(0L, SocialMediaHelper.MAX_VOICE_DURATION_MS)
        )
        if (result.isSuccess) onProgress(1f)
        return result
    }

    suspend fun toggleMessageReaction(
        friendUid: String,
        messageId: String,
        currentReactions: Map<String, String>,
        emoji: String
    ): Result<Unit> {
        return try {
            val uid = ensureAuthenticatedUid(forceRefresh = false)
            val chatId = SocialConstants.buildChatId(uid, friendUid)
            val path = "chats/$chatId/messages/$messageId"
            val next = currentReactions.toMutableMap()
            if (next[uid] == emoji) {
                next.remove(uid)
            } else {
                next[uid] = emoji
            }
            val msgRef = db.collection("chats")
                .document(chatId)
                .collection("messages")
                .document(messageId)
            try {
                msgRef.update("reactions", next).await()
            } catch (e: Exception) {
                if (e is CancellationException) throw e
                if (isPermissionDenied(e)) {
                    ensureAuthenticatedUid(forceRefresh = true)
                    msgRef.update("reactions", next).await()
                } else {
                    throw e
                }
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            val uid = auth.currentUser?.uid.orEmpty()
            val chatId = SocialConstants.buildChatId(uid, friendUid)
            handleFirestoreError(e, OperationType.UPDATE, "chats/$chatId/messages/$messageId")
            Result.failure(e)
        }
    }

    suspend fun editChatMessage(
        friendUid: String,
        messageId: String,
        newText: String,
        isLatestMessage: Boolean = false
    ): Result<Unit> {
        return try {
            val uid = ensureAuthenticatedUid(forceRefresh = false)
            val cleanText = newText.trim().take(500)
            if (cleanText.isEmpty()) {
                return Result.failure(IllegalArgumentException("Pesan tidak boleh kosong."))
            }
            val chatId = SocialConstants.buildChatId(uid, friendUid)
            val chatRef = db.collection("chats").document(chatId)
            val payload = mapOf(
                "text" to cleanText,
                "isEdited" to true,
                "editedAt" to FieldValue.serverTimestamp()
            )
            try {
                chatRef.collection("messages").document(messageId).update(payload).await()
            } catch (e: Exception) {
                if (e is CancellationException) throw e
                if (isPermissionDenied(e)) {
                    ensureAuthenticatedUid(forceRefresh = true)
                    chatRef.collection("messages").document(messageId).update(payload).await()
                } else {
                    throw e
                }
            }
            if (isLatestMessage) {
                runCatching {
                    chatRef.update(
                        mapOf(
                            "lastMessageText" to cleanText.take(300),
                            "lastMessageType" to SocialConstants.MSG_TEXT,
                            "lastSenderUid" to uid,
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    ).await()
                }
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            val uid = auth.currentUser?.uid.orEmpty()
            val chatId = SocialConstants.buildChatId(uid, friendUid)
            handleFirestoreError(e, OperationType.UPDATE, "chats/$chatId/messages/$messageId")
            Result.failure(e)
        }
    }

    suspend fun deleteChatMessage(
        friendUid: String,
        messageId: String,
        isLatestMessage: Boolean = false
    ): Result<Unit> {
        return try {
            val uid = ensureAuthenticatedUid(forceRefresh = false)
            val chatId = SocialConstants.buildChatId(uid, friendUid)
            val chatRef = db.collection("chats").document(chatId)
            val payload = mapOf(
                "text" to "",
                "isDeleted" to true,
                "deletedAt" to FieldValue.serverTimestamp(),
                "mediaUrl" to "",
                "mediaPath" to "",
                "mediaDurationMs" to 0L,
                "reactions" to emptyMap<String, String>()
            )
            try {
                chatRef.collection("messages").document(messageId).update(payload).await()
            } catch (e: Exception) {
                if (e is CancellationException) throw e
                if (isPermissionDenied(e)) {
                    ensureAuthenticatedUid(forceRefresh = true)
                    chatRef.collection("messages").document(messageId).update(payload).await()
                } else {
                    throw e
                }
            }
            if (isLatestMessage) {
                runCatching {
                    chatRef.update(
                        mapOf(
                            "lastMessageText" to "Pesan telah dihapus",
                            "lastMessageType" to SocialConstants.MSG_TEXT,
                            "lastSenderUid" to uid,
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    ).await()
                }
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            val uid = auth.currentUser?.uid.orEmpty()
            val chatId = SocialConstants.buildChatId(uid, friendUid)
            handleFirestoreError(e, OperationType.UPDATE, "chats/$chatId/messages/$messageId")
            Result.failure(e)
        }
    }

    // --- Private Close-Friends Daily Moments / Stories (auto-expire after 24h) ---
    fun observeDailyMoments(uid: String): Flow<List<RemoteDailyMoment>> = flow {
        if (uid.isBlank()) {
            emit(emptyList())
            return@flow
        }
        val path = "daily_moments"
        emitAll(
            db.collection("daily_moments")
                .whereArrayContains("visibleToUids", uid)
                .snapshots()
                .map { snapshot ->
                    val cutoff = System.currentTimeMillis() - SocialConstants.STORY_TTL_MS
                    snapshot.documents.mapNotNull { doc -> parseDailyMoment(doc) }
                        .filter { moment ->
                            val createdMs = moment.createdAt?.toDate()?.time
                            createdMs == null || createdMs >= cutoff
                        }
                        .sortedByDescending { it.createdAt?.toDate()?.time ?: 0L }
                }
                .catch { error ->
                    val fsError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (fsError == null && error is CancellationException) throw error
                    if (auth.currentUser?.uid == uid) {
                        handleFirestoreError(fsError ?: error, OperationType.LIST, path)
                    }
                    emit(emptyList())
                }
        )
    }

    suspend fun uploadAndCreateDailyMoment(
        authorName: String,
        authorFriendCode: String,
        acceptedFriendUids: Set<String>,
        jpegBytes: ByteArray,
        caption: String,
        onProgress: (Float) -> Unit
    ): Result<RemoteDailyMoment> {
        var docPath = "daily_moments"
        return try {
            val uid = requireUserId()
            if (jpegBytes.size > SocialMediaHelper.MAX_MEDIA_RAW_BYTES) {
                return Result.failure(IllegalArgumentException("Ukuran foto momen masih terlalu besar untuk Firestore."))
            }
            onProgress(0.42f)
            val dataUri = SocialMediaHelper.encodeImageToDataUri(jpegBytes)
            if (dataUri.length > 880_000) {
                return Result.failure(IllegalArgumentException("Data foto momen melebihi batas aman dokumen Firestore."))
            }
            onProgress(0.75f)
            val dayKey = SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date())
            val visible = (acceptedFriendUids + uid).distinct().take(50)
            val docRef = db.collection("daily_moments").document()
            val momentId = docRef.id
            docPath = docRef.path

            val safeName = SocialUtils.sanitizeDisplayName(authorName)
            val cleanCaption = caption.trim().take(200)
            val payload = hashMapOf<String, Any>(
                "authorUid" to uid,
                "authorName" to safeName,
                "authorFriendCode" to authorFriendCode.take(20),
                "imageUrl" to dataUri,
                "caption" to cleanCaption,
                "dayKey" to dayKey,
                "visibleToUids" to visible,
                "reactions" to emptyMap<String, String>(),
                "createdAt" to FieldValue.serverTimestamp()
            )
            docRef.set(payload).await()
            onProgress(1f)
            Result.success(
                RemoteDailyMoment(
                    momentId = momentId,
                    authorUid = uid,
                    authorName = safeName,
                    authorFriendCode = authorFriendCode,
                    imageUrl = dataUri,
                    caption = cleanCaption,
                    dayKey = dayKey,
                    visibleToUids = visible
                )
            )
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, docPath)
            Result.failure(e)
        }
    }

    suspend fun postAppCardDailyMoment(
        authorName: String,
        authorFriendCode: String,
        acceptedFriendUids: Set<String>,
        card: ShareableAppCard,
        caption: String = ""
    ): Result<RemoteDailyMoment> {
        var docPath = "daily_moments"
        return try {
            val uid = ensureAuthenticatedUid(forceRefresh = false)
            val dayKey = SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date())
            val visible = (acceptedFriendUids + uid).distinct().take(50)
            val docRef = db.collection("daily_moments").document()
            val momentId = docRef.id
            docPath = docRef.path

            val safeName = SocialUtils.sanitizeDisplayName(authorName)
            val cleanTitle = card.title.trim().take(100)
            val cleanSubtitle = card.subtitle.trim().take(240)
            val cleanMetric = if (card.hideAmount) "" else card.metricText.trim().take(80)
            val cleanPayload = card.payload.trim().take(16_000)
            val cleanCaption = caption.trim().take(200)
            val payload = hashMapOf<String, Any>(
                "authorUid" to uid,
                "authorName" to safeName,
                "authorFriendCode" to authorFriendCode.take(20),
                "imageUrl" to "",
                "caption" to cleanCaption,
                "dayKey" to dayKey,
                "visibleToUids" to visible,
                "reactions" to emptyMap<String, String>(),
                "statusType" to SocialConstants.STATUS_APP_CARD,
                "cardCategory" to card.category.trim().take(24),
                "cardTitle" to cleanTitle,
                "cardSubtitle" to cleanSubtitle,
                "cardMetric" to cleanMetric,
                "cardPayload" to cleanPayload,
                "cardHideAmount" to card.hideAmount,
                "createdAt" to FieldValue.serverTimestamp()
            )
            try {
                docRef.set(payload).await()
            } catch (e: Exception) {
                if (e is CancellationException) throw e
                if (isPermissionDenied(e)) {
                    ensureAuthenticatedUid(forceRefresh = true)
                    docRef.set(payload).await()
                } else {
                    throw e
                }
            }
            Result.success(
                RemoteDailyMoment(
                    momentId = momentId,
                    authorUid = uid,
                    authorName = safeName,
                    authorFriendCode = authorFriendCode,
                    imageUrl = "",
                    caption = cleanCaption,
                    dayKey = dayKey,
                    visibleToUids = visible,
                    statusType = SocialConstants.STATUS_APP_CARD,
                    cardCategory = card.category,
                    cardTitle = cleanTitle,
                    cardSubtitle = cleanSubtitle,
                    cardMetric = cleanMetric,
                    cardPayload = cleanPayload,
                    cardHideAmount = card.hideAmount
                )
            )
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, docPath)
            Result.failure(e)
        }
    }

    suspend fun toggleMomentReaction(
        momentId: String,
        currentReactions: Map<String, String>,
        emoji: String
    ): Result<Unit> {
        val uid = auth.currentUser?.uid?.takeIf { it.isNotBlank() }
            ?: return Result.failure(IllegalStateException("Silakan masuk terlebih dahulu."))
        val path = "daily_moments/$momentId"
        return try {
            val next = currentReactions.toMutableMap()
            if (next[uid] == emoji) next.remove(uid) else next[uid] = emoji
            db.collection("daily_moments").document(momentId)
                .update("reactions", next)
                .await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun markDailyMomentViewed(momentId: String): Result<Unit> {
        val uid = auth.currentUser?.uid?.takeIf { it.isNotBlank() }
            ?: return Result.success(Unit)
        if (momentId.isBlank()) return Result.success(Unit)
        return try {
            db.collection("daily_moments").document(momentId)
                .update("viewedByUids", FieldValue.arrayUnion(uid))
                .await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            Result.success(Unit)
        }
    }

    suspend fun deleteDailyMoment(momentId: String, @Suppress("UNUSED_PARAMETER") mediaPath: String? = null): Result<Unit> {
        val path = "daily_moments/$momentId"
        return try {
            requireUserId()
            db.collection("daily_moments").document(momentId).delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    suspend fun createSplitBill(
        creatorName: String,
        title: String,
        subtotalAmount: Long,
        taxOrFeeAmount: Long,
        splitMethod: String,
        participantsWithShares: Map<String, Pair<String, Long>>, // uid -> (name, shareAmount)
        originFriendUid: String? = null
    ): Result<RemoteSplitBill> {
        var path = "splitBills"
        return try {
            val uid = requireUserId()
            val cleanTitle = title.trim().take(100)
            require(cleanTitle.isNotEmpty()) { "Judul patungan tidak boleh kosong." }
            require(subtotalAmount in 1L..1_000_000_000L) { "Nominal tagihan harus valid." }
            require(taxOrFeeAmount in 0L..100_000_000L) { "Pajak/ongkir tidak valid." }
            val totalAmount = subtotalAmount + taxOrFeeAmount
            require(participantsWithShares.size in 2..20) { "Pilih minimal 1 teman untuk patungan." }
            require(uid in participantsWithShares.keys) { "Pembuat harus termasuk dalam patungan." }
            val sumShares = participantsWithShares.values.sumOf { it.second }
            require(sumShares == totalAmount) { "Jumlah pembagian harus sama dengan total tagihan." }

            val safeCreatorName = SocialUtils.sanitizeDisplayName(creatorName)
            val participantUids = participantsWithShares.keys.toList()
            val shares = participantsWithShares.mapValues { it.value.second }
            val participantNames = participantsWithShares.mapValues { SocialUtils.sanitizeDisplayName(it.value.first) }
            val participantStatuses = participantUids.associateWith { pUid ->
                if (pUid == uid) SocialConstants.STATUS_PAID else SocialConstants.STATUS_UNPAID
            }
            val chatId = originFriendUid?.takeIf { it.isNotBlank() && it != uid }
                ?.let { SocialConstants.buildChatId(uid, it) }

            val docRef = db.collection("splitBills").document()
            path = docRef.path
            val payload = mapOf<String, Any?>(
                "creatorUid" to uid,
                "creatorName" to safeCreatorName,
                "title" to cleanTitle,
                "subtotalAmount" to subtotalAmount,
                "taxOrFeeAmount" to taxOrFeeAmount,
                "totalAmount" to totalAmount,
                "splitMethod" to if (splitMethod == SocialConstants.SPLIT_CUSTOM) SocialConstants.SPLIT_CUSTOM else SocialConstants.SPLIT_EVEN,
                "participantUids" to participantUids,
                "shares" to shares,
                "participantNames" to participantNames,
                "participantStatuses" to participantStatuses,
                "overallStatus" to SocialConstants.BILL_OPEN,
                "chatId" to chatId,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            ).filterValues { it != null }

            docRef.set(payload).await()

            val createdBill = RemoteSplitBill(
                billId = docRef.id,
                creatorUid = uid,
                creatorName = safeCreatorName,
                title = cleanTitle,
                subtotalAmount = subtotalAmount,
                taxOrFeeAmount = taxOrFeeAmount,
                totalAmount = totalAmount,
                splitMethod = splitMethod,
                participantUids = participantUids,
                shares = shares,
                participantNames = participantNames,
                participantStatuses = participantStatuses,
                overallStatus = SocialConstants.BILL_OPEN,
                chatId = chatId
            )

            // Also drop a Split Bill card into each friend's 1-on-1 chat (best-effort)
            participantUids.filter { it != uid }.forEach { friendUid ->
                sendChatMessage(
                    friendUid = friendUid,
                    senderName = safeCreatorName,
                    messageType = SocialConstants.MSG_SPLIT_BILL,
                    text = "Patungan: $cleanTitle (bagianmu ${shares[friendUid] ?: 0L})",
                    splitBillId = docRef.id,
                    splitBillTitle = cleanTitle,
                    splitBillTotal = totalAmount
                )
            }

            Result.success(createdBill)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun markSplitBillWaitingConfirmation(bill: RemoteSplitBill): Result<Unit> {
        var path = "splitBills/${bill.billId}"
        return try {
            val uid = requireUserId()
            require(bill.billId.isNotBlank()) { "ID tagihan tidak valid." }
            require(uid in bill.participantUids && uid != bill.creatorUid) {
                "Hanya partisipan teman yang dapat menandai sudah bayar."
            }
            val updatedStatuses = bill.participantStatuses.toMutableMap().apply {
                put(uid, SocialConstants.STATUS_WAITING)
            }
            val docRef = db.collection("splitBills").document(bill.billId)
            path = docRef.path
            docRef.update(
                mapOf(
                    "participantStatuses" to updatedStatuses,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun confirmSplitBillParticipantPaid(
        bill: RemoteSplitBill,
        targetParticipantUid: String
    ): Result<Boolean> {
        var path = "splitBills/${bill.billId}"
        return try {
            val uid = requireUserId()
            require(bill.creatorUid == uid) { "Hanya pembuat tagihan yang dapat mengonfirmasi lunas." }
            val updatedStatuses = bill.participantStatuses.toMutableMap().apply {
                put(targetParticipantUid, SocialConstants.STATUS_PAID)
            }
            val allPaid = bill.participantUids.all { updatedStatuses[it] == SocialConstants.STATUS_PAID }
            val newOverall = if (allPaid) SocialConstants.BILL_SETTLED else SocialConstants.BILL_OPEN

            val docRef = db.collection("splitBills").document(bill.billId)
            path = docRef.path
            docRef.update(
                mapOf(
                    "participantStatuses" to updatedStatuses,
                    "overallStatus" to newOverall,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(allPaid)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun deleteSplitBill(billId: String): Result<Unit> {
        val cleanId = billId.trim()
        val path = "splitBills/$cleanId"
        return try {
            val uid = requireUserId()
            require(cleanId.isNotEmpty()) { "ID Split Bill tidak valid." }
            val docRef = db.collection("splitBills").document(cleanId)
            val snap = docRef.get().await()
            if (!snap.exists()) {
                return Result.success(Unit)
            }
            val creatorUid = snap.getString("creatorUid").orEmpty()
            require(creatorUid == uid) {
                "Hanya pembuat Split Bill yang dapat menghapus tagihan ini."
            }
            docRef.delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    // --- Synced Friend Transfers (Pengeluaran A / Pemasukan B recorded automatically) ---
    fun observeFriendTransfers(uid: String): Flow<List<RemoteFriendTransfer>> = flow {
        if (uid.isBlank()) {
            emit(emptyList())
            return@flow
        }
        emitAll(
            db.collection("friend_transfers")
                .whereArrayContains("participantUids", uid)
                .snapshots()
                .map { snapshot ->
                    snapshot.documents.mapNotNull { doc -> parseFriendTransfer(doc) }
                        .sortedByDescending { it.createdAt?.toDate()?.time ?: 0L }
                }
                .catch { error ->
                    if (error is CancellationException) throw error
                    emit(emptyList())
                }
        )
    }

    suspend fun sendFriendTransfer(
        friendUid: String,
        friendName: String,
        senderName: String,
        amount: Long,
        note: String,
        senderAccountId: Long?,
        senderAccountName: String
    ): Result<RemoteFriendTransfer> {
        var docPath = "friend_transfers"
        return try {
            val uid = ensureAuthenticatedUid(forceRefresh = false)
            require(friendUid.isNotBlank() && friendUid != uid) { "Teman tujuan tidak valid." }
            require(amount in 1L..10_000_000_000L) { "Nominal transfer harus lebih dari Rp0." }

            val participants = listOf(uid, friendUid).sorted()
            val chatId = SocialConstants.buildChatId(uid, friendUid)
            val safeSenderName = SocialUtils.sanitizeDisplayName(senderName)
            val safeFriendName = SocialUtils.sanitizeDisplayName(friendName)
            val cleanNote = note.trim().take(200)
            val cleanAccName = senderAccountName.trim().take(60)

            val transferRef = db.collection("friend_transfers").document()
            val msgRef = db.collection("chats").document(chatId).collection("messages").document()
            docPath = transferRef.path

            val chatPreview = "💸 Transfer ${com.example.core.util.formatRupiah(amount)}"
                .plus(if (cleanNote.isNotBlank()) " • $cleanNote" else "")
                .take(300)

            val transferPayload = hashMapOf<String, Any>(
                "chatId" to chatId,
                "messageId" to msgRef.id,
                "senderUid" to uid,
                "senderName" to safeSenderName,
                "receiverUid" to friendUid,
                "receiverName" to safeFriendName,
                "participantUids" to participants,
                "amount" to amount,
                "note" to cleanNote,
                "senderAccountName" to cleanAccName,
                "status" to SocialConstants.TRANSFER_PENDING,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            senderAccountId?.let { transferPayload["senderAccountId"] = it }

            val msgPayload = hashMapOf<String, Any>(
                "senderUid" to uid,
                "senderName" to safeSenderName,
                "participantUids" to participants,
                "messageType" to SocialConstants.MSG_TRANSFER,
                "text" to cleanNote,
                "reactions" to emptyMap<String, String>(),
                "transferId" to transferRef.id,
                "transferAmount" to amount,
                "transferStatus" to SocialConstants.TRANSFER_PENDING,
                "transferAccountName" to cleanAccName,
                "transferReceiverUid" to friendUid,
                "createdAt" to FieldValue.serverTimestamp()
            )
            senderAccountId?.let { msgPayload["transferAccountId"] = it }

            suspend fun writeAll() {
                transferRef.set(transferPayload).await()
                upsertChatRoomHeader(
                    chatRef = db.collection("chats").document(chatId),
                    participants = participants,
                    previewText = chatPreview,
                    messageType = SocialConstants.MSG_TRANSFER,
                    uid = uid
                )
                msgRef.set(msgPayload).await()
            }

            try {
                writeAll()
            } catch (e: Exception) {
                if (e is CancellationException) throw e
                if (isPermissionDenied(e)) {
                    ensureAuthenticatedUid(forceRefresh = true)
                    writeAll()
                } else {
                    throw e
                }
            }

            Result.success(
                RemoteFriendTransfer(
                    transferId = transferRef.id,
                    chatId = chatId,
                    messageId = msgRef.id,
                    senderUid = uid,
                    senderName = safeSenderName,
                    receiverUid = friendUid,
                    receiverName = safeFriendName,
                    participantUids = participants,
                    amount = amount,
                    note = cleanNote,
                    senderAccountId = senderAccountId,
                    senderAccountName = cleanAccName,
                    status = SocialConstants.TRANSFER_PENDING
                )
            )
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun respondToFriendTransfer(
        transferId: String,
        chatId: String,
        messageId: String,
        accept: Boolean
    ): Result<String> {
        val nextStatus = if (accept) SocialConstants.TRANSFER_ACCEPTED else SocialConstants.TRANSFER_DECLINED
        val path = "friend_transfers/$transferId"
        return try {
            val uid = ensureAuthenticatedUid(forceRefresh = false)
            suspend fun updateAll() {
                if (transferId.isNotBlank()) {
                    db.collection("friend_transfers").document(transferId).update(
                        mapOf(
                            "status" to nextStatus,
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    ).await()
                }
                if (chatId.isNotBlank() && messageId.isNotBlank()) {
                    db.collection("chats").document(chatId)
                        .collection("messages").document(messageId)
                        .update(
                            mapOf(
                                "transferStatus" to nextStatus,
                                "transferRespondedByUid" to uid,
                                "transferAcceptedAt" to FieldValue.serverTimestamp()
                            )
                        ).await()
                }
            }
            try {
                updateAll()
            } catch (e: Exception) {
                if (e is CancellationException) throw e
                if (isPermissionDenied(e)) {
                    ensureAuthenticatedUid(forceRefresh = true)
                    updateAll()
                } else {
                    throw e
                }
            }
            Result.success(nextStatus)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    private fun parseChatMessage(doc: DocumentSnapshot): RemoteChatMessage? {
        return try {
            val data = doc.getData(DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) ?: return null
            @Suppress("UNCHECKED_CAST")
            val participants = (data["participantUids"] as? List<*>)?.mapNotNull { it as? String } ?: emptyList()
            val rawReactions = data["reactions"] as? Map<*, *> ?: emptyMap<Any, Any>()
            val reactions = rawReactions.entries.mapNotNull { (k, v) ->
                val key = k as? String ?: return@mapNotNull null
                val emoji = v as? String ?: return@mapNotNull null
                key to emoji
            }.toMap()
            RemoteChatMessage(
                messageId = doc.id,
                senderUid = data["senderUid"] as? String ?: "",
                senderName = data["senderName"] as? String ?: "",
                participantUids = participants,
                messageType = data["messageType"] as? String ?: SocialConstants.MSG_TEXT,
                text = data["text"] as? String ?: "",
                moodLevel = (data["moodLevel"] as? Number)?.toLong(),
                moodLabel = data["moodLabel"] as? String,
                splitBillId = data["splitBillId"] as? String,
                splitBillTitle = data["splitBillTitle"] as? String,
                splitBillTotal = (data["splitBillTotal"] as? Number)?.toLong(),
                mediaUrl = data["mediaUrl"] as? String,
                mediaPath = data["mediaPath"] as? String,
                mediaDurationMs = (data["mediaDurationMs"] as? Number)?.toLong(),
                reactions = reactions,
                isEdited = data["isEdited"] as? Boolean ?: false,
                editedAt = data["editedAt"] as? com.google.firebase.Timestamp,
                isDeleted = data["isDeleted"] as? Boolean ?: false,
                deletedAt = data["deletedAt"] as? com.google.firebase.Timestamp,
                replyToMessageId = data["replyToMessageId"] as? String,
                replyToSenderName = data["replyToSenderName"] as? String,
                replyToText = data["replyToText"] as? String,
                replyToType = data["replyToType"] as? String,
                cardCategory = data["cardCategory"] as? String,
                cardTitle = data["cardTitle"] as? String,
                cardSubtitle = data["cardSubtitle"] as? String,
                cardMetric = data["cardMetric"] as? String,
                cardPayload = data["cardPayload"] as? String,
                cardHideAmount = data["cardHideAmount"] as? Boolean ?: false,
                transferId = data["transferId"] as? String,
                transferAmount = (data["transferAmount"] as? Number)?.toLong(),
                transferStatus = data["transferStatus"] as? String,
                transferAccountId = (data["transferAccountId"] as? Number)?.toLong(),
                transferAccountName = data["transferAccountName"] as? String,
                transferReceiverUid = data["transferReceiverUid"] as? String,
                createdAt = data["createdAt"] as? com.google.firebase.Timestamp
            )
        } catch (_: Exception) {
            null
        }
    }

    private fun parseDailyMoment(doc: DocumentSnapshot): RemoteDailyMoment? {
        return try {
            val data = doc.getData(DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) ?: return null
            val visible = (data["visibleToUids"] as? List<*>)?.mapNotNull { it as? String } ?: emptyList()
            val viewedBy = (data["viewedByUids"] as? List<*>)?.mapNotNull { it as? String } ?: emptyList()
            val rawReactions = data["reactions"] as? Map<*, *> ?: emptyMap<Any, Any>()
            val reactions = rawReactions.entries.mapNotNull { (k, v) ->
                val key = k as? String ?: return@mapNotNull null
                val emoji = v as? String ?: return@mapNotNull null
                key to emoji
            }.toMap()
            RemoteDailyMoment(
                momentId = doc.id,
                authorUid = data["authorUid"] as? String ?: "",
                authorName = data["authorName"] as? String ?: "",
                authorFriendCode = data["authorFriendCode"] as? String ?: "",
                imageUrl = data["imageUrl"] as? String ?: "",
                mediaPath = data["mediaPath"] as? String,
                caption = data["caption"] as? String ?: "",
                dayKey = data["dayKey"] as? String ?: "",
                visibleToUids = visible,
                viewedByUids = viewedBy,
                reactions = reactions,
                statusType = data["statusType"] as? String ?: SocialConstants.STATUS_PHOTO,
                cardCategory = data["cardCategory"] as? String,
                cardTitle = data["cardTitle"] as? String,
                cardSubtitle = data["cardSubtitle"] as? String,
                cardMetric = data["cardMetric"] as? String,
                cardPayload = data["cardPayload"] as? String,
                cardHideAmount = data["cardHideAmount"] as? Boolean ?: false,
                createdAt = data["createdAt"] as? com.google.firebase.Timestamp
            )
        } catch (_: Exception) {
            null
        }
    }

    private fun parseFriendTransfer(doc: DocumentSnapshot): RemoteFriendTransfer? {
        return try {
            val data = doc.getData(DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) ?: return null
            val participants = (data["participantUids"] as? List<*>)?.mapNotNull { it as? String } ?: emptyList()
            RemoteFriendTransfer(
                transferId = doc.id,
                chatId = data["chatId"] as? String ?: "",
                messageId = data["messageId"] as? String ?: "",
                senderUid = data["senderUid"] as? String ?: "",
                senderName = data["senderName"] as? String ?: "",
                receiverUid = data["receiverUid"] as? String ?: "",
                receiverName = data["receiverName"] as? String ?: "",
                participantUids = participants,
                amount = (data["amount"] as? Number)?.toLong() ?: 0L,
                note = data["note"] as? String ?: "",
                senderAccountId = (data["senderAccountId"] as? Number)?.toLong(),
                senderAccountName = data["senderAccountName"] as? String ?: "",
                status = data["status"] as? String ?: SocialConstants.TRANSFER_PENDING,
                createdAt = data["createdAt"] as? com.google.firebase.Timestamp,
                updatedAt = data["updatedAt"] as? com.google.firebase.Timestamp
            )
        } catch (_: Exception) {
            null
        }
    }

    private fun parseSplitBill(doc: DocumentSnapshot): RemoteSplitBill? {
        return try {
            val data = doc.getData(DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) ?: return null
            val participants = (data["participantUids"] as? List<*>)?.mapNotNull { it as? String } ?: emptyList()
            val rawShares = data["shares"] as? Map<*, *> ?: emptyMap<Any, Any>()
            val shares = rawShares.entries.mapNotNull { (k, v) ->
                val key = k as? String ?: return@mapNotNull null
                val amount = (v as? Number)?.toLong() ?: 0L
                key to amount
            }.toMap()
            val rawNames = data["participantNames"] as? Map<*, *> ?: emptyMap<Any, Any>()
            val names = rawNames.entries.mapNotNull { (k, v) ->
                val key = k as? String ?: return@mapNotNull null
                val name = v as? String ?: return@mapNotNull null
                key to name
            }.toMap()
            val rawStatuses = data["participantStatuses"] as? Map<*, *> ?: emptyMap<Any, Any>()
            val statuses = rawStatuses.entries.mapNotNull { (k, v) ->
                val key = k as? String ?: return@mapNotNull null
                val st = v as? String ?: SocialConstants.STATUS_UNPAID
                key to st
            }.toMap()

            RemoteSplitBill(
                billId = doc.id,
                creatorUid = data["creatorUid"] as? String ?: "",
                creatorName = data["creatorName"] as? String ?: "",
                title = data["title"] as? String ?: "",
                subtotalAmount = (data["subtotalAmount"] as? Number)?.toLong() ?: 0L,
                taxOrFeeAmount = (data["taxOrFeeAmount"] as? Number)?.toLong() ?: 0L,
                totalAmount = (data["totalAmount"] as? Number)?.toLong() ?: 0L,
                splitMethod = data["splitMethod"] as? String ?: SocialConstants.SPLIT_EVEN,
                participantUids = participants,
                shares = shares,
                participantNames = names,
                participantStatuses = statuses,
                overallStatus = data["overallStatus"] as? String ?: SocialConstants.BILL_OPEN,
                chatId = data["chatId"] as? String,
                createdAt = data["createdAt"] as? com.google.firebase.Timestamp,
                updatedAt = data["updatedAt"] as? com.google.firebase.Timestamp
            )
        } catch (_: Exception) {
            null
        }
    }
}
