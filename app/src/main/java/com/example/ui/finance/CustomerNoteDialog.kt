package com.example.ui.finance

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.StickyNote2
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.core.util.sanitizeIndonesianPhone
import com.example.data.local.entity.CustomerNoteEntity

fun findCustomerNote(
    notes: List<CustomerNoteEntity>,
    displayName: String,
    phoneNumber: String
): CustomerNoteEntity? {
    val cleanPhone = sanitizeIndonesianPhone(phoneNumber)
    if (cleanPhone.isNotBlank()) {
        val byPhone = notes.firstOrNull { it.customerKey == "ph:$cleanPhone" }
        if (byPhone != null) return byPhone
    }
    val normName = displayName.trim().lowercase()
    if (normName.isNotBlank()) {
        return notes.firstOrNull { it.customerKey == "nm:$normName" }
    }
    return null
}

@Composable
fun CustomerNoteBadge(
    noteText: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(8.dp),
        color = MaterialTheme.colorScheme.secondaryContainer,
        modifier = modifier
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                imageVector = Icons.Outlined.StickyNote2,
                contentDescription = "Catatan pelanggan",
                tint = MaterialTheme.colorScheme.onSecondaryContainer,
                modifier = Modifier.size(13.dp)
            )
            Spacer(Modifier.width(4.dp))
            Text(
                text = noteText,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSecondaryContainer,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
fun CustomerNoteDialog(
    displayName: String,
    phoneNumber: String,
    existingNote: String,
    onSave: (note: String) -> Unit,
    onDismiss: () -> Unit
) {
    var text by remember(existingNote) { mutableStateOf(existingNote) }
    val targetLabel = buildString {
        if (displayName.isNotBlank()) append(displayName.trim())
        if (phoneNumber.isNotBlank()) {
            if (isNotEmpty()) append(" • ")
            append(phoneNumber.trim())
        }
    }.ifBlank { "Pelanggan" }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Catatan Cepat Pelanggan") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = targetLabel,
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                OutlinedTextField(
                    value = text,
                    onValueChange = { text = it },
                    label = { Text("Catatan singkat") },
                    placeholder = { Text("mis. Biasa bayar Jumat, langganan paket 15GB") },
                    minLines = 2,
                    maxLines = 4,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("customer_note_input")
                )
                if (existingNote.isNotBlank()) {
                    TextButton(
                        onClick = { onSave("") },
                        modifier = Modifier.testTag("customer_note_clear_btn")
                    ) {
                        Text("Hapus Catatan", color = MaterialTheme.colorScheme.error)
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = { onSave(text) },
                modifier = Modifier.testTag("customer_note_save_btn")
            ) {
                Text("Simpan")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Batal") }
        }
    )
}
