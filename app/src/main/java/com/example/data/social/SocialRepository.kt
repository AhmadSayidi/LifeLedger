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
            if (existingSnap.exists()) {
                val existing = existingSnap.toObject(
                    RemoteUserProfile::class.java,
                    DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                )
                val friendCode = existing?.friendCode?.takeIf { SocialUtils.isValidFriendCode(it) }
                    ?: allocateUniqueFriendCode(uid)
                val displayName = SocialUtils.sanitizeDisplayName(
                    existing?.displayName?.ifBlank { user.displayName },
                    safeEmail
                )

                val userUpdates = mutableMapOf<String, Any>(
                    "displayName" to displayName,
                    "level" to safeLevel,
                    "totalXp" to safeTotalXp,
                    "weeklyXp" to safeWeeklyXp,
                    "currentStreak" to safeStreak,
                    "weekKey" to weekKey,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                if (safeEmail != null) userUpdates["email"] = safeEmail
                userRef.update(userUpdates).await()

                upsertPublicProfile(
                    uid = uid,
                    friendCode = friendCode,
                    displayName = displayName,
                    level = safeLevel,
                    totalXp = safeTotalXp,
                    weeklyXp = safeWeeklyXp,
                    currentStreak = safeStreak,
                    weekKey = weekKey
                )

                Result.success(
                    RemoteUserProfile(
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
                )
            } else {
                val friendCode = allocateUniqueFriendCode(uid)
                val displayName = SocialUtils.sanitizeDisplayName(user.displayName, safeEmail)
                val payload = mapOf(
                    "userId" to uid,
                    "displayName" to displayName,
                    "email" to safeEmail,
                    "friendCode" to friendCode,
                    "level" to safeLevel,
                    "totalXp" to safeTotalXp,
                    "weeklyXp" to safeWeeklyXp,
                    "currentStreak" to safeStreak,
                    "weekKey" to weekKey,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                ).filterValues { it != null }

                userRef.set(payload).await()

                upsertPublicProfile(
                    uid = uid,
                    friendCode = friendCode,
                    displayName = displayName,
                    level = safeLevel,
                    totalXp = safeTotalXp,
                    weeklyXp = safeWeeklyXp,
                    currentStreak = safeStreak,
                    weekKey = weekKey
                )

                Result.success(
                    RemoteUserProfile(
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
                )
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, docPath)
            Result.failure(e)
        }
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

    suspend fun removeFriend(friendUid: String): Result<Unit> {
        var docPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}/friends/$friendUid"
        return try {
            val uid = requireUserId()
            require(friendUid.isNotBlank()) { "ID teman tidak valid." }
            val ref = db.collection("users").document(uid).collection("friends").document(friendUid)
            docPath = ref.path
            ref.delete().await()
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
        if (snap.exists()) {
            pubRef.update(payload).await()
        } else {
            pubRef.set(
                payload + mapOf(
                    "userId" to uid,
                    "friendCode" to friendCode
                )
            ).await()
        }
    }
}
