package com.example.ui.activity

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.core.model.HabitTargetPeriod
import com.example.data.local.entity.HabitEntity

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun HabitEditDialog(
    habit: HabitEntity,
    onSave: (name: String, description: String, targetPeriod: String, targetCount: Int) -> Unit,
    onDismiss: () -> Unit
) {
    var name by remember(habit.id) { mutableStateOf(habit.name) }
    var description by remember(habit.id) { mutableStateOf(habit.description) }
    var period by remember(habit.id) {
        mutableStateOf(
            HabitTargetPeriod.entries.firstOrNull { it.name == habit.targetPeriod }
                ?: HabitTargetPeriod.DAILY
        )
    }
    var targetCountText by remember(habit.id) {
        mutableStateOf(habit.targetCount.coerceAtLeast(1).toString())
    }
    val targetCount = (targetCountText.toIntOrNull() ?: 0)

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Edit Rutinitas") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text("Nama Rutinitas") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("edit_habit_name")
                )
                OutlinedTextField(
                    value = description,
                    onValueChange = { description = it },
                    label = { Text("Deskripsi singkat") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("edit_habit_desc")
                )
                Text("Periode Target", style = MaterialTheme.typography.labelMedium)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    HabitTargetPeriod.entries.forEach { p ->
                        FilterChip(
                            selected = period == p,
                            onClick = { period = p },
                            label = { Text(p.label) },
                            modifier = Modifier.testTag("edit_habit_period_${p.name.lowercase()}")
                        )
                    }
                }
                OutlinedTextField(
                    value = targetCountText,
                    onValueChange = { targetCountText = it.filter(Char::isDigit) },
                    label = { Text("Target Frekuensi (kali per ${period.unitLabel})") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("edit_habit_target_count")
                )
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    onSave(name.trim(), description.trim(), period.name, targetCount.coerceAtLeast(1))
                },
                enabled = name.isNotBlank() && targetCount >= 1,
                modifier = Modifier.testTag("edit_habit_save")
            ) {
                Text("Simpan")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Batal") }
        }
    )
}
