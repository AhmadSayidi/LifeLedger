package com.example.data.social

import android.content.Context
import com.example.R
import com.google.firebase.Firebase
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.snapshots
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

    private val auth = Firebase.auth

    private fun requireUserId(): String =
        auth.currentUser?.uid?.takeIf { it.isNotBlank() }
            ?: throw IllegalStateException("Silakan masuk dengan Google terlebih dahulu.")

    fun observeMessages(chatId: String, uid: String): Flow<List<RemoteChatMessage>> = flow {
        if (chatId.isBlank() || uid.isBlank()) {
            emit(emptyList())
            return@flow
        }
        val path = "chats/$chatId/messages"
        emitAll(
            db.collection("chats")
                .document(chatId)
                .collection("messages")
                .whereArrayContains("participantUids", uid)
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
        val uid = auth.currentUser?.uid?.takeIf { it.isNotBlank() } ?: return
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
                            RemoteChatSummary(
                                chatId = doc.id,
                                participantUids = participants,
                                lastMessageText = data["lastMessageText"] as? String ?: "",
                                lastMessageType = data["lastMessageType"] as? String ?: SocialConstants.MSG_TEXT,
                                lastSenderUid = data["lastSenderUid"] as? String ?: "",
                                updatedAtMillis = updatedTs?.toDate()?.time ?: 0L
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
        splitBillTotal: Long? = null
    ): Result<String> {
        var path = "chats"
        return try {
            val uid = requireUserId()
            require(friendUid.isNotBlank() && friendUid != uid) { "Teman tujuan tidak valid." }
            val safeText = text.trim().take(500)
            val previewText = when (messageType) {
                SocialConstants.MSG_MOOD -> "Mood: ${moodLabel ?: "Harian"}"
                SocialConstants.MSG_SPLIT_BILL -> "Split Bill: ${splitBillTitle ?: safeText}"
                else -> safeText
            }.take(300)
            if (messageType == SocialConstants.MSG_TEXT && safeText.isEmpty()) {
                return Result.failure(IllegalArgumentException("Pesan tidak boleh kosong."))
            }

            val participants = listOf(uid, friendUid).sorted()
            val chatId = SocialConstants.buildChatId(uid, friendUid)
            val chatRef = db.collection("chats").document(chatId)
            path = chatRef.path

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

            val msgRef = chatRef.collection("messages").document()
            path = msgRef.path
            val msgPayload = mapOf<String, Any?>(
                "senderUid" to uid,
                "senderName" to SocialUtils.sanitizeDisplayName(senderName),
                "participantUids" to participants,
                "messageType" to messageType,
                "text" to safeText,
                "moodLevel" to moodLevel?.coerceIn(1, 5)?.toLong(),
                "moodLabel" to moodLabel?.trim()?.take(40)?.takeIf { it.isNotEmpty() },
                "splitBillId" to splitBillId?.trim()?.take(128)?.takeIf { it.isNotEmpty() },
                "splitBillTitle" to splitBillTitle?.trim()?.take(100)?.takeIf { it.isNotEmpty() },
                "splitBillTotal" to splitBillTotal?.coerceIn(0L, 1_100_000_000L),
                "createdAt" to FieldValue.serverTimestamp()
            ).filterValues { it != null }

            msgRef.set(msgPayload).await()
            Result.success(msgRef.id)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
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

    private fun parseChatMessage(doc: DocumentSnapshot): RemoteChatMessage? {
        return try {
            val data = doc.getData(DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) ?: return null
            @Suppress("UNCHECKED_CAST")
            val participants = (data["participantUids"] as? List<*>)?.mapNotNull { it as? String } ?: emptyList()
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
                createdAt = data["createdAt"] as? com.google.firebase.Timestamp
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
