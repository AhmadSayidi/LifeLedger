package com.example.data.import_pulsa

import android.content.Context
import android.net.Uri
import android.util.Xml
import com.example.core.model.PulsaSource
import com.example.data.local.entity.PulsaTransactionEntity
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.xmlpull.v1.XmlPullParser
import java.io.ByteArrayInputStream
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Locale
import java.util.TimeZone
import java.util.zip.ZipInputStream
import kotlin.math.roundToLong

data class PulsaParseResult(
    val sheetName: String,
    val totalDataRows: Int,
    val successRows: List<PulsaTransactionEntity>,
    val skippedNonSuccess: Int,
    val skippedEmptyOrInvalid: Int
)

/**
 * Lightweight, zero-dependency Android XLSX/CSV reader built on java.util.zip + XmlPullParser.
 * Reads sheet "Riwayat Transaksi" (falls back to first worksheet if missing), filters Status == "SUKSES",
 * and stores Excel's 'Harga' column as costPrice (modal) with isPricePending = true for post-import review.
 */
object XlsxPulsaParser {
    const val TARGET_SHEET_NAME = "Riwayat Transaksi"

    suspend fun parseUri(
        context: Context,
        uri: Uri,
        fileName: String,
        importBatchId: String,
        businessAccountId: Long?
    ): Result<PulsaParseResult> = withContext(Dispatchers.IO) {
        runCatching {
            val lower = fileName.lowercase(Locale.ROOT)
            val bytes = context.contentResolver.openInputStream(uri)?.use { it.readBytes() }
                ?: error("Tidak dapat membuka file yang dipilih.")

            if (lower.endsWith(".xlsx") || isZipHeader(bytes)) {
                parseXlsxBytes(bytes, importBatchId, businessAccountId)
            } else {
                parseCsvBytes(bytes, fileName, importBatchId, businessAccountId)
            }
        }
    }

    private fun isZipHeader(bytes: ByteArray): Boolean =
        bytes.size >= 4 &&
            bytes[0] == 0x50.toByte() &&
            bytes[1] == 0x4B.toByte() &&
            bytes[2] == 0x03.toByte() &&
            bytes[3] == 0x04.toByte()

    private fun parseXlsxBytes(
        bytes: ByteArray,
        importBatchId: String,
        businessAccountId: Long?
    ): PulsaParseResult {
        val entries = mutableMapOf<String, ByteArray>()
        ZipInputStream(ByteArrayInputStream(bytes)).use { zis ->
            var entry = zis.nextEntry
            while (entry != null) {
                if (!entry.isDirectory) {
                    val path = entry.name.trimStart('/')
                    if (
                        path == "xl/sharedStrings.xml" ||
                        path == "xl/workbook.xml" ||
                        path == "xl/_rels/workbook.xml.rels" ||
                        path.startsWith("xl/worksheets/")
                    ) {
                        entries[path] = zis.readBytes()
                    }
                }
                zis.closeEntry()
                entry = zis.nextEntry
            }
        }

        val sharedStrings = entries["xl/sharedStrings.xml"]?.let(::parseSharedStrings).orEmpty()
        val sheetPaths = resolveSheetPaths(entries["xl/workbook.xml"], entries["xl/_rels/workbook.xml.rels"])

        val matched = sheetPaths.firstOrNull { (name, _) ->
            name.trim().equals(TARGET_SHEET_NAME, ignoreCase = true)
        } ?: sheetPaths.firstOrNull { (name, _) ->
            name.contains("riwayat", ignoreCase = true) || name.contains("transaksi", ignoreCase = true)
        } ?: sheetPaths.firstOrNull()
            ?: run {
                val fallbackKey = entries.keys.filter { it.startsWith("xl/worksheets/sheet") }.sorted().firstOrNull()
                    ?: error("Tidak ditemukan lembar kerja (sheet) di dalam file XLSX.")
                TARGET_SHEET_NAME to fallbackKey
            }

        val sheetBytes = entries[matched.second]
            ?: error("Sheet '${matched.first}' (${matched.second}) tidak ditemukan dalam arsip XLSX.")

        val rows = parseWorksheetRows(sheetBytes, sharedStrings)
        return mapRowsToPulsaEntities(
            sheetName = matched.first,
            rows = rows,
            importBatchId = importBatchId,
            businessAccountId = businessAccountId
        )
    }

    private fun parseSharedStrings(xmlBytes: ByteArray): List<String> {
        val result = mutableListOf<String>()
        val parser = Xml.newPullParser().apply {
            setFeature(XmlPullParser.FEATURE_PROCESS_NAMESPACES, false)
            setInput(ByteArrayInputStream(xmlBytes), "UTF-8")
        }
        var inSi = false
        var inT = false
        val current = StringBuilder()

        var event = parser.eventType
        while (event != XmlPullParser.END_DOCUMENT) {
            when (event) {
                XmlPullParser.START_TAG -> when (localName(parser.name)) {
                    "si" -> { inSi = true; current.clear() }
                    "t" -> if (inSi) inT = true
                }
                XmlPullParser.TEXT -> if (inSi && inT) current.append(parser.text)
                XmlPullParser.END_TAG -> when (localName(parser.name)) {
                    "t" -> inT = false
                    "si" -> { inSi = false; result.add(current.toString()) }
                }
            }
            event = parser.next()
        }
        return result
    }

    private fun resolveSheetPaths(
        workbookBytes: ByteArray?,
        relsBytes: ByteArray?
    ): List<Pair<String, String>> {
        if (workbookBytes == null) return emptyList()
        val relMap = mutableMapOf<String, String>()
        if (relsBytes != null) {
            val parser = Xml.newPullParser().apply {
                setFeature(XmlPullParser.FEATURE_PROCESS_NAMESPACES, false)
                setInput(ByteArrayInputStream(relsBytes), "UTF-8")
            }
            var event = parser.eventType
            while (event != XmlPullParser.END_DOCUMENT) {
                if (event == XmlPullParser.START_TAG && localName(parser.name) == "Relationship") {
                    val id = parser.getAttributeValue(null, "Id")
                    val target = parser.getAttributeValue(null, "Target")
                    if (!id.isNullOrBlank() && !target.isNullOrBlank()) {
                        val normalized = target.trimStart('/').let {
                            if (it.startsWith("xl/")) it else "xl/$it"
                        }
                        relMap[id] = normalized
                    }
                }
                event = parser.next()
            }
        }

        val sheets = mutableListOf<Pair<String, String>>()
        val parser = Xml.newPullParser().apply {
            setFeature(XmlPullParser.FEATURE_PROCESS_NAMESPACES, false)
            setInput(ByteArrayInputStream(workbookBytes), "UTF-8")
        }
        var idx = 1
        var event = parser.eventType
        while (event != XmlPullParser.END_DOCUMENT) {
            if (event == XmlPullParser.START_TAG && localName(parser.name) == "sheet") {
                val name = parser.getAttributeValue(null, "name") ?: "Sheet$idx"
                val rId = parser.getAttributeValue(null, "r:id")
                    ?: parser.getAttributeValue(null, "id")
                val path = rId?.let { relMap[it] } ?: "xl/worksheets/sheet$idx.xml"
                sheets.add(name to path)
                idx++
            }
            event = parser.next()
        }
        return sheets
    }

    private fun parseWorksheetRows(
        sheetBytes: ByteArray,
        sharedStrings: List<String>
    ): List<List<String>> {
        val rows = mutableListOf<List<String>>()
        val parser = Xml.newPullParser().apply {
            setFeature(XmlPullParser.FEATURE_PROCESS_NAMESPACES, false)
            setInput(ByteArrayInputStream(sheetBytes), "UTF-8")
        }

        var currentRow: MutableMap<Int, String>? = null
        var currentCol = -1
        var currentCellType: String? = null
        var inV = false
        var inInlineT = false
        val textBuf = StringBuilder()

        var event = parser.eventType
        while (event != XmlPullParser.END_DOCUMENT) {
            when (event) {
                XmlPullParser.START_TAG -> when (localName(parser.name)) {
                    "row" -> currentRow = mutableMapOf()
                    "c" -> {
                        val ref = parser.getAttributeValue(null, "r").orEmpty()
                        currentCol = columnRefToIndex(ref).takeIf { it >= 0 }
                            ?: ((currentRow?.keys?.maxOrNull() ?: -1) + 1)
                        currentCellType = parser.getAttributeValue(null, "t")
                        textBuf.clear()
                    }
                    "v" -> inV = true
                    "t" -> if (currentCellType == "inlineStr") inInlineT = true
                }
                XmlPullParser.TEXT -> if (inV || inInlineT) textBuf.append(parser.text)
                XmlPullParser.END_TAG -> when (localName(parser.name)) {
                    "v" -> inV = false
                    "t" -> inInlineT = false
                    "c" -> {
                        val raw = textBuf.toString().trim()
                        val value = when (currentCellType) {
                            "s" -> raw.toIntOrNull()?.let { sharedStrings.getOrNull(it) }.orEmpty()
                            "b" -> if (raw == "1") "TRUE" else "FALSE"
                            else -> raw
                        }
                        if (currentCol >= 0) currentRow?.put(currentCol, value.trim())
                    }
                    "row" -> {
                        val map = currentRow
                        if (map != null && map.isNotEmpty()) {
                            val maxCol = map.keys.maxOrNull() ?: 0
                            val rowList = MutableList(maxCol + 1) { col -> map[col].orEmpty() }
                            if (rowList.any { it.isNotBlank() }) {
                                rows.add(rowList)
                            }
                        }
                        currentRow = null
                    }
                }
            }
            event = parser.next()
        }
        return rows
    }

    private fun parseCsvBytes(
        bytes: ByteArray,
        fileName: String,
        importBatchId: String,
        businessAccountId: Long?
    ): PulsaParseResult {
        val text = String(bytes, Charsets.UTF_8)
        val lines = text.lines().filter { it.isNotBlank() }
        if (lines.isEmpty()) error("File CSV kosong.")
        val delimiter = if (lines.first().count { it == ';' } > lines.first().count { it == ',' }) ';' else ','
        val rows = lines.map { splitCsvLine(it, delimiter) }
        return mapRowsToPulsaEntities(fileName, rows, importBatchId, businessAccountId)
    }

    private fun splitCsvLine(line: String, delimiter: Char): List<String> {
        val out = mutableListOf<String>()
        val buf = StringBuilder()
        var inQuotes = false
        for (ch in line) {
            when {
                ch == '"' -> inQuotes = !inQuotes
                ch == delimiter && !inQuotes -> { out.add(buf.toString().trim()); buf.clear() }
                else -> buf.append(ch)
            }
        }
        out.add(buf.toString().trim())
        return out
    }

    private fun mapRowsToPulsaEntities(
        sheetName: String,
        rows: List<List<String>>,
        importBatchId: String,
        businessAccountId: Long?
    ): PulsaParseResult {
        if (rows.isEmpty()) error("Sheet '$sheetName' tidak memiliki baris data.")

        // Find header row within first 10 rows
        var headerIndex = 0
        for (i in 0 until minOf(rows.size, 10)) {
            val normalized = rows[i].map(::normHeader)
            val hits = listOf("id", "produk", "provider", "harga", "status").count { key ->
                normalized.any { it == key || it.contains(key) }
            }
            if (hits >= 3) {
                headerIndex = i
                break
            }
        }

        val headers = rows[headerIndex].map(::normHeader)
        fun col(vararg candidates: String): Int =
            candidates.firstNotNullOfOrNull { cand ->
                headers.indexOfFirst { it == cand || it.contains(cand) }.takeIf { it >= 0 }
            } ?: -1

        val idCol = col("id transaksi", "id")
        val prodCol = col("produk", "product")
        val provCol = col("provider", "operator")
        val nomCol = col("nominal", "denom")
        val custCol = col("id plgn", "id pelanggan", "plgn")
        val phoneCol = col("no. hp", "no hp", "nomor hp", "hp", "nohp")
        val priceCol = col("harga", "modal", "total")
        val payCol = col("pembayaran", "bayar", "payment")
        val dateCol = col("tanggal", "tgl", "waktu", "date")
        val statusCol = col("status")

        val dataRows = rows.drop(headerIndex + 1)
        val successEntities = mutableListOf<PulsaTransactionEntity>()
        var skippedNonSuccess = 0
        var skippedInvalid = 0

        for ((idx, row) in dataRows.withIndex()) {
            fun get(c: Int): String = if (c in row.indices) row[c].trim() else ""

            val extId = get(idCol)
            val product = get(prodCol)
            val statusRaw = get(statusCol)
            if (extId.isBlank() && product.isBlank()) {
                skippedInvalid++
                continue
            }
            val normalizedStatus = statusRaw.uppercase(Locale.ROOT)
            if (normalizedStatus != "SUKSES" && normalizedStatus != "BERHASIL" && normalizedStatus != "SUCCESS") {
                skippedNonSuccess++
                continue
            }

            val modalPrice = parsePrice(get(priceCol))
            if (modalPrice <= 0L) {
                skippedInvalid++
                continue
            }

            val rawDate = get(dateCol)
            val (epochMillis, displayDate) = parseDateValue(rawDate)

            successEntities.add(
                PulsaTransactionEntity(
                    externalId = extId.ifBlank { "$importBatchId-$idx" },
                    product = product.ifBlank { "Produk Pulsa" },
                    provider = get(provCol).ifBlank { "-" },
                    nominal = get(nomCol).ifBlank { "-" },
                    customerId = get(custCol),
                    phoneNumber = get(phoneCol),
                    price = modalPrice,          // Temporary until user sets selling price in review screen
                    costPrice = modalPrice,      // 'Harga' column stored as Modal
                    isPricePending = true,       // Flagged for post-import review screen
                    isRefunded = false,
                    refundTransactionId = null,
                    paymentMethod = get(payCol).ifBlank { "Server" },
                    transactionDate = epochMillis,
                    rawDateText = displayDate,
                    status = "Sukses",
                    accountId = businessAccountId,
                    importBatchId = importBatchId,
                    source = PulsaSource.EXCEL_IMPORT
                )
            )
        }

        return PulsaParseResult(
            sheetName = sheetName,
            totalDataRows = dataRows.size,
            successRows = successEntities,
            skippedNonSuccess = skippedNonSuccess,
            skippedEmptyOrInvalid = skippedInvalid
        )
    }

    private fun localName(tag: String?): String = tag?.substringAfter(':') ?: ""

    private fun normHeader(h: String): String =
        h.trim().lowercase(Locale.ROOT).replace(Regex("\\s+"), " ")

    private fun columnRefToIndex(ref: String): Int {
        val letters = ref.takeWhile { it.isLetter() }.uppercase(Locale.ROOT)
        if (letters.isEmpty()) return -1
        var index = 0
        for (ch in letters) {
            index = index * 26 + (ch - 'A' + 1)
        }
        return index - 1
    }

    private fun parsePrice(raw: String): Long {
        if (raw.isBlank()) return 0L
        val cleaned = raw
            .replace("Rp", "", ignoreCase = true)
            .replace("IDR", "", ignoreCase = true)
            .replace(" ", "")
            .trim()
        // If Excel stores numeric float like "50250.0"
        cleaned.toDoubleOrNull()?.let { return it.roundToLong().coerceAtLeast(0L) }
        // Handle Indonesian formatted strings like "50.250" or "50.250,00"
        val noDecimal = cleaned.substringBefore(',')
        val digits = noDecimal.filter { it.isDigit() }
        return digits.toLongOrNull() ?: 0L
    }

    private fun parseDateValue(raw: String): Pair<Long, String> {
        val now = System.currentTimeMillis()
        if (raw.isBlank()) return now to ""

        // Excel serial date number (e.g. 45648.34375)
        raw.toDoubleOrNull()?.let { serial ->
            if (serial > 20000.0 && serial < 90000.0) {
                val baseCal = Calendar.getInstance(TimeZone.getTimeZone("Asia/Jakarta")).apply {
                    clear()
                    set(1899, Calendar.DECEMBER, 30, 0, 0, 0)
                }
                val millis = baseCal.timeInMillis + (serial * 86_400_000.0).roundToLong()
                val formatted = SimpleDateFormat("dd/MM/yyyy HH:mm", Locale("in", "ID")).format(millis)
                return millis to formatted
            }
        }

        val patterns = listOf(
            "dd/MM/yyyy HH:mm:ss",
            "dd/MM/yyyy HH:mm",
            "yyyy-MM-dd HH:mm:ss",
            "yyyy-MM-dd HH:mm",
            "dd-MM-yyyy HH:mm:ss",
            "dd-MM-yyyy HH:mm",
            "dd/MM/yyyy",
            "yyyy-MM-dd",
            "dd-MM-yyyy"
        )
        for (pattern in patterns) {
            try {
                val sdf = SimpleDateFormat(pattern, Locale.US).apply { isLenient = true }
                val parsed = sdf.parse(raw)
                if (parsed != null) return parsed.time to raw
            } catch (_: Exception) { }
        }
        return now to raw
    }
}
