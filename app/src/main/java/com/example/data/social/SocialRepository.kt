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

class SocialRepository(private val db: FirebaseFirestore) {
    constructor(context: Context) : this(
        FirebaseFirestore.getInstance(
            context.applicationContext.getString(R.string.firestore_database_id)
        )
    )

    private val auth = Firebase.auth

    private fun requireUserId(): String =
        auth.currentUser?.uid?.takeIf { it.isNotBlank() }
            ?: throw IllegalStateException("Silakan masuk dengan Google terlebih dahulu.")

    fun currentUserUid(): String? = auth.currentUser?.uid?.takeIf { it.isNotBlank() }

    fun observeFriends(uid: String): Flow<List<RemoteFriendEntry>> = flow {
        val cleanUid = uid.takeIf { it.isNotBlank() } ?: run {
            emit(emptyList())
            return@flow
        }
        val path = "users/$cleanUid/friends"
        emitAll(
            db.collection("users")
                .document(cleanUid)
                .collection("friends")
                .snapshots()
                .map { snapshot ->
                    snapshot.documents.mapNotNull { doc ->
                        try {
                            doc.toObject(
                                RemoteFriendEntry::class.java,
                                DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                            )
                        } catch (_: Exception) {
                            null
                        }
                    }
                }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    val exceptionToLog = firestoreError ?: (error as? Exception)
                    if (exceptionToLog != null && auth.currentUser?.uid == cleanUid) {
                        handleFirestoreError(exceptionToLog, OperationType.LIST, path)
                    }
                    throw error
                }
        )
    }

    suspend fun ensureUserProfileAndSync(
        level: Int,
        totalXp: Long,
        weeklyXp: Long,
        currentStreak: Int
    ): Result<RemoteUserProfile> {
        var docPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}"
        return try {
            val user = auth.currentUser ?: throw IllegalStateException("Pengguna belum login.")
            val uid = user.uid
            val userRef = db.collection("users").document(uid)
            docPath = userRef.path
            val weekKey = SocialUtils.currentIsoWeekKey()
            val safeLevel = level.coerceIn(1, 999).toLong()
            val safeTotalXp = totalXp.coerceIn(0L, 100_000_000L)
            val safeWeeklyXp = weeklyXp.coerceIn(0L, 10_000_000L)
            val safeStreak = currentStreak.coerceIn(0, 100_000).toLong()
            val safeEmail = user.email?.trim()?.take(120)?.takeIf { it.isNotEmpty() }

            val existingSnap = userRef.get().await()
            val profile = if (existingSnap.exists()) {
                val existing = existingSnap.toObject(
                    RemoteUserProfile::class.java,
                    DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                )
                updateExistingUserProfile(
                    uid = uid,
                    userDisplayName = user.displayName,
                    existing = existing,
                    safeEmail = safeEmail,
                    safeLevel = safeLevel,
                    safeTotalXp = safeTotalXp,
                    safeWeeklyXp = safeWeeklyXp,
                    safeStreak = safeStreak,
                    weekKey = weekKey
                )
            } else {
                createNewUserProfile(
                    uid = uid,
                    userDisplayName = user.displayName,
                    safeEmail = safeEmail,
                    safeLevel = safeLevel,
                    safeTotalXp = safeTotalXp,
                    safeWeeklyXp = safeWeeklyXp,
                    safeStreak = safeStreak,
                    weekKey = weekKey
                )
            }
            Result.success(profile)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, docPath)
            Result.failure(e)
        }
    }

    private suspend fun updateExistingUserProfile(
        uid: String,
        userDisplayName: String?,
        existing: RemoteUserProfile?,
        safeEmail: String?,
        safeLevel: Long,
        safeTotalXp: Long,
        safeWeeklyXp: Long,
        safeStreak: Long,
        weekKey: String
    ): RemoteUserProfile {
        val friendCode = existing?.friendCode?.takeIf { SocialUtils.isValidFriendCode(it) }
            ?: allocateUniqueFriendCode(uid)
        val displayName = SocialUtils.sanitizeDisplayName(
            existing?.displayName?.ifBlank { userDisplayName },
            safeEmail
        )
        val updates = hashMapOf<String, Any>(
            "displayName" to displayName,
            "level" to safeLevel,
            "totalXp" to safeTotalXp,
            "weeklyXp" to safeWeeklyXp,
            "currentStreak" to safeStreak,
            "weekKey" to weekKey,
            "updatedAt" to FieldValue.serverTimestamp()
        )
        if (safeEmail != null) updates["email"] = safeEmail
        db.collection("users").document(uid).update(updates).await()

        upsertPublicProfile(
            uid = uid,
            friendCode = friendCode,
            displayName = displayName,
            email = safeEmail,
            level = safeLevel,
            totalXp = safeTotalXp,
            weeklyXp = safeWeeklyXp,
            currentStreak = safeStreak,
            weekKey = weekKey
        )
        return RemoteUserProfile(
            userId = uid,
            displayName = displayName,
            email = safeEmail,
            friendCode = friendCode,
            level = safeLevel,
            totalXp = safeTotalXp,
            weeklyXp = safeWeeklyXp,
            currentStreak = safeStreak,
            weekKey = weekKey
        )
    }

    private suspend fun createNewUserProfile(
        uid: String,
        userDisplayName: String?,
        safeEmail: String?,
        safeLevel: Long,
        safeTotalXp: Long,
        safeWeeklyXp: Long,
        safeStreak: Long,
        weekKey: String
    ): RemoteUserProfile {
        val friendCode = allocateUniqueFriendCode(uid)
        val displayName = SocialUtils.sanitizeDisplayName(userDisplayName, safeEmail)
        val payload = hashMapOf<String, Any>(
            "userId" to uid,
            "displayName" to displayName,
            "friendCode" to friendCode,
            "level" to safeLevel,
            "totalXp" to safeTotalXp,
            "weeklyXp" to safeWeeklyXp,
            "currentStreak" to safeStreak,
            "weekKey" to weekKey,
            "createdAt" to FieldValue.serverTimestamp(),
            "updatedAt" to FieldValue.serverTimestamp()
        )
        if (safeEmail != null) payload["email"] = safeEmail
        db.collection("users").document(uid).set(payload).await()

        upsertPublicProfile(
            uid = uid,
            friendCode = friendCode,
            displayName = displayName,
            email = safeEmail,
            level = safeLevel,
            totalXp = safeTotalXp,
            weeklyXp = safeWeeklyXp,
            currentStreak = safeStreak,
            weekKey = weekKey
        )
        return RemoteUserProfile(
            userId = uid,
            displayName = displayName,
            email = safeEmail,
            friendCode = friendCode,
            level = safeLevel,
            totalXp = safeTotalXp,
            weeklyXp = safeWeeklyXp,
            currentStreak = safeStreak,
            weekKey = weekKey
        )
    }

    suspend fun syncStats(
        friendCode: String,
        displayName: String,
        level: Int,
        totalXp: Long,
        weeklyXp: Long,
        currentStreak: Int
    ): Result<Unit> {
        var docPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}"
        return try {
            val uid = requireUserId()
            if (!SocialUtils.isValidFriendCode(friendCode)) {
                return Result.failure(IllegalArgumentException("Kode teman tidak valid."))
            }
            val safeName = SocialUtils.sanitizeDisplayName(displayName)
            val weekKey = SocialUtils.currentIsoWeekKey()
            val safeLevel = level.coerceIn(1, 999).toLong()
            val safeTotalXp = totalXp.coerceIn(0L, 100_000_000L)
            val safeWeeklyXp = weeklyXp.coerceIn(0L, 10_000_000L)
            val safeStreak = currentStreak.coerceIn(0, 100_000).toLong()

            val userRef = db.collection("users").document(uid)
            docPath = userRef.path
            userRef.update(
                mapOf(
                    "displayName" to safeName,
                    "level" to safeLevel,
                    "totalXp" to safeTotalXp,
                    "weeklyXp" to safeWeeklyXp,
                    "currentStreak" to safeStreak,
                    "weekKey" to weekKey,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()

            upsertPublicProfile(
                uid = uid,
                friendCode = friendCode,
                displayName = safeName,
                email = auth.currentUser?.email?.trim()?.take(120)?.takeIf { it.isNotEmpty() },
                level = safeLevel,
                totalXp = safeTotalXp,
                weeklyXp = safeWeeklyXp,
                currentStreak = safeStreak,
                weekKey = weekKey
            )
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun updateDisplayName(
        friendCode: String,
        newName: String,
        level: Int,
        totalXp: Long,
        weeklyXp: Long,
        currentStreak: Int
    ): Result<String> {
        val cleaned = newName.trim().take(60)
        if (cleaned.isEmpty()) {
            return Result.failure(IllegalArgumentException("Nama tampilan tidak boleh kosong."))
        }
        return syncStats(
            friendCode = friendCode,
            displayName = cleaned,
            level = level,
            totalXp = totalXp,
            weeklyXp = weeklyXp,
            currentStreak = currentStreak
        ).map { cleaned }
    }

    suspend fun addFriendByCode(rawCode: String): Result<RemoteFriendEntry> {
        val normalized = SocialUtils.normalizeFriendCode(rawCode)
        var docPath = "public_profiles/$normalized"
        return try {
            val uid = requireUserId()
            if (!SocialUtils.isValidFriendCode(normalized)) {
                return Result.failure(IllegalArgumentException("Format kode teman harus seperti LL-A1B2C3."))
            }
            val pubSnap = db.collection("public_profiles").document(normalized).get().await()
            if (!pubSnap.exists()) {
                return Result.failure(IllegalArgumentException("Kode teman $normalized tidak ditemukan."))
            }
            val pub = pubSnap.toObject(
                RemotePublicProfile::class.java,
                DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
            ) ?: return Result.failure(IllegalStateException("Profil teman tidak valid."))

            if (pub.userId == uid) {
                return Result.failure(IllegalArgumentException("Tidak bisa menambahkan kode teman milik sendiri."))
            }
            if (pub.userId.isBlank()) {
                return Result.failure(IllegalStateException("Profil teman tidak memiliki ID valid."))
            }

            val friendRef = db.collection("users")
                .document(uid)
                .collection("friends")
                .document(pub.userId)
            docPath = friendRef.path

            val safeName = SocialUtils.sanitizeDisplayName(pub.displayName)
            val weekKey = pub.weekKey.ifBlank { SocialUtils.currentIsoWeekKey() }
            val existingFriend = friendRef.get().await()

            if (existingFriend.exists()) {
                friendRef.update(
                    mapOf(
                        "displayName" to safeName,
                        "level" to pub.level.coerceIn(1L, 999L),
                        "totalXp" to pub.totalXp.coerceIn(0L, 100_000_000L),
                        "weeklyXp" to pub.weeklyXp.coerceIn(0L, 10_000_000L),
                        "currentStreak" to pub.currentStreak.coerceIn(0L, 100_000L),
                        "weekKey" to weekKey,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            } else {
                friendRef.set(
                    mapOf(
                        "friendUid" to pub.userId,
                        "friendCode" to normalized,
                        "displayName" to safeName,
                        "level" to pub.level.coerceIn(1L, 999L),
                        "totalXp" to pub.totalXp.coerceIn(0L, 100_000_000L),
                        "weeklyXp" to pub.weeklyXp.coerceIn(0L, 10_000_000L),
                        "currentStreak" to pub.currentStreak.coerceIn(0L, 100_000L),
                        "weekKey" to weekKey,
                        "addedAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            }

            Result.success(
                RemoteFriendEntry(
                    friendUid = pub.userId,
                    friendCode = normalized,
                    displayName = safeName,
                    level = pub.level.coerceIn(1L, 999L),
                    totalXp = pub.totalXp.coerceIn(0L, 100_000_000L),
                    weeklyXp = pub.weeklyXp.coerceIn(0L, 10_000_000L),
                    currentStreak = pub.currentStreak.coerceIn(0L, 100_000L),
                    weekKey = weekKey
                )
            )
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, docPath)
            Result.failure(e)
        }
    }

    suspend fun refreshFriends(friends: List<RemoteFriendEntry>): Result<Int> {
        var docPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}/friends"
        return try {
            val uid = requireUserId()
            var updatedCount = 0
            for (friend in friends) {
                if (!SocialUtils.isValidFriendCode(friend.friendCode) || friend.friendUid.isBlank()) continue
                try {
                    val pubSnap = db.collection("public_profiles")
                        .document(friend.friendCode)
                        .get()
                        .await()
                    val pub = pubSnap.toObject(
                        RemotePublicProfile::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    ) ?: continue
                    if (pub.userId != friend.friendUid) continue

                    val friendRef = db.collection("users")
                        .document(uid)
                        .collection("friends")
                        .document(friend.friendUid)
                    docPath = friendRef.path
                    friendRef.update(
                        mapOf(
                            "displayName" to SocialUtils.sanitizeDisplayName(pub.displayName),
                            "level" to pub.level.coerceIn(1L, 999L),
                            "totalXp" to pub.totalXp.coerceIn(0L, 100_000_000L),
                            "weeklyXp" to pub.weeklyXp.coerceIn(0L, 10_000_000L),
                            "currentStreak" to pub.currentStreak.coerceIn(0L, 100_000L),
                            "weekKey" to pub.weekKey.ifBlank { SocialUtils.currentIsoWeekKey() },
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    ).await()
                    updatedCount++
                } catch (e: CancellationException) {
                    throw e
                } catch (e: Exception) {
                    handleFirestoreError(e, OperationType.GET, "public_profiles/${friend.friendCode}")
                }
            }
            Result.success(updatedCount)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.LIST, docPath)
            Result.failure(e)
        }
    }

    suspend fun saveFcmToken(token: String): Result<Unit> {
        val cleanToken = token.trim().take(512)
        if (cleanToken.isEmpty()) return Result.success(Unit)
        val uid = auth.currentUser?.uid?.takeIf { it.isNotBlank() } ?: return Result.success(Unit)
        return try {
            db.collection("users").document(uid)
                .update(
                    mapOf(
                        "fcmToken" to cleanToken,
                        "fcmTokenUpdatedAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
                .await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    fun observeFriendRequests(uid: String): Flow<List<RemoteFriendRequest>> = flow {
        val cleanUid = uid.takeIf { it.isNotBlank() } ?: run {
            emit(emptyList())
            return@flow
        }
        val path = "friend_requests"
        emitAll(
            db.collection("friend_requests")
                .whereArrayContains("participantUids", cleanUid)
                .snapshots()
                .map { snapshot ->
                    snapshot.documents.mapNotNull { doc ->
                        try {
                            doc.toObject(
                                RemoteFriendRequest::class.java,
                                DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                            )?.copy(requestId = doc.id)
                        } catch (_: Exception) {
                            null
                        }
                    }.sortedByDescending { it.updatedAt?.toDate()?.time ?: 0L }
                }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    if (auth.currentUser?.uid == cleanUid) {
                        handleFirestoreError(firestoreError ?: error, OperationType.LIST, path)
                    }
                    throw error
                }
        )
    }

    private suspend fun findPublicProfileByQuery(rawQuery: String): RemotePublicProfile? {
        val trimmed = rawQuery.trim()
        if (trimmed.isEmpty()) return null

        // 1. Exact friend code (LL-XXXXXX)
        val upper = SocialUtils.normalizeFriendCode(trimmed)
        if (SocialUtils.isValidFriendCode(upper)) {
            val snap = db.collection("public_profiles").document(upper).get().await()
            if (snap.exists()) {
                return snap.toObject(
                    RemotePublicProfile::class.java,
                    DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                )
            }
        }

        // 2. Exact email (SHA-256 hashed key — zero PII exposure)
        if (trimmed.contains("@")) {
            val emailKey = "email_${SocialUtils.sha256Hex(trimmed)}"
            val snap = db.collection("user_lookups").document(emailKey).get().await()
            if (snap.exists()) {
                return snap.toObject(
                    RemotePublicProfile::class.java,
                    DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                )
            }
        }

        // 3. Exact normalized username
        val nameKey = SocialUtils.normalizeUsernameKey(trimmed)
        if (nameKey.length >= 2) {
            val snap = db.collection("user_lookups").document("name_$nameKey").get().await()
            if (snap.exists()) {
                return snap.toObject(
                    RemotePublicProfile::class.java,
                    DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                )
            }
        }

        // 4. Exact UID
        val uidKey = "uid_${trimmed.take(128)}"
        val snap = db.collection("user_lookups").document(uidKey).get().await()
        if (snap.exists()) {
            return snap.toObject(
                RemotePublicProfile::class.java,
                DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
            )
        }
        return null
    }

    suspend fun sendFriendRequest(
        rawQuery: String,
        myFriendCode: String,
        myDisplayName: String
    ): Result<RemoteFriendRequest> {
        var docPath = "friend_requests"
        return try {
            val uid = requireUserId()
            val cleanedQuery = rawQuery.trim()
            if (cleanedQuery.isEmpty()) {
                return Result.failure(IllegalArgumentException("Masukkan kode teman, username, email, atau ID pengguna."))
            }
            if (!SocialUtils.isValidFriendCode(myFriendCode)) {
                return Result.failure(IllegalStateException("Profil sosialmu sedang disiapkan, coba sebentar lagi."))
            }

            val target = findPublicProfileByQuery(cleanedQuery)
                ?: return Result.failure(IllegalArgumentException("Pengguna \"$cleanedQuery\" tidak ditemukan."))

            if (target.userId == uid) {
                return Result.failure(IllegalArgumentException("Tidak bisa mengirim permintaan pertemanan ke diri sendiri."))
            }
            if (target.userId.isBlank() || !SocialUtils.isValidFriendCode(target.friendCode)) {
                return Result.failure(IllegalStateException("Profil tujuan tidak valid."))
            }

            val pairId = SocialConstants.buildChatId(uid, target.userId)
            val participants = listOf(uid, target.userId).sorted()
            val reqRef = db.collection("friend_requests").document(pairId)
            docPath = reqRef.path

            val safeMyName = SocialUtils.sanitizeDisplayName(myDisplayName)
            val safeTargetName = SocialUtils.sanitizeDisplayName(target.displayName)
            val existingSnap = reqRef.get().await()

            if (existingSnap.exists()) {
                val existing = existingSnap.toObject(RemoteFriendRequest::class.java)
                when (existing?.status) {
                    SocialConstants.REQ_ACCEPTED -> {
                        return Result.failure(IllegalArgumentException("Kamu sudah berteman dengan $safeTargetName."))
                    }
                    SocialConstants.REQ_PENDING -> {
                        if (existing.fromUid == uid) {
                            return Result.failure(IllegalArgumentException("Permintaan ke $safeTargetName sudah dikirim (Menunggu)."))
                        } else {
                            return Result.failure(IllegalArgumentException("$safeTargetName sudah mengirim permintaan! Cek daftar Permintaan Masuk."))
                        }
                    }
                    else -> {
                        // Re-send after REJECTED or CANCELLED
                        reqRef.update(
                            mapOf(
                                "fromUid" to uid,
                                "fromName" to safeMyName,
                                "fromFriendCode" to myFriendCode,
                                "toUid" to target.userId,
                                "toName" to safeTargetName,
                                "toFriendCode" to target.friendCode,
                                "status" to SocialConstants.REQ_PENDING,
                                "updatedAt" to FieldValue.serverTimestamp()
                            )
                        ).await()
                    }
                }
            } else {
                reqRef.set(
                    mapOf(
                        "requestId" to pairId,
                        "fromUid" to uid,
                        "fromName" to safeMyName,
                        "fromFriendCode" to myFriendCode,
                        "toUid" to target.userId,
                        "toName" to safeTargetName,
                        "toFriendCode" to target.friendCode,
                        "participantUids" to participants,
                        "status" to SocialConstants.REQ_PENDING,
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            }

            Result.success(
                RemoteFriendRequest(
                    requestId = pairId,
                    fromUid = uid,
                    fromName = safeMyName,
                    fromFriendCode = myFriendCode,
                    toUid = target.userId,
                    toName = safeTargetName,
                    toFriendCode = target.friendCode,
                    participantUids = participants,
                    status = SocialConstants.REQ_PENDING
                )
            )
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, docPath)
            Result.failure(e)
        }
    }

    suspend fun acceptFriendRequest(
        request: RemoteFriendRequest,
        myFriendCode: String,
        myDisplayName: String,
        myLevel: Int,
        myTotalXp: Long,
        myWeeklyXp: Long,
        myStreak: Int
    ): Result<Unit> {
        var docPath = "friend_requests/${request.requestId}"
        return try {
            val uid = requireUserId()
            require(request.toUid == uid && request.status == SocialConstants.REQ_PENDING) {
                "Permintaan pertemanan tidak valid atau sudah diproses."
            }
            val senderPubSnap = db.collection("public_profiles")
                .document(request.fromFriendCode)
                .get()
                .await()
            val senderPub = senderPubSnap.toObject(
                RemotePublicProfile::class.java,
                DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
            )
            val weekKey = SocialUtils.currentIsoWeekKey()

            val reqRef = db.collection("friend_requests").document(request.requestId)
            val myFriendRef = db.collection("users").document(uid)
                .collection("friends").document(request.fromUid)
            val senderFriendRef = db.collection("users").document(request.fromUid)
                .collection("friends").document(uid)

            val batch = db.batch()
            batch.update(
                reqRef,
                mapOf(
                    "status" to SocialConstants.REQ_ACCEPTED,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )
            batch.set(
                myFriendRef,
                mapOf(
                    "friendUid" to request.fromUid,
                    "friendCode" to request.fromFriendCode,
                    "displayName" to SocialUtils.sanitizeDisplayName(senderPub?.displayName ?: request.fromName),
                    "status" to SocialConstants.REQ_ACCEPTED,
                    "level" to (senderPub?.level ?: 1L).coerceIn(1L, 999L),
                    "totalXp" to (senderPub?.totalXp ?: 0L).coerceIn(0L, 100_000_000L),
                    "weeklyXp" to (senderPub?.weeklyXp ?: 0L).coerceIn(0L, 10_000_000L),
                    "currentStreak" to (senderPub?.currentStreak ?: 0L).coerceIn(0L, 100_000L),
                    "weekKey" to (senderPub?.weekKey?.ifBlank { weekKey } ?: weekKey),
                    "addedAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )
            batch.set(
                senderFriendRef,
                mapOf(
                    "friendUid" to uid,
                    "friendCode" to myFriendCode,
                    "displayName" to SocialUtils.sanitizeDisplayName(myDisplayName),
                    "status" to SocialConstants.REQ_ACCEPTED,
                    "level" to myLevel.coerceIn(1, 999).toLong(),
                    "totalXp" to myTotalXp.coerceIn(0L, 100_000_000L),
                    "weeklyXp" to myWeeklyXp.coerceIn(0L, 10_000_000L),
                    "currentStreak" to myStreak.coerceIn(0, 100_000).toLong(),
                    "weekKey" to weekKey,
                    "addedAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )
            docPath = myFriendRef.path
            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, docPath)
            Result.failure(e)
        }
    }

    suspend fun rejectFriendRequest(request: RemoteFriendRequest): Result<Unit> {
        val docPath = "friend_requests/${request.requestId}"
        return try {
            val uid = requireUserId()
            require(request.toUid == uid && request.status == SocialConstants.REQ_PENDING) {
                "Permintaan tidak dapat ditolak."
            }
            db.collection("friend_requests").document(request.requestId)
                .update(
                    mapOf(
                        "status" to SocialConstants.REQ_REJECTED,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun cancelFriendRequest(request: RemoteFriendRequest): Result<Unit> {
        val docPath = "friend_requests/${request.requestId}"
        return try {
            val uid = requireUserId()
            require(request.fromUid == uid && request.status == SocialConstants.REQ_PENDING) {
                "Permintaan tidak dapat dibatalkan."
            }
            db.collection("friend_requests").document(request.requestId)
                .update(
                    mapOf(
                        "status" to SocialConstants.REQ_CANCELLED,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun removeFriend(friendUid: String): Result<Unit> {
        var docPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}/friends/$friendUid"
        return try {
            val uid = requireUserId()
            require(friendUid.isNotBlank()) { "ID teman tidak valid." }
            val myRef = db.collection("users").document(uid).collection("friends").document(friendUid)
            val otherRef = db.collection("users").document(friendUid).collection("friends").document(uid)
            val reqRef = db.collection("friend_requests").document(SocialConstants.buildChatId(uid, friendUid))
            docPath = myRef.path
            runCatching { myRef.delete().await() }
            runCatching { otherRef.delete().await() }
            runCatching { reqRef.delete().await() }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, docPath)
            Result.failure(e)
        }
    }

    private suspend fun allocateUniqueFriendCode(uid: String): String {
        // Check if this user already owns a public profile first
        val ownedSnap = db.collection("public_profiles")
            .whereEqualTo("userId", uid)
            .limit(1)
            .get()
            .await()
        val existingCode = ownedSnap.documents.firstOrNull()?.id
        if (existingCode != null && SocialUtils.isValidFriendCode(existingCode)) {
            return existingCode
        }
        repeat(5) {
            val candidate = SocialUtils.generateFriendCode(6)
            val snap = db.collection("public_profiles").document(candidate).get().await()
            if (!snap.exists()) return candidate
        }
        return SocialUtils.generateFriendCode(8)
    }

    private suspend fun upsertPublicProfile(
        uid: String,
        friendCode: String,
        displayName: String,
        email: String?,
        level: Long,
        totalXp: Long,
        weeklyXp: Long,
        currentStreak: Long,
        weekKey: String
    ) {
        val pubRef = db.collection("public_profiles").document(friendCode)
        val snap = pubRef.get().await()
        val payload = mapOf(
            "displayName" to displayName,
            "level" to level,
            "totalXp" to totalXp,
            "weeklyXp" to weeklyXp,
            "currentStreak" to currentStreak,
            "weekKey" to weekKey,
            "updatedAt" to FieldValue.serverTimestamp()
        )
        val fullPayload = payload + mapOf(
            "userId" to uid,
            "friendCode" to friendCode
        )
        if (snap.exists()) {
            pubRef.update(payload).await()
        } else {
            pubRef.set(fullPayload).await()
        }

        // Sync zero-PII exact lookup keys for friend requests (uid, normalized username, hashed email)
        val lookupKeys = buildList {
            add("uid_${uid.take(128)}")
            val nameKey = SocialUtils.normalizeUsernameKey(displayName)
            if (nameKey.length >= 2) add("name_$nameKey")
            if (!email.isNullOrBlank()) add("email_${SocialUtils.sha256Hex(email)}")
        }
        for (key in lookupKeys) {
            runCatching {
                val ref = db.collection("user_lookups").document(key)
                val existing = ref.get().await()
                if (existing.exists()) {
                    if (existing.getString("userId") == uid) {
                        ref.set(fullPayload).await()
                    }
                } else {
                    ref.set(fullPayload).await()
                }
            }
        }
    }
}
