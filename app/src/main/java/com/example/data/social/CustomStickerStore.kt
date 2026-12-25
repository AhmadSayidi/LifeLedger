package com.example.data.social

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import android.util.Base64
import androidx.core.graphics.scale
import java.io.ByteArrayOutputStream
import java.util.UUID
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject

data class CustomSticker(
    val id: String,
    val label: String,
    val dataUri: String,
    val createdAtMs: Long
)

object CustomStickerStore {
    private const val PREFS_NAME = "lifeledger_custom_stickers"
    private const val KEY_STICKERS = "stickers_json"
    private const val MAX_STICKERS = 24
    private const val MAX_DIMENSION_PX = 256
    private const val CUSTOM_PREFIX = "custom:"

    fun isCustomStickerText(text: String): Boolean = text.startsWith(CUSTOM_PREFIX)

    fun toMessageText(stickerId: String): String = "$CUSTOM_PREFIX$stickerId"

    fun loadStickers(context: Context): List<CustomSticker> {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val raw = prefs.getString(KEY_STICKERS, null) ?: return emptyList()
        return runCatching {
            val arr = JSONArray(raw)
            buildList {
                for (i in 0 until arr.length()) {
                    val obj = arr.optJSONObject(i) ?: continue
                    val id = obj.optString("id")
                    val dataUri = obj.optString("dataUri")
                    if (id.isNotBlank() && dataUri.isNotBlank()) {
                        add(
                            CustomSticker(
                                id = id,
                                label = obj.optString("label").ifBlank { "Stiker" },
                                dataUri = dataUri,
                                createdAtMs = obj.optLong("createdAtMs", 0L)
                            )
                        )
                    }
                }
            }.sortedByDescending { it.createdAtMs }
        }.getOrDefault(emptyList())
    }

    private fun saveStickers(context: Context, list: List<CustomSticker>) {
        val arr = JSONArray()
        list.take(MAX_STICKERS).forEach { s ->
            arr.put(
                JSONObject().apply {
                    put("id", s.id)
                    put("label", s.label)
                    put("dataUri", s.dataUri)
                    put("createdAtMs", s.createdAtMs)
                }
            )
        }
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .putString(KEY_STICKERS, arr.toString())
            .apply()
    }

    suspend fun createAndSaveSticker(
        context: Context,
        imageUri: Uri,
        label: String = "Stiker"
    ): Result<CustomSticker> = withContext(Dispatchers.IO) {
        runCatching {
            val inputStream = context.contentResolver.openInputStream(imageUri)
                ?: throw IllegalArgumentException("Gagal membuka gambar stiker.")
            val original = inputStream.use { BitmapFactory.decodeStream(it) }
                ?: throw IllegalArgumentException("Format gambar tidak didukung.")

            // Center-crop to square so stickers look crisp and balanced like WhatsApp
            val side = minOf(original.width, original.height)
            val cropX = (original.width - side) / 2
            val cropY = (original.height - side) / 2
            val cropped = Bitmap.createBitmap(original, cropX, cropY, side, side)
            val targetSize = side.coerceAtMost(MAX_DIMENSION_PX)
            val scaled = if (cropped.width != targetSize) {
                cropped.scale(targetSize, targetSize)
            } else {
                cropped
            }

            var quality = 78
            var jpegBytes: ByteArray
            do {
                val out = ByteArrayOutputStream()
                scaled.compress(Bitmap.CompressFormat.JPEG, quality, out)
                jpegBytes = out.toByteArray()
                quality -= 12
            } while (jpegBytes.size > 48_000 && quality >= 30)

            if (scaled !== cropped) scaled.recycle()
            if (cropped !== original) cropped.recycle()
            original.recycle()

            val encoded = Base64.encodeToString(jpegBytes, Base64.NO_WRAP)
            val dataUri = "data:image/jpeg;base64,$encoded"
            val sticker = CustomSticker(
                id = UUID.randomUUID().toString().replace("-", "").take(12),
                label = label.trim().ifBlank { "Stiker" }.take(24),
                dataUri = dataUri,
                createdAtMs = System.currentTimeMillis()
            )
            val existing = loadStickers(context).toMutableList()
            existing.add(0, sticker)
            saveStickers(context, existing)
            sticker
        }
    }

    fun deleteSticker(context: Context, stickerId: String): List<CustomSticker> {
        val next = loadStickers(context).filterNot { it.id == stickerId }
        saveStickers(context, next)
        return next
    }
}
