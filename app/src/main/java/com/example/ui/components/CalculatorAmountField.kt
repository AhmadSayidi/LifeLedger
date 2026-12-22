package com.example.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.Backspace
import androidx.compose.material.icons.outlined.Calculate
import androidx.compose.material.icons.outlined.KeyboardArrowDown
import androidx.compose.material.icons.outlined.KeyboardArrowUp
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.core.util.MoneyExpressionEvaluator
import com.example.core.util.formatRupiah
import com.example.ui.theme.MoneyHeroStyle
import com.example.ui.theme.MoneySmallStyle

/**
 * Interactive nominal input field with an embedded Sage-themed calculator numpad (+, -, ×, ÷, =, 000).
 */
@Composable
fun CalculatorAmountField(
    expression: String,
    onExpressionChange: (String) -> Unit,
    label: String = "Nominal (Rp)",
    initiallyExpanded: Boolean = true,
    modifier: Modifier = Modifier
) {
    var expanded by remember { mutableStateOf(initiallyExpanded) }
    val evaluated = MoneyExpressionEvaluator.evaluate(expression)
    val hasOp = MoneyExpressionEvaluator.hasOperator(expression)

    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.large,
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
    ) {
        Column(modifier = Modifier.padding(12.dp)) {
            // Display Header
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Calculate,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(18.dp)
                    )
                    Text(
                        text = label,
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                IconButton(
                    onClick = { expanded = !expanded },
                    modifier = Modifier.testTag("calc_toggle_button")
                ) {
                    Icon(
                        imageVector = if (expanded) Icons.Outlined.KeyboardArrowUp else Icons.Outlined.KeyboardArrowDown,
                        contentDescription = if (expanded) "Sembunyikan kalkulator" else "Tampilkan kalkulator",
                        tint = MaterialTheme.colorScheme.primary
                    )
                }
            }

            // Expression & live calculated value
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 4.dp, vertical = 2.dp),
                horizontalAlignment = Alignment.End
            ) {
                if (hasOp) {
                    Text(
                        text = expression,
                        style = MoneySmallStyle,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.testTag("calc_expression_text")
                    )
                }
                Text(
                    text = when {
                        evaluated == null -> "Ekspresi tidak valid"
                        expression.isEmpty() -> "Rp 0"
                        else -> formatRupiah(evaluated, false)
                    },
                    style = MoneyHeroStyle,
                    color = if (evaluated == null) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.testTag("calc_result_text")
                )
            }

            AnimatedVisibility(
                visible = expanded,
                enter = expandVertically(),
                exit = shrinkVertically()
            ) {
                Column(
                    modifier = Modifier.padding(top = 10.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    val rows = listOf(
                        listOf("C", "÷", "×", "DEL"),
                        listOf("7", "8", "9", "-"),
                        listOf("4", "5", "6", "+"),
                        listOf("1", "2", "3", "="),
                        listOf("0", "00", "000", "OK")
                    )

                    rows.forEach { row ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            row.forEach { key ->
                                val isOperator = key in setOf("÷", "×", "-", "+")
                                val isClear = key == "C"
                                val isAction = key == "=" || key == "OK"
                                val containerColor = when {
                                    isAction -> MaterialTheme.colorScheme.primary
                                    isOperator -> MaterialTheme.colorScheme.primaryContainer
                                    isClear -> MaterialTheme.colorScheme.errorContainer
                                    key == "DEL" -> MaterialTheme.colorScheme.secondaryContainer
                                    else -> MaterialTheme.colorScheme.surfaceContainerLowest
                                }
                                val contentColor = when {
                                    isAction -> MaterialTheme.colorScheme.onPrimary
                                    isOperator -> MaterialTheme.colorScheme.onPrimaryContainer
                                    isClear -> MaterialTheme.colorScheme.onErrorContainer
                                    key == "DEL" -> MaterialTheme.colorScheme.onSecondaryContainer
                                    else -> MaterialTheme.colorScheme.onSurface
                                }

                                Surface(
                                    onClick = {
                                        when (key) {
                                            "C" -> onExpressionChange("")
                                            "DEL" -> if (expression.isNotEmpty()) onExpressionChange(expression.dropLast(1))
                                            "=" -> {
                                                val result = MoneyExpressionEvaluator.evaluate(expression)
                                                if (result != null) onExpressionChange(result.toString())
                                            }
                                            "OK" -> {
                                                val result = MoneyExpressionEvaluator.evaluate(expression)
                                                if (result != null) onExpressionChange(result.toString())
                                                expanded = false
                                            }
                                            else -> onExpressionChange(MoneyExpressionEvaluator.appendToken(expression, key))
                                        }
                                    },
                                    shape = RoundedCornerShape(12.dp),
                                    color = containerColor,
                                    modifier = Modifier
                                        .weight(1f)
                                        .height(48.dp)
                                        .testTag("calc_key_$key")
                                ) {
                                    Box(contentAlignment = Alignment.Center) {
                                        if (key == "DEL") {
                                            Icon(
                                                imageVector = Icons.AutoMirrored.Outlined.Backspace,
                                                contentDescription = "Hapus digit",
                                                tint = contentColor,
                                                modifier = Modifier.size(18.dp)
                                            )
                                        } else {
                                            Text(
                                                text = if (key == "OK") "Selesai" else key,
                                                style = if (isOperator || isAction) {
                                                    MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold)
                                                } else {
                                                    MaterialTheme.typography.titleSmall
                                                },
                                                color = contentColor,
                                                maxLines = 1
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
