package com.example.data.social

import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp
import java.security.SecureRandom
import java.util.Calendar
import java.util.Locale

@Keep
@IgnoreExtraProperties
data class RemoteUserProfile(
    val userId: String = "",
    val displayName: String = "",
    val email: String? = null,
    val friendCode: String = "",
    val level: Long = 1L,
    val totalXp: Long = 0L,
    val weeklyXp: Long = 0L,
    val currentStreak: Long = 0L,
    val weekKey: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class RemoteFriendEntry(
    val friendUid: String = "",
    val friendCode: String = "",
    val displayName: String = "",
    val level: Long = 1L,
    val totalXp: Long = 0L,
    val weeklyXp: Long = 0L,
    val currentStreak: Long = 0L,
    val weekKey: String = "",
    @ServerTimestamp val addedAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class RemotePublicProfile(
    val userId: String = "",
    val friendCode: String = "",
    val displayName: String = "",
    val level: Long = 1L,
    val totalXp: Long = 0L,
    val weeklyXp: Long = 0L,
    val currentStreak: Long = 0L,
    val weekKey: String = "",
    @ServerTimestamp val updatedAt: Timestamp? = null
)

data class LeaderboardEntry(
    val uid: String,
    val friendCode: String,
    val displayName: String,
    val level: Int,
    val totalXp: Long,
    val weeklyXp: Long,
    val currentStreak: Int,
    val isCurrentUser: Boolean
)

data class SocialUiState(
    val isSignedIn: Boolean = false,
    val uid: String = "",
    val email: String = "",
    val displayName: String = "",
    val friendCode: String = "",
    val isSyncing: Boolean = false,
    val isAddingFriend: Boolean = false,
    val lastSyncedAtMillis: Long = 0L,
    val friends: List<RemoteFriendEntry> = emptyList(),
    val statusNotice: String? = null,
    val errorMessage: String? = null
)

object SocialUtils {
    private const val CODE_ALPHABET = "ABCDEFGHJKLMNPQRSTUVWXYZ23456789"
    private val FRIEND_CODE_REGEX = Regex("^LL-[A-Z0-9]{4,8}$")
    private val secureRandom = SecureRandom()

    fun normalizeFriendCode(raw: String): String =
        raw.trim().uppercase(Locale.US)

    fun isValidFriendCode(code: String): Boolean =
        FRIEND_CODE_REGEX.matches(normalizeFriendCode(code))

    fun generateFriendCode(length: Int = 6): String {
        val sb = StringBuilder("LL-")
        repeat(length.coerceIn(4, 8)) {
            sb.append(CODE_ALPHABET[secureRandom.nextInt(CODE_ALPHABET.length)])
        }
        return sb.toString()
    }

    fun currentIsoWeekKey(): String {
        val cal = Calendar.getInstance(Locale.US).apply {
            firstDayOfWeek = Calendar.MONDAY
            minimalDaysInFirstWeek = 4
        }
        val week = cal.get(Calendar.WEEK_OF_YEAR)
        val year = cal.get(Calendar.YEAR)
        val adjustedYear = when {
            week == 1 && cal.get(Calendar.MONTH) == Calendar.DECEMBER -> year + 1
            week >= 52 && cal.get(Calendar.MONTH) == Calendar.JANUARY -> year - 1
            else -> year
        }
        return String.format(Locale.US, "%04d-W%02d", adjustedYear, week)
    }

    fun sanitizeDisplayName(raw: String?, fallbackEmail: String? = null): String {
        val candidate = raw?.trim().orEmpty()
            .ifBlank { fallbackEmail?.substringBefore("@")?.trim().orEmpty() }
            .ifBlank { "Pengguna LifeLedger" }
        return candidate.take(60)
    }

    fun effectiveWeeklyXp(weeklyXp: Long, weekKey: String, currentWeekKey: String): Long =
        if (weekKey == currentWeekKey) weeklyXp.coerceAtLeast(0L) else 0L
}
