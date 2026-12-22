package com.example.data.import_pulsa

import android.content.Context
import android.net.Uri
import android.provider.OpenableColumns
import com.example.data.local.entity.PulsaTransactionEntity
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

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

data class PulsaImportReport(
    val fileName: String,
    val sheetName: String,
    val totalDataRows: Int,
    val importedCount: Int,
    val skippedNonSuccess: Int,
    val skippedDuplicates: Int,
    val skippedInvalid: Int,
    val importedItems: List<PulsaTransactionEntity>
)

class PulsaImportCoordinator(private val context: Context) {

    suspend fun parseExcelFile(
        uri: Uri,
        existingExternalIds: Set<String>,
        businessAccountId: Long?
    ): Result<PulsaImportReport> = withContext(Dispatchers.IO) {
        runCatching {
            val fileName = resolveFileName(uri)
            val batchId = "IMP-${System.currentTimeMillis() % 1_000_000}"
            val parsed = XlsxPulsaParser.parseUri(
                context = context,
                uri = uri,
                fileName = fileName,
                importBatchId = batchId,
                businessAccountId = businessAccountId
            ).getOrThrow()

            val uniqueNew = mutableListOf<PulsaTransactionEntity>()
            val seen = existingExternalIds.map { it.trim().lowercase() }.toMutableSet()
            var duplicates = 0

            for (item in parsed.successRows) {
                val key = item.externalId.trim().lowercase()
                if (key in seen) {
                    duplicates++
                } else {
                    seen.add(key)
                    uniqueNew.add(item)
                }
            }

            PulsaImportReport(
                fileName = fileName,
                sheetName = parsed.sheetName,
                totalDataRows = parsed.totalDataRows,
                importedCount = uniqueNew.size,
                skippedNonSuccess = parsed.skippedNonSuccess,
                skippedDuplicates = duplicates,
                skippedInvalid = parsed.skippedEmptyOrInvalid,
                importedItems = uniqueNew
            )
        }
    }

    private fun resolveFileName(uri: Uri): String {
        var name = "Riwayat_Transaksi.XLSX"
        context.contentResolver.query(uri, null, null, null, null)?.use { cursor ->
            val idx = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
            if (cursor.moveToFirst() && idx >= 0) {
                name = cursor.getString(idx) ?: name
            }
        }
        return name
    }
}
