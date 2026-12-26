package com.example.data.social

import android.content.Context
import android.content.Intent
import androidx.annotation.Keep
import com.example.core.util.formatRupiah
import com.google.firebase.Timestamp
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp

object SocialConstants {
    const val MSG_TEXT = "TEXT"
    const val MSG_MOOD = "MOOD"
    const val MSG_SPLIT_BILL = "SPLIT_BILL"
    const val MSG_IMAGE = "IMAGE"
    const val MSG_VOICE = "VOICE"
    const val MSG_STICKER = "STICKER"
    const val MSG_APP_CARD = "APP_CARD"
    const val MSG_TRANSFER = "TRANSFER"
    const val REPLY_TYPE_STATUS = "STATUS"

    const val STATUS_PHOTO = "PHOTO"
    const val STATUS_APP_CARD = "APP_CARD"

    const val APP_CARD_FINANCE = "FINANCE"
    const val APP_CARD_HABIT = "HABIT"
    const val APP_CARD_ACTIVITY = "ACTIVITY"
    const val APP_CARD_JOURNAL = "JOURNAL"
    const val APP_CARD_INSIGHTS = "INSIGHTS"
    const val APP_CARD_MOOD_BUBBLE = "MOOD_BUBBLE"
    const val APP_CARD_MOOD_CALENDAR = "MOOD_CALENDAR"

    const val TRANSFER_PENDING = "PENDING"
    const val TRANSFER_ACCEPTED = "ACCEPTED"
    const val TRANSFER_DECLINED = "DECLINED"

    const val STORY_TTL_MS: Long = 24L * 60L * 60L * 1000L

    val QUICK_REACTIONS: List<String> = listOf("❤️", "😂", "🥺", "🔥", "👍")

    val EXTENDED_EMOJI_CATEGORIES: List<Pair<String, List<String>>> = listOf(
        "Ekspresi" to listOf("😀", "😂", "🤣", "😊", "😍", "🥰", "😘", "😎", "🤩", "🥳", "🤔", "😅", "🥹", "🥺", "😢", "😭", "😮", "🤯", "😴", "🤪"),
        "Hati & Gestur" to listOf("❤️", "💜", "💖", "💕", "💔", "👍", "👎", "👏", "🙏", "🙌", "🤝", "✌️", "👌", "🫶", "💪", "🤗"),
        "Momen & Vibe" to listOf("🔥", "✨", "⭐", "🎉", "💯", "☕", "🧋", "🍜", "🍕", "🎵", "📚", "💻", "🏃", "🌙", "🌈", "🤑")
    )

    const val SPLIT_EVEN = "EVEN"
    const val SPLIT_CUSTOM = "CUSTOM"

    const val STATUS_UNPAID = "UNPAID"
    const val STATUS_WAITING = "WAITING_CONFIRMATION"
    const val STATUS_PAID = "PAID"

    const val BILL_OPEN = "OPEN"
    const val BILL_SETTLED = "SETTLED"

    const val REQ_PENDING = "PENDING"
    const val REQ_ACCEPTED = "ACCEPTED"
    const val REQ_REJECTED = "REJECTED"
    const val REQ_CANCELLED = "CANCELLED"

    fun buildChatId(uidA: String, uidB: String): String =
        listOf(uidA.trim(), uidB.trim()).sorted().joinToString("_")

    fun statusLabel(status: String): String = when (status) {
        STATUS_PAID -> "Lunas"
        STATUS_WAITING -> "Menunggu Konfirmasi"
        else -> "Belum Bayar"
    }
}

@Keep
@IgnoreExtraProperties
data class RemoteChatMessage(
    val messageId: String = "",
    val senderUid: String = "",
    val senderName: String = "",
    val participantUids: List<String> = emptyList(),
    val messageType: String = SocialConstants.MSG_TEXT,
    val text: String = "",
    val moodLevel: Long? = null,
    val moodLabel: String? = null,
    val splitBillId: String? = null,
    val splitBillTitle: String? = null,
    val splitBillTotal: Long? = null,
    val mediaUrl: String? = null,
    val mediaPath: String? = null,
    val mediaDurationMs: Long? = null,
    val reactions: Map<String, String> = emptyMap(),
    val isEdited: Boolean = false,
    val editedAt: Timestamp? = null,
    val isDeleted: Boolean = false,
    val deletedAt: Timestamp? = null,
    val replyToMessageId: String? = null,
    val replyToSenderName: String? = null,
    val replyToText: String? = null,
    val replyToType: String? = null,
    val cardCategory: String? = null,
    val cardTitle: String? = null,
    val cardSubtitle: String? = null,
    val cardMetric: String? = null,
    val cardPayload: String? = null,
    val cardHideAmount: Boolean = false,
    val transferId: String? = null,
    val transferAmount: Long? = null,
    val transferStatus: String? = null,
    val transferAccountId: Long? = null,
    val transferAccountName: String? = null,
    val transferReceiverUid: String? = null,
    @ServerTimestamp val createdAt: Timestamp? = null
)

data class ShareableAppCard(
    val category: String,
    val title: String,
    val subtitle: String = "",
    val metricText: String = "",
    val hideAmount: Boolean = false,
    val payload: String = ""
) {
    fun previewLabel(): String {
        val parts = listOf(title.trim(), metricText.trim()).filter { it.isNotEmpty() }
        return parts.joinToString(" • ").ifBlank { "Kartu Momen" }
    }
}

data class ChatSticker(
    val id: String,
    val emoji: String,
    val label: String,
    val accentHex: Long
)

object ChatStickerPack {
    val ALL: List<ChatSticker> = listOf(
        ChatSticker("semangat", "💪", "Semangat!", 0xFFE9D8FD),
        ChatSticker("hemat", "🐷", "Mode Hemat", 0xFFFCE4EC),
        ChatSticker("ngopi", "☕", "Ngopi Dulu", 0xFFF3E5F5),
        ChatSticker("tidur", "😴", "Good Night", 0xFFE8EAF6),
        ChatSticker("makasih", "🙏", "Makasih!", 0xFFE0F2F1),
        ChatSticker("kangen", "🥺", "Kangen Nih", 0xFFF8BBD0),
        ChatSticker("mantap", "🔥", "Mantap!", 0xFFFFE0B2),
        ChatSticker("gajian", "🤑", "Gajian!", 0xFFE8F5E9),
        ChatSticker("peluk", "🤗", "Peluk Virtual", 0xFFF3E5F5),
        ChatSticker("ngakak", "🤣", "Ngakak", 0xFFFFF9C4),
        ChatSticker("love", "💖", "Sayang Bgt", 0xFFFCE4EC),
        ChatSticker("santai", "😌", "Santai Aja", 0xFFE3F2FD),
        ChatSticker("fokus", "💻", "Fokus Kerja", 0xFFEDE7F6),
        ChatSticker("jajan", "🧋", "Jajan Yuk", 0xFFFFEBEE),
        ChatSticker("streak", "⚡", "Jaga Streak", 0xFFFFF3E0),
        ChatSticker("siap", "👌", "Siap Oke!", 0xFFE8F5E9)
    )

    fun findById(id: String): ChatSticker? = ALL.firstOrNull { it.id == id.trim() }
}

@Keep
@IgnoreExtraProperties
data class RemoteDailyMoment(
    val momentId: String = "",
    val authorUid: String = "",
    val authorName: String = "",
    val authorFriendCode: String = "",
    val imageUrl: String = "",
    val mediaPath: String? = null,
    val caption: String = "",
    val dayKey: String = "",
    val visibleToUids: List<String> = emptyList(),
    val viewedByUids: List<String> = emptyList(),
    val reactions: Map<String, String> = emptyMap(),
    val statusType: String = SocialConstants.STATUS_PHOTO,
    val cardCategory: String? = null,
    val cardTitle: String? = null,
    val cardSubtitle: String? = null,
    val cardMetric: String? = null,
    val cardPayload: String? = null,
    val cardHideAmount: Boolean = false,
    @ServerTimestamp val createdAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class RemoteFriendTransfer(
    val transferId: String = "",
    val chatId: String = "",
    val messageId: String = "",
    val senderUid: String = "",
    val senderName: String = "",
    val receiverUid: String = "",
    val receiverName: String = "",
    val participantUids: List<String> = emptyList(),
    val amount: Long = 0L,
    val note: String = "",
    val senderAccountId: Long? = null,
    val senderAccountName: String = "",
    val status: String = SocialConstants.TRANSFER_PENDING,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

data class MediaUploadItem(
    val localId: String,
    val chatId: String,
    val messageType: String,
    val localPreviewUri: String = "",
    val durationMs: Long = 0L,
    val progress: Float = 0f,
    val error: String? = null
)

@Keep
@IgnoreExtraProperties
data class RemoteChatSummary(
    val chatId: String = "",
    val participantUids: List<String> = emptyList(),
    val lastMessageText: String = "",
    val lastMessageType: String = SocialConstants.MSG_TEXT,
    val lastSenderUid: String = "",
    val updatedAtMillis: Long = 0L,
    val lastReadAtByUser: Map<String, Long> = emptyMap()
)

@Keep
@IgnoreExtraProperties
data class RemoteSplitBill(
    val billId: String = "",
    val creatorUid: String = "",
    val creatorName: String = "",
    val title: String = "",
    val subtotalAmount: Long = 0L,
    val taxOrFeeAmount: Long = 0L,
    val totalAmount: Long = 0L,
    val splitMethod: String = SocialConstants.SPLIT_EVEN,
    val participantUids: List<String> = emptyList(),
    val shares: Map<String, Long> = emptyMap(),
    val participantNames: Map<String, String> = emptyMap(),
    val participantStatuses: Map<String, String> = emptyMap(),
    val overallStatus: String = SocialConstants.BILL_OPEN,
    val chatId: String? = null,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

fun formatSplitBillForWhatsApp(bill: RemoteSplitBill): String {
    val sb = StringBuilder()
    sb.appendLine("*Split Bill: ${bill.title}*")
    sb.appendLine("Ditalangi oleh: ${bill.creatorName}")
    sb.appendLine("Subtotal: ${formatRupiah(bill.subtotalAmount)}")
    if (bill.taxOrFeeAmount > 0L) {
        sb.appendLine("Pajak/Ongkir: ${formatRupiah(bill.taxOrFeeAmount)}")
    }
    sb.appendLine("Total: ${formatRupiah(bill.totalAmount)}")
    sb.appendLine()
    sb.appendLine("Rincian Patungan:")
    bill.participantUids.forEach { uid ->
        val name = bill.participantNames[uid] ?: "Teman"
        val share = bill.shares[uid] ?: 0L
        val status = SocialConstants.statusLabel(bill.participantStatuses[uid] ?: SocialConstants.STATUS_UNPAID)
        sb.appendLine("• $name: ${formatRupiah(share)} ($status)")
    }
    sb.appendLine()
    sb.append("Status: ${if (bill.overallStatus == SocialConstants.BILL_SETTLED) "Lunas Semua" else "Aktif"} • Dicatat di LifeLedger")
    return sb.toString()
}

fun shareSplitBillViaWhatsApp(context: Context, bill: RemoteSplitBill, onError: (String) -> Unit) {
    val message = formatSplitBillForWhatsApp(bill)
    try {
        val waIntent = Intent(Intent.ACTION_SEND).apply {
            type = "text/plain"
            `package` = "com.whatsapp"
            putExtra(Intent.EXTRA_TEXT, message)
        }
        context.startActivity(waIntent)
    } catch (_: Exception) {
        try {
            val chooser = Intent.createChooser(
                Intent(Intent.ACTION_SEND).apply {
                    type = "text/plain"
                    putExtra(Intent.EXTRA_TEXT, message)
                },
                "Bagikan Rincian Split Bill"
            )
            context.startActivity(chooser)
        } catch (_: Exception) {
            onError("Tidak menemukan aplikasi WhatsApp atau aplikasi berbagi teks.")
        }
    }
}
