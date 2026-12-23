package com.example.core.util

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import androidx.core.content.FileProvider
import com.google.mlkit.vision.common.InputImage
import com.google.mlkit.vision.text.TextRecognition
import com.google.mlkit.vision.text.latin.TextRecognizerOptions
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException

data class ParsedReceipt(
    val merchantName: String,
    val totalAmount: Long,
    val rawText: String,
    val savedImagePath: String
)

object ReceiptScanner {

    fun createTempCameraCaptureUri(context: Context): Pair<Uri, File> {
        val dir = File(context.cacheDir, "camera_captures").apply { mkdirs() }
        val file = File(dir, "capture_${System.currentTimeMillis()}.jpg")
        val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
        return uri to file
    }

    suspend fun scanAndSaveReceipt(context: Context, sourceUri: Uri): Result<ParsedReceipt> =
        withContext(Dispatchers.IO) {
            runCatching {
                val savedPath = saveReceiptToInternal(context, sourceUri)
                val savedFile = File(savedPath)
                val image = InputImage.fromFilePath(context, Uri.fromFile(savedFile))
                val recognizedText = recognizeTextOnDevice(image)
                val (merchant, total) = parseReceiptText(recognizedText)
                ParsedReceipt(
                    merchantName = merchant,
                    totalAmount = total,
                    rawText = recognizedText,
                    savedImagePath = savedPath
                )
            }
        }

    private suspend fun recognizeTextOnDevice(image: InputImage): String =
        suspendCancellableCoroutine { cont ->
            val recognizer = TextRecognition.getClient(TextRecognizerOptions.DEFAULT_OPTIONS)
            recognizer.process(image)
                .addOnSuccessListener { result ->
                    recognizer.close()
                    if (cont.isActive) cont.resume(result.text.orEmpty())
                }
                .addOnFailureListener { e ->
                    recognizer.close()
                    if (cont.isActive) cont.resumeWithException(e)
                }
            cont.invokeOnCancellation { recognizer.close() }
        }

    fun parseReceiptText(rawText: String): Pair<String, Long> {
        val lines = rawText.lines()
            .map { it.trim() }
            .filter { it.length >= 2 }

        // 1. Guess merchant name from top header lines (skip numeric/date/receipt header noise)
        val merchantNoise = Regex("""(?i)(struk|receipt|invoice|nota|kasir|tanggal|tgl|npwp|jl\.|jalan|telp|no\.|www\.|http)""")
        val merchant = lines.take(6).firstOrNull { line ->
            val letterCount = line.count { it.isLetter() }
            letterCount >= 3 && !merchantNoise.containsMatchIn(line) && !line.startsWith("=") && !line.startsWith("-")
        }?.take(48).orEmpty()

        // 2. Extract grand total prioritizing currency/price keyword lines and filtering phone/SN noise
        val totalKeywords = Regex("""(?i)\b(grand\s*total|total\s*belanja|total\s*bayar|jumlah\s*bayar|total|tagihan|harga|nominal|subtotal|tunai|cash|bayar)\b""")
        val skipKeywords = Regex("""(?i)\b(kembali|kembalian|change|diskon|disc|hemat|ppn|tax|pajak|poin|qty|item|no\.?\s*hp|no\.?\s*telp|telp|tujuan|sn|serial|s/n|ref|reff|id\s*plgn|id\s*pel|pelanggan|trx|kode|token|va\b|virtual|rekening)\b""")
        val phoneNumberRegex = Regex("""(?:\+?62|0)8\d{6,13}""")
        val longDigitsRegex = Regex("""\d{10,}""")
        val currencyAmountRegex = Regex("""(?:rp\.?|idr)\s*(\d{1,3}(?:[.,]\d{3})+|\d{4,9})(?:[.,]\d{2})?(?!\d)""", RegexOption.IGNORE_CASE)
        val formattedAmountRegex = Regex("""(?<!\d)(\d{1,3}(?:[.,]\d{3})+)(?:[.,]\d{2})?(?!\d)""")
        val plainAmountRegex = Regex("""(?<!\d)(\d{4,9})(?!\d)""")

        var strongKeywordTotal = 0L
        var keywordCurrencyTotal = 0L
        var anyCurrencyTotal = 0L
        var keywordPlainTotal = 0L
        var bestFallback = 0L

        fun parseSafeAmount(raw: String): Long? {
            val digits = raw.filter(Char::isDigit)
            if (digits.isEmpty() || digits.length > 9) return null
            if (digits.startsWith("08") || digits.startsWith("628")) return null
            val value = digits.toLongOrNull() ?: return null
            return if (value in 500L..999_999_999L) value else null
        }

        for (line in lines) {
            if (skipKeywords.containsMatchIn(line)) continue
            // Strip phone numbers and 10+ digit serial/ID tokens before looking for amounts
            val cleaned = line
                .replace(phoneNumberRegex, " ")
                .replace(longDigitsRegex, " ")

            val hasCurrency = currencyAmountRegex.containsMatchIn(cleaned) || formattedAmountRegex.containsMatchIn(cleaned)
            val currencyVals = (currencyAmountRegex.findAll(cleaned).map { it.groupValues[1] } +
                formattedAmountRegex.findAll(cleaned).map { it.groupValues[1] })
                .mapNotNull(::parseSafeAmount)
                .toList()
            val plainVals = plainAmountRegex.findAll(cleaned)
                .mapNotNull { parseSafeAmount(it.groupValues[1]) }
                .toList()

            val lineAmounts = if (currencyVals.isNotEmpty()) currencyVals else plainVals
            if (lineAmounts.isEmpty()) continue
            val lineMax = lineAmounts.maxOrNull() ?: 0L

            if (hasCurrency && lineMax > anyCurrencyTotal) anyCurrencyTotal = lineMax
            if (lineMax > bestFallback) bestFallback = lineMax

            if (totalKeywords.containsMatchIn(line)) {
                val isStrong = line.contains("grand total", true) ||
                    line.contains("total bayar", true) ||
                    line.contains("total belanja", true) ||
                    line.contains("harga", true) ||
                    (line.contains("total", true) && !line.contains("subtotal", true))
                if (isStrong) {
                    if (hasCurrency && lineMax >= strongKeywordTotal) strongKeywordTotal = lineMax
                    else if (!hasCurrency && strongKeywordTotal == 0L && lineMax >= keywordPlainTotal) keywordPlainTotal = lineMax
                } else {
                    if (hasCurrency && lineMax >= keywordCurrencyTotal) keywordCurrencyTotal = lineMax
                    else if (!hasCurrency && lineMax >= keywordPlainTotal) keywordPlainTotal = lineMax
                }
            }
        }

        val finalAmount = when {
            strongKeywordTotal > 0L -> strongKeywordTotal
            keywordCurrencyTotal > 0L -> keywordCurrencyTotal
            anyCurrencyTotal > 0L -> anyCurrencyTotal
            keywordPlainTotal > 0L -> keywordPlainTotal
            else -> bestFallback
        }
        return merchant to finalAmount
    }

    private fun saveReceiptToInternal(context: Context, sourceUri: Uri): String {
        val dir = File(context.filesDir, "receipts").apply { mkdirs() }
        val outFile = File(dir, "receipt_${System.currentTimeMillis()}.jpg")

        val options = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        context.contentResolver.openInputStream(sourceUri)?.use { stream ->
            BitmapFactory.decodeStream(stream, null, options)
        }
        val maxSide = 1400
        var sampleSize = 1
        while (options.outWidth / sampleSize > maxSide || options.outHeight / sampleSize > maxSide) {
            sampleSize *= 2
        }

        val decodeOpts = BitmapFactory.Options().apply { inSampleSize = sampleSize }
        val bitmap = context.contentResolver.openInputStream(sourceUri)?.use { stream ->
            BitmapFactory.decodeStream(stream, null, decodeOpts)
        } ?: error("Gagal membaca gambar struk.")

        FileOutputStream(outFile).use { fos ->
            bitmap.compress(Bitmap.CompressFormat.JPEG, 84, fos)
        }
        bitmap.recycle()
        return outFile.absolutePath
    }
}
