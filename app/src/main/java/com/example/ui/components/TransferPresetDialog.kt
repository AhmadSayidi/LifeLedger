package com.example.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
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
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.core.model.TransferLabel
import com.example.core.util.formatRupiah
import com.example.data.local.entity.AccountEntity
import com.example.data.local.entity.TransferPresetEntity

fun formatAdminFeeBadge(adminFeeType: String, adminFeeValue: Double): String {
    if (adminFeeValue <= 0.0) return "Tanpa ADM"
    return if (adminFeeType == "PERCENT") {
        val text = if (adminFeeValue % 1.0 == 0.0) adminFeeValue.toInt().toString() else adminFeeValue.toString()
        "+$text%"
    } else {
        "+${formatRupiah(adminFeeValue.toLong())}"
    }
}

@Composable
fun TransferPresetManagerDialog(
    presets: List<TransferPresetEntity>,
    accounts: List<AccountEntity>,
    initialEditing: TransferPresetEntity? = null,
    onSave: (TransferPresetEntity) -> Unit,
    onDelete: (Long) -> Unit,
    onDismiss: () -> Unit
) {
    var editingPreset by remember { mutableStateOf(initialEditing) }
    var showForm by remember { mutableStateOf(initialEditing != null) }
    var pendingDelete by remember { mutableStateOf<TransferPresetEntity?>(null) }

    val accountMap = remember(accounts) { accounts.associateBy { it.id } }

    if (showForm) {
        TransferPresetEditorDialog(
            preset = editingPreset,
            accounts = accounts,
            onSave = { saved ->
                onSave(saved)
                showForm = false
                editingPreset = null
                if (initialEditing != null) onDismiss()
            },
            onDismiss = {
                showForm = false
                editingPreset = null
                if (initialEditing != null) onDismiss()
            }
        )
        return
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Kelola Preset Transfer") },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 360.dp)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text(
                    "Simpan kombinasi rekening asal, tujuan, label, dan biaya admin agar transfer berulang cukup sekali ketuk.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                if (presets.isEmpty()) {
                    Text(
                        "Belum ada preset transfer.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(vertical = 8.dp)
                    )
                } else {
                    presets.forEach { preset ->
                        val fromName = preset.fromAccountId?.let { accountMap[it]?.name } ?: "Otomatis"
                        val toName = preset.toAccountId?.let { accountMap[it]?.name } ?: "Otomatis"
                        Surface(
                            shape = MaterialTheme.shapes.medium,
                            color = MaterialTheme.colorScheme.surfaceContainerLow,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 12.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(preset.name, style = MaterialTheme.typography.titleSmall)
                                    Text(
                                        "${preset.transferLabel.label} • ${formatAdminFeeBadge(preset.adminFeeType, preset.adminFeeValue)}",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.primary
                                    )
                                    Text(
                                        "$fromName → $toName",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                IconButton(
                                    onClick = {
                                        editingPreset = preset
                                        showForm = true
                                    },
                                    modifier = Modifier.testTag("preset_edit_btn_${preset.id}")
                                ) {
                                    Icon(Icons.Outlined.Edit, contentDescription = "Edit preset", modifier = Modifier.size(18.dp))
                                }
                                IconButton(
                                    onClick = { pendingDelete = preset },
                                    modifier = Modifier.testTag("preset_delete_btn_${preset.id}")
                                ) {
                                    Icon(
                                        Icons.Outlined.DeleteOutline,
                                        contentDescription = "Hapus preset",
                                        tint = MaterialTheme.colorScheme.error,
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                            }
                        }
                    }
                }
                Spacer(Modifier.height(4.dp))
                OutlinedButton(
                    onClick = {
                        editingPreset = null
                        showForm = true
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("preset_add_new_btn")
                ) {
                    Icon(Icons.Outlined.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Tambah Preset Baru")
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) { Text("Selesai") }
        }
    )

    pendingDelete?.let { preset ->
        AlertDialog(
            onDismissRequest = { pendingDelete = null },
            title = { Text("Hapus preset \"${preset.name}\"?") },
            text = { Text("Preset ini akan dihapus dari tombol pintas Transfer.") },
            confirmButton = {
                Button(
                    onClick = {
                        onDelete(preset.id)
                        pendingDelete = null
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error)
                ) { Text("Hapus") }
            },
            dismissButton = {
                TextButton(onClick = { pendingDelete = null }) { Text("Batal") }
            }
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun TransferPresetEditorDialog(
    preset: TransferPresetEntity?,
    accounts: List<AccountEntity>,
    onSave: (TransferPresetEntity) -> Unit,
    onDismiss: () -> Unit
) {
    var name by remember(preset?.id) { mutableStateOf(preset?.name.orEmpty()) }
    var transferLabel by remember(preset?.id) { mutableStateOf(preset?.transferLabel ?: TransferLabel.SUNTIK_MODAL) }
    var fromAccountId by remember(preset?.id) { mutableStateOf(preset?.fromAccountId) }
    var toAccountId by remember(preset?.id) { mutableStateOf(preset?.toAccountId) }
    var adminFeeType by remember(preset?.id) { mutableStateOf(preset?.adminFeeType ?: "PERCENT") }
    var adminValueText by remember(preset?.id) {
        mutableStateOf(
            when {
                preset == null -> "0.7"
                preset.adminFeeValue <= 0.0 -> ""
                preset.adminFeeType == "FIXED" -> preset.adminFeeValue.toLong().toString()
                preset.adminFeeValue % 1.0 == 0.0 -> preset.adminFeeValue.toInt().toString()
                else -> preset.adminFeeValue.toString()
            }
        )
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (preset == null) "Tambah Preset Transfer" else "Edit Preset Transfer") },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text("Nama Preset") },
                    placeholder = { Text("mis. Top-Up Agen Pulsa (+0.7%)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("preset_name_input")
                )

                Text("Label Transfer", style = MaterialTheme.typography.labelMedium)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    TransferLabel.entries.forEach { lbl ->
                        FilterChip(
                            selected = transferLabel == lbl,
                            onClick = { transferLabel = lbl },
                            label = { Text(lbl.label) }
                        )
                    }
                }

                Text("Rekening Asal (Default)", style = MaterialTheme.typography.labelMedium)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    FilterChip(
                        selected = fromAccountId == null,
                        onClick = { fromAccountId = null },
                        label = { Text("Otomatis") }
                    )
                    accounts.forEach { acc ->
                        FilterChip(
                            selected = fromAccountId == acc.id,
                            onClick = { fromAccountId = acc.id },
                            label = { Text(acc.name) }
                        )
                    }
                }

                Text("Rekening Tujuan (Default)", style = MaterialTheme.typography.labelMedium)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    FilterChip(
                        selected = toAccountId == null,
                        onClick = { toAccountId = null },
                        label = { Text("Otomatis") }
                    )
                    accounts.forEach { acc ->
                        FilterChip(
                            selected = toAccountId == acc.id,
                            onClick = { toAccountId = acc.id },
                            label = { Text(acc.name) }
                        )
                    }
                }

                Text("Biaya Admin", style = MaterialTheme.typography.labelMedium)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    FilterChip(
                        selected = adminFeeType == "PERCENT",
                        onClick = { adminFeeType = "PERCENT" },
                        label = { Text("Persen (%)") }
                    )
                    FilterChip(
                        selected = adminFeeType == "FIXED",
                        onClick = { adminFeeType = "FIXED" },
                        label = { Text("Nominal (Rp)") }
                    )
                }
                OutlinedTextField(
                    value = adminValueText,
                    onValueChange = { input ->
                        adminValueText = if (adminFeeType == "PERCENT") {
                            input.filter { it.isDigit() || it == '.' || it == ',' }
                        } else {
                            input.filter(Char::isDigit)
                        }
                    },
                    label = { Text(if (adminFeeType == "PERCENT") "Nilai Admin (%) — mis. 0.7" else "Nilai Admin (Rp)") },
                    keyboardOptions = KeyboardOptions(
                        keyboardType = if (adminFeeType == "PERCENT") KeyboardType.Decimal else KeyboardType.Number
                    ),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("preset_admin_input")
                )
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val value = adminValueText.replace(',', '.').toDoubleOrNull()?.coerceAtLeast(0.0) ?: 0.0
                    onSave(
                        TransferPresetEntity(
                            id = preset?.id ?: 0L,
                            name = name.trim(),
                            transferLabel = transferLabel,
                            fromAccountId = fromAccountId,
                            toAccountId = toAccountId,
                            adminFeeType = adminFeeType,
                            adminFeeValue = value,
                            sortOrder = preset?.sortOrder ?: 0,
                            createdAt = preset?.createdAt ?: System.currentTimeMillis()
                        )
                    )
                },
                enabled = name.isNotBlank(),
                modifier = Modifier.testTag("preset_save_btn")
            ) { Text("Simpan") }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Batal") }
        }
    )
}
