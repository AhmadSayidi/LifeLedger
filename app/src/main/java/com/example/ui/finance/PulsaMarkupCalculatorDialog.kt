package com.example.ui.finance

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.core.util.formatRupiah
import com.example.ui.components.LedgerCard
import com.example.ui.theme.LocalSemanticColors
import com.example.ui.theme.MoneyMediumStyle
import java.util.Locale
import kotlin.math.ceil
import kotlin.math.roundToLong

private data class MarkupSuggestion(
    val label: String,
    val sellPrice: Long,
    val profit: Long,
    val marginPct: Double
)

@Composable
fun PulsaMarkupCalculatorDialog(
    onCopied: (Long) -> Unit,
    onDismiss: () -> Unit
) {
    val semantic = LocalSemanticColors.current
    val clipboard = LocalClipboardManager.current
    var modalInput by remember { mutableStateOf("") }
    val modal = modalInput.filter(Char::isDigit).toLongOrNull() ?: 0L

    val suggestions = remember(modal) {
        if (modal <= 0L) emptyList()
        else {
            val plus2k = modal + 2_000L
            val plus3k = modal + 3_000L
            val plus5Pct = (modal * 1.05).roundToLong()
            val rounded1k = ((ceil(modal.toDouble() / 1_000.0)).toLong() * 1_000L).let {
                if (it <= modal) it + 1_000L else it
            }
            listOf(
                "+Rp 2.000" to plus2k,
                "+Rp 3.000" to plus3k,
                "+5%" to plus5Pct,
                "Bulatkan ke Ribuan" to rounded1k
            ).map { (label, sell) ->
                val profit = sell - modal
                val pct = if (modal > 0L) (profit.toDouble() / modal.toDouble()) * 100.0 else 0.0
                MarkupSuggestion(label, sell, profit, pct)
            }
        }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Kalkulator Harga Jual Pulsa") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = modalInput,
                    onValueChange = { modalInput = it.filter(Char::isDigit) },
                    label = { Text("Harga Modal (Rp)") },
                    placeholder = { Text("mis. 10150") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("pulsa_markup_modal_input")
                )

                if (suggestions.isEmpty()) {
                    Text(
                        text = "Ketik harga modal untuk melihat rekomendasi harga jual cepat dan estimasi laba bersih.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                } else {
                    suggestions.forEach { rec ->
                        LedgerCard(
                            containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 10.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(rec.label, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary)
                                    Text(
                                        text = formatRupiah(rec.sellPrice),
                                        style = MoneyMediumStyle.copy(fontWeight = FontWeight.Bold)
                                    )
                                    Text(
                                        text = "Laba ${formatRupiah(rec.profit)} (${String.format(Locale.US, "%.1f%%", rec.marginPct)})",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = semantic.income
                                    )
                                }
                                IconButton(
                                    onClick = {
                                        clipboard.setText(AnnotatedString(rec.sellPrice.toString()))
                                        onCopied(rec.sellPrice)
                                    }
                                ) {
                                    Icon(
                                        Icons.Outlined.ContentCopy,
                                        contentDescription = "Salin harga jual",
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) { Text("Tutup") }
        }
    )
}
