package com.example.data.export

import android.content.Context
import android.net.Uri
import com.example.core.util.LocalDownloadsWriter
import com.example.data.local.entity.JournalEntryEntity
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

object JournalTextExporter {

    suspend fun export(
        context: Context,
        entries: List<JournalEntryEntity>,
        labelSlug: String, // e.g. "2026-12" or "semua"
        asMarkdown: Boolean
    ): Result<String> = withContext(Dispatchers.IO) {
        val sorted = entries.sortedBy { it.entryDate }
        val ext = if (asMarkdown) "md" else "txt"
        val mime = if (asMarkdown) "text/markdown" else "text/plain"
        val fileName = "lifeledger_jurnal_${labelSlug}.$ext"

        val content = buildString {
            if (asMarkdown) {
                appendLine("# Jurnal LifeLedger ($labelSlug)")
                appendLine()
                sorted.forEach { entry ->
                    appendLine("## ${entry.entryDate} — ${entry.title}")
                    if (entry.moodLevel != null) appendLine("Mood: ${entry.moodLevel}")
                    if (entry.tags.isNotBlank()) appendLine("Tags: ${entry.tags}")
                    if (entry.gratitudeNote.isNotBlank()) appendLine("Syukur: ${entry.gratitudeNote}")
                    appendLine()
                    appendLine(entry.content.trim())
                    appendLine()
                    appendLine("---")
                    appendLine()
                }
            } else {
                appendLine("JURNAL LIFELEDGER ($labelSlug)")
                appendLine("================================")
                appendLine()
                sorted.forEach { entry ->
                    appendLine("=== ${entry.entryDate} | ${entry.title} ===")
                    if (entry.moodLevel != null) appendLine("Mood: ${entry.moodLevel}")
                    if (entry.tags.isNotBlank()) appendLine("Tags: ${entry.tags}")
                    if (entry.gratitudeNote.isNotBlank()) appendLine("Syukur: ${entry.gratitudeNote}")
                    appendLine()
                    appendLine(entry.content.trim())
                    appendLine()
                }
            }
        }
        LocalDownloadsWriter.writeText(context, fileName, mime, content)
    }

    suspend fun importFromUri(context: Context, uri: Uri): Result<List<JournalEntryEntity>> =
        withContext(Dispatchers.IO) {
            runCatching {
                val raw = context.contentResolver.openInputStream(uri)?.use { stream ->
                    stream.bufferedReader(Charsets.UTF_8).readText()
                } ?: error("Tidak dapat membaca berkas jurnal.")
                parse(raw)
            }
        }

    fun parse(rawText: String): List<JournalEntryEntity> {
        val headerRegexMd = Regex("""^##\s+(\d{4}-\d{2}-\d{2})\s*[—\-|]\s*(.+)$""")
        val headerRegexTxt = Regex("""^===\s*(\d{4}-\d{2}-\d{2})\s*\|\s*(.+?)\s*===$""")

        val results = mutableListOf<JournalEntryEntity>()
        var currentDate: String? = null
        var currentTitle = ""
        var currentMood: Int? = null
        var currentTags = ""
        var currentGratitude = ""
        val bodyLines = mutableListOf<String>()

        fun flush() {
            val d = currentDate ?: return
            val body = bodyLines.joinToString("\n").trim().trimEnd('-').trim()
            if (body.isNotBlank() || currentTitle.isNotBlank()) {
                results += JournalEntryEntity(
                    entryDate = d,
                    title = currentTitle.trim().ifBlank { "Refleksi $d" },
                    content = body,
                    gratitudeNote = currentGratitude.trim(),
                    moodLevel = currentMood,
                    tags = currentTags.trim()
                )
            }
            currentDate = null
            currentTitle = ""
            currentMood = null
            currentTags = ""
            currentGratitude = ""
            bodyLines.clear()
        }

        rawText.lineSequence().forEach { line ->
            val trimmed = line.trimEnd()
            val mdMatch = headerRegexMd.matchEntire(trimmed)
            val txtMatch = headerRegexTxt.matchEntire(trimmed)
            val match = mdMatch ?: txtMatch
            if (match != null) {
                flush()
                currentDate = match.groupValues[1]
                currentTitle = match.groupValues[2]
            } else if (currentDate != null) {
                when {
                    trimmed == "---" -> Unit
                    trimmed.startsWith("Mood:") && bodyLines.isEmpty() -> {
                        currentMood = trimmed.removePrefix("Mood:").trim().toIntOrNull()?.coerceIn(1, 5)
                    }
                    trimmed.startsWith("Tags:") && bodyLines.isEmpty() -> {
                        currentTags = trimmed.removePrefix("Tags:").trim()
                    }
                    trimmed.startsWith("Syukur:") && bodyLines.isEmpty() -> {
                        currentGratitude = trimmed.removePrefix("Syukur:").trim()
                    }
                    else -> bodyLines += trimmed
                }
            }
        }
        flush()
        return results
    }
}
