package com.example.core.util

import android.content.ContentValues
import android.content.Context
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import java.io.File
import java.io.OutputStream

/**
 * Saves exported files into Download/LifeLedger using zero-permission MediaStore.Downloads on API 29+,
 * and falls back cleanly to app-specific external downloads folder on API 24-28.
 */
object LocalDownloadsWriter {
    private const val SUBFOLDER = "LifeLedger"

    fun writeBytes(
        context: Context,
        fileName: String,
        mimeType: String,
        writeContent: (OutputStream) -> Unit
    ): Result<String> = runCatching {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            val resolver = context.contentResolver
            val values = ContentValues().apply {
                put(MediaStore.Downloads.DISPLAY_NAME, fileName)
                put(MediaStore.Downloads.MIME_TYPE, mimeType)
                put(MediaStore.Downloads.RELATIVE_PATH, "${Environment.DIRECTORY_DOWNLOADS}/$SUBFOLDER")
                put(MediaStore.Downloads.IS_PENDING, 1)
            }
            val uri = resolver.insert(MediaStore.Downloads.EXTERNAL_CONTENT_URI, values)
                ?: error("Gagal membuat berkas di folder Download/$SUBFOLDER.")
            try {
                resolver.openOutputStream(uri)?.use { stream ->
                    writeContent(stream)
                    stream.flush()
                } ?: error("Tidak dapat membuka aliran tulis.")
                val doneValues = ContentValues().apply {
                    put(MediaStore.Downloads.IS_PENDING, 0)
                }
                resolver.update(uri, doneValues, null, null)
                "Download/$SUBFOLDER/$fileName"
            } catch (e: Exception) {
                resolver.delete(uri, null, null)
                throw e
            }
        } else {
            val baseDir = context.getExternalFilesDir(Environment.DIRECTORY_DOWNLOADS)
                ?: context.filesDir
            val targetDir = File(baseDir, SUBFOLDER).apply { mkdirs() }
            val targetFile = File(targetDir, fileName)
            targetFile.outputStream().use { stream ->
                writeContent(stream)
                stream.flush()
            }
            targetFile.absolutePath
        }
    }

    fun writeText(
        context: Context,
        fileName: String,
        mimeType: String,
        content: String
    ): Result<String> = writeBytes(context, fileName, mimeType) { stream ->
        stream.write(content.toByteArray(Charsets.UTF_8))
    }
}
