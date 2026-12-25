package com.example.ui.journal

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.outlined.KeyboardArrowRight
import androidx.compose.material.icons.outlined.Book
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Save
import androidx.compose.material.icons.outlined.Share
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.material.icons.outlined.MoreVert
import androidx.compose.material3.Button
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import com.example.data.local.entity.JournalEntryEntity
import com.example.data.social.ShareableAppCard
import com.example.data.social.SocialConstants
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.core.util.isoDateToDisplay
import com.example.core.util.isoDateToShort
import com.example.core.util.moodEmojiAndLabel
import com.example.core.util.shiftIsoDate
import com.example.core.util.todayIsoDate
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.LedgerCard
import com.example.ui.components.SectionHeader
import com.example.ui.components.StatusPill
import com.example.ui.state.MainUiState

@Composable
fun JournalScreen(
    state: MainUiState,
    onSaveJournal: (
        existingId: Long,
        entryDate: String,
        title: String,
        content: String,
        gratitudeNote: String,
        moodLevel: Int?,
        tags: String
    ) -> Unit,
    onDeleteJournal: (Long) -> Unit,
    onExportJournals: (entries: List<JournalEntryEntity>, labelSlug: String, asMarkdown: Boolean) -> Unit,
    onImportJournals: (Uri) -> Unit,
    onDismissTip: () -> Unit = {},
    onShareCard: (ShareableAppCard?) -> Unit = {},
    modifier: Modifier = Modifier
) {
    var selectedDate by remember { mutableStateOf(todayIsoDate()) }
    var menuExpanded by remember { mutableStateOf(false) }
    val currentMonthKey = selectedDate.take(7)
    val monthEntries = remember(state.life.journals, currentMonthKey) {
        state.life.journals.filter { it.entryDate.startsWith(currentMonthKey) }
    }
    val importLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) onImportJournals(uri)
    }
    val currentEntry = state.life.journals.firstOrNull { it.entryDate == selectedDate }

    var title by remember { mutableStateOf("") }
    var content by remember { mutableStateOf("") }
    var gratitude by remember { mutableStateOf("") }
    var tags by remember { mutableStateOf("") }
    var selectedMood by remember { mutableStateOf<Int?>(4) }

    LaunchedEffect(selectedDate, currentEntry?.id, currentEntry?.updatedAt) {
        title = currentEntry?.title.orEmpty()
        content = currentEntry?.content.orEmpty()
        gratitude = currentEntry?.gratitudeNote.orEmpty()
        tags = currentEntry?.tags.orEmpty()
        selectedMood = currentEntry?.moodLevel ?: 4
    }

    Box(modifier = modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 680.dp),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 140.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            if (!state.prefs.tooltipJournalSeen) {
                item {
                    com.example.ui.components.OnboardingTipBanner(
                        visible = true,
                        title = "Tips Jurnal",
                        message = "Semua catatan tersimpan aman di perangkat. Gunakan menu titik tiga (⋮) untuk export atau import jurnal .txt / .md.",
                        onDismiss = onDismissTip,
                        testTag = "tooltip_journal"
                    )
                }
            }
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Jurnal Harian",
                            style = MaterialTheme.typography.headlineSmall,
                            color = MaterialTheme.colorScheme.onBackground
                        )
                        Text(
                            text = "Ruang refleksi pribadi tersimpan lokal per tanggal",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Box {
                        IconButton(
                            onClick = { menuExpanded = true },
                            modifier = Modifier.testTag("journal_menu_button")
                        ) {
                            Icon(Icons.Outlined.MoreVert, contentDescription = "Menu export dan import jurnal")
                        }
                        DropdownMenu(
                            expanded = menuExpanded,
                            onDismissRequest = { menuExpanded = false }
                        ) {
                            DropdownMenuItem(
                                text = { Text("Export Bulan Ini (.txt)") },
                                onClick = {
                                    menuExpanded = false
                                    onExportJournals(monthEntries, currentMonthKey, false)
                                }
                            )
                            DropdownMenuItem(
                                text = { Text("Export Bulan Ini (.md)") },
                                onClick = {
                                    menuExpanded = false
                                    onExportJournals(monthEntries, currentMonthKey, true)
                                }
                            )
                            DropdownMenuItem(
                                text = { Text("Export Semua (.txt)") },
                                onClick = {
                                    menuExpanded = false
                                    onExportJournals(state.life.journals, "semua", false)
                                }
                            )
                            DropdownMenuItem(
                                text = { Text("Export Semua (.md)") },
                                onClick = {
                                    menuExpanded = false
                                    onExportJournals(state.life.journals, "semua", true)
                                }
                            )
                            HorizontalDivider()
                            DropdownMenuItem(
                                text = { Text("Import (.txt / .md)") },
                                onClick = {
                                    menuExpanded = false
                                    importLauncher.launch(arrayOf("text/plain", "text/markdown", "*/*"))
                                }
                            )
                        }
                    }
                }
            }

            // Date selector card
            item {
                LedgerCard(
                    containerColor = MaterialTheme.colorScheme.primaryContainer,
                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 6.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        IconButton(
                            onClick = { selectedDate = shiftIsoDate(selectedDate, -1) },
                            modifier = Modifier.testTag("journal_prev_day")
                        ) {
                            Icon(Icons.AutoMirrored.Outlined.KeyboardArrowLeft, contentDescription = "Hari sebelumnya")
                        }
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Text(
                                text = isoDateToDisplay(selectedDate),
                                style = MaterialTheme.typography.titleSmall,
                                color = MaterialTheme.colorScheme.onPrimaryContainer
                            )
                            Text(
                                text = if (selectedDate == todayIsoDate()) "Hari Ini" else selectedDate,
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.75f)
                            )
                        }
                        IconButton(
                            onClick = { selectedDate = shiftIsoDate(selectedDate, 1) },
                            modifier = Modifier.testTag("journal_next_day")
                        ) {
                            Icon(Icons.AutoMirrored.Outlined.KeyboardArrowRight, contentDescription = "Hari berikutnya")
                        }
                    }
                }
            }

            // Editor card
            item {
                LedgerCard(contentPadding = PaddingValues(16.dp)) {
                    Text("Mood Refleksi", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Spacer(Modifier.height(6.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        (1..5).forEach { level ->
                            val (emoji, _) = moodEmojiAndLabel(level)
                            FilterChip(
                                selected = selectedMood == level,
                                onClick = { selectedMood = level },
                                label = { Text(emoji) },
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }
                    Spacer(Modifier.height(12.dp))
                    OutlinedTextField(
                        value = title,
                        onValueChange = { title = it },
                        label = { Text("Judul refleksi") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth().testTag("journal_title_input")
                    )
                    Spacer(Modifier.height(10.dp))
                    OutlinedTextField(
                        value = content,
                        onValueChange = { content = it },
                        label = { Text("Ceritakan harimu...") },
                        minLines = 4,
                        maxLines = 8,
                        modifier = Modifier.fillMaxWidth().testTag("journal_content_input")
                    )
                    Spacer(Modifier.height(10.dp))
                    OutlinedTextField(
                        value = gratitude,
                        onValueChange = { gratitude = it },
                        label = { Text("Hal yang disyukuri (opsional)") },
                        minLines = 2,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Spacer(Modifier.height(10.dp))
                    OutlinedTextField(
                        value = tags,
                        onValueChange = { tags = it },
                        label = { Text("Tag (pisahkan dengan koma)") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Spacer(Modifier.height(14.dp))
                    Button(
                        onClick = {
                            onSaveJournal(
                                currentEntry?.id ?: 0L,
                                selectedDate,
                                title,
                                content,
                                gratitude,
                                selectedMood,
                                tags
                            )
                        },
                        enabled = content.isNotBlank() || title.isNotBlank(),
                        modifier = Modifier.fillMaxWidth().testTag("journal_save_button")
                    ) {
                        Icon(Icons.Outlined.Save, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(8.dp))
                        Text(if (currentEntry == null) "Simpan Jurnal" else "Perbarui Jurnal")
                    }
                }
            }

            item { SectionHeader(title = "Arsip Jurnal (${state.life.journals.size})") }
            if (state.life.journals.isEmpty()) {
                item {
                    EmptyStateCard(
                        icon = Icons.Outlined.Book,
                        title = "Belum ada entri tersimpan",
                        subtitle = "Tulisan refleksi harian Anda akan muncul di sini."
                    )
                }
            } else {
                items(state.life.journals, key = { "j_${it.id}" }) { entry ->
                    LedgerCard(
                        onClick = { selectedDate = entry.entryDate },
                        containerColor = if (entry.entryDate == selectedDate) {
                            MaterialTheme.colorScheme.secondaryContainer
                        } else {
                            MaterialTheme.colorScheme.surfaceContainerLowest
                        }
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.Top,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                                    StatusPill(
                                        text = isoDateToShort(entry.entryDate),
                                        textColor = MaterialTheme.colorScheme.primary,
                                        containerColor = MaterialTheme.colorScheme.primaryContainer
                                    )
                                    entry.moodLevel?.let { lvl ->
                                        Text(moodEmojiAndLabel(lvl).first)
                                    }
                                }
                                Spacer(Modifier.height(6.dp))
                                Text(entry.title, style = MaterialTheme.typography.titleSmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                Spacer(Modifier.height(2.dp))
                                Text(
                                    text = entry.content,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            Row {
                                IconButton(
                                    onClick = {
                                        val moodPart = entry.moodLevel?.let { lvl ->
                                            val (e, l) = moodEmojiAndLabel(lvl)
                                            "$e $l"
                                        } ?: ""
                                        onShareCard(
                                            ShareableAppCard(
                                                category = SocialConstants.APP_CARD_JOURNAL,
                                                title = entry.title.ifBlank { "Jurnal ${isoDateToShort(entry.entryDate)}" },
                                                subtitle = entry.content.trim().take(120).ifBlank { entry.gratitudeNote.take(120) },
                                                metricText = listOf(isoDateToShort(entry.entryDate), moodPart)
                                                    .filter { it.isNotBlank() }
                                                    .joinToString(" • ")
                                            )
                                        )
                                    },
                                    modifier = Modifier.testTag("journal_share_${entry.id}")
                                ) {
                                    Icon(Icons.Outlined.Share, contentDescription = "Bagikan cuplikan jurnal", modifier = Modifier.size(18.dp))
                                }
                                IconButton(onClick = { onDeleteJournal(entry.id) }) {
                                    Icon(Icons.Outlined.DeleteOutline, contentDescription = "Hapus entri", modifier = Modifier.size(18.dp))
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
