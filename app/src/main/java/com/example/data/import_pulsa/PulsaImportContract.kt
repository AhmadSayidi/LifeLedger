package com.example.data.import_pulsa

import android.content.Context
import android.net.Uri
import android.provider.OpenableColumns
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * Expected column mapping contract for Riwayat_Transaksi.XLSX import (Phase 1 scaffold).
 * Phase 2 can plug an XLSX/POI/XML ZIP reader directly into this interface without changing UI.
 */
object PulsaExcelColumns {
    val REQUIRED_HEADERS: List<String> = listOf(
        "ID",
        "Produk",
        "Provider",
        "Nominal",
        "ID Plgn",
        "NO. HP",
        "Harga",
        "Pembayaran",
        "Tanggal",
        "Status"
    )
}

data class PulsaImportPreview(
    val fileName: String,
    val fileSizeBytes: Long,
    val isXlsxFile: Boolean,
    val detectedHeaders: List<String>,
    val rowCountEstimate: Int,
    val notes: String
)

class PulsaImportCoordinator(private val context: Context) {

    suspend fun inspectSelectedFile(uri: Uri): Result<PulsaImportPreview> = withContext(Dispatchers.IO) {
        runCatching {
            var name = "file_terpilih"
            var size = 0L
            context.contentResolver.query(uri, null, null, null, null)?.use { cursor ->
                val nameIndex = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                val sizeIndex = cursor.getColumnIndex(OpenableColumns.SIZE)
                if (cursor.moveToFirst()) {
                    if (nameIndex >= 0) name = cursor.getString(nameIndex) ?: name
                    if (sizeIndex >= 0) size = cursor.getLong(sizeIndex)
                }
            }

            val lower = name.lowercase()
            val isXlsx = lower.endsWith(".xlsx") || lower.endsWith(".xls")
            if (isXlsx) {
                PulsaImportPreview(
                    fileName = name,
                    fileSizeBytes = size,
                    isXlsxFile = true,
                    detectedHeaders = PulsaExcelColumns.REQUIRED_HEADERS,
                    rowCountEstimate = 0,
                    notes = "File Excel terdeteksi dan siap dipetakan ke 10 kolom tabel Bisnis Pulsa. " +
                        "Parser XLSX otomatis akan diaktifkan pada Tahap 2."
                )
            } else {
                val lines = context.contentResolver.openInputStream(uri)?.use { stream ->
                    stream.bufferedReader(Charsets.UTF_8).readLines()
                }.orEmpty()
                val headers = lines.firstOrNull()
                    ?.split(',', ';')
                    ?.map { it.trim().removeSurrounding("\"") }
                    ?.filter { it.isNotEmpty() }
                    .orEmpty()
                PulsaImportPreview(
                    fileName = name,
                    fileSizeBytes = size,
                    isXlsxFile = false,
                    detectedHeaders = headers.ifEmpty { PulsaExcelColumns.REQUIRED_HEADERS },
                    rowCountEstimate = (lines.size - 1).coerceAtLeast(0),
                    notes = if (headers.isNotEmpty()) {
                        "Header berhasil dibaca. Verifikasi kecocokan 10 kolom sebelum impor penuh di Tahap 2."
                    } else {
                        "Format file belum berisi baris header yang terbaca."
                    }
                )
            }
        }
    }
}
