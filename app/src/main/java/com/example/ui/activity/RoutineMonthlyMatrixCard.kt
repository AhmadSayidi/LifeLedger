package com.example.ui.activity

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.outlined.KeyboardArrowRight
import androidx.compose.material.icons.outlined.AcUnit
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.core.util.IconColorCatalog
import com.example.core.util.todayIsoDate
import com.example.data.local.entity.HabitEntity
import com.example.data.local.entity.HabitLogEntity
import com.example.ui.components.LedgerCard
import com.example.ui.theme.LocalSemanticColors
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Locale
import kotlin.math.roundToInt

private val matrixLocaleId = Locale("in", "ID")

@Composable
fun RoutineMonthlyMatrixCard(
    habits: List<HabitEntity>,
    logs: List<HabitLogEntity>,
    modifier: Modifier = Modifier
) {
    if (habits.isEmpty()) return

    val todayIso = todayIsoDate()
    val semantic = LocalSemanticColors.current
    var monthOffset by remember { mutableIntStateOf(0) }

    val calendar = remember(monthOffset) {
        Calendar.getInstance().apply {
            set(Calendar.DAY_OF_MONTH, 1)
            add(Calendar.MONTH, monthOffset)
        }
    }
    val year = calendar.get(Calendar.YEAR)
    val monthZero = calendar.get(Calendar.MONTH)
    val daysInMonth = calendar.getActualMaximum(Calendar.DAY_OF_MONTH)
    val monthPrefix = remember(year, monthZero) {
        String.format(Locale.US, "%04d-%02d", year, monthZero + 1)
    }
    val monthTitle = remember(monthOffset) {
        SimpleDateFormat("MMMM yyyy", matrixLocaleId).format(calendar.time)
            .replaceFirstChar { it.uppercase() }
    }

    val logsLookup = remember(logs, monthPrefix) {
        logs.filter { it.logDate.startsWith(monthPrefix) }
            .associateBy { it.habitId to it.logDate }
    }

    val elapsedDays = if (monthPrefix == todayIso.take(7)) {
        todayIso.takeLast(2).toIntOrNull()?.coerceIn(1, daysInMonth) ?: daysInMonth
    } else if (monthPrefix < todayIso.take(7)) {
        daysInMonth
    } else {
        0
    }
    val totalPossible = habits.size * elapsedDays
    val totalCompleted = remember(habits, logsLookup, monthPrefix, daysInMonth) {
        habits.sumOf { h ->
            (1..daysInMonth).count { d ->
                val iso = String.format(Locale.US, "%04d-%02d-%02d", year, monthZero + 1, d)
                logsLookup[h.id to iso]?.completed == true
            }
        }
    }
    val overallPct = if (totalPossible > 0) {
        ((totalCompleted * 100.0) / totalPossible).roundToInt().coerceIn(0, 100)
    } else 0

    val scrollState = rememberScrollState()
    val cellWidth = 24.dp
    val rowHeight = 32.dp
    val leftColWidth = 116.dp

    LedgerCard(
        modifier = modifier.testTag("routine_monthly_matrix_card"),
        containerColor = MaterialTheme.colorScheme.surfaceContainerLowest,
        borderColor = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f),
        contentPadding = PaddingValues(14.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            IconButton(
                onClick = { monthOffset -= 1 },
                modifier = Modifier.testTag("matrix_prev_month")
            ) {
                Icon(Icons.AutoMirrored.Outlined.KeyboardArrowLeft, contentDescription = "Bulan sebelumnya")
            }
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text(
                    text = "Matriks Rutinitas • $monthTitle",
                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = if (totalPossible > 0) "Checklist bullet journal • $overallPct% bulan ini"
                    else "Checklist bulanan gaya bullet journal",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            IconButton(
                onClick = { monthOffset += 1 },
                modifier = Modifier.testTag("matrix_next_month")
            ) {
                Icon(Icons.AutoMirrored.Outlined.KeyboardArrowRight, contentDescription = "Bulan berikutnya")
            }
        }

        Spacer(Modifier.height(8.dp))

        Row(modifier = Modifier.fillMaxWidth()) {
            // Fixed left column: Rutinitas names + monthly done count
            Column(modifier = Modifier.width(leftColWidth)) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(26.dp),
                    contentAlignment = Alignment.CenterStart
                ) {
                    Text(
                        text = "Rutinitas",
                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.35f))
                habits.forEach { habit ->
                    val accent = IconColorCatalog.resolveColor(habit.colorHex)
                    val doneCount = (1..daysInMonth).count { d ->
                        val iso = String.format(Locale.US, "%04d-%02d-%02d", year, monthZero + 1, d)
                        logsLookup[habit.id to iso]?.completed == true
                    }
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(rowHeight)
                            .padding(end = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(5.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(7.dp)
                                .clip(CircleShape)
                                .background(accent)
                        )
                        Text(
                            text = habit.name,
                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Medium),
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f)
                        )
                        Text(
                            text = "$doneCount",
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontSize = 10.sp,
                                fontWeight = FontWeight.Bold
                            ),
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }

            // Horizontally scrollable right matrix: Days 1..daysInMonth
            Box(
                modifier = Modifier
                    .weight(1f)
                    .horizontalScroll(scrollState)
            ) {
                Column {
                    // Header dates
                    Row(
                        modifier = Modifier.height(26.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        for (d in 1..daysInMonth) {
                            val iso = String.format(Locale.US, "%04d-%02d-%02d", year, monthZero + 1, d)
                            val isToday = iso == todayIso
                            Box(
                                modifier = Modifier
                                    .width(cellWidth)
                                    .height(22.dp)
                                    .clip(RoundedCornerShape(6.dp))
                                    .background(
                                        if (isToday) MaterialTheme.colorScheme.primary
                                        else Color.Transparent
                                    ),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = d.toString(),
                                    style = MaterialTheme.typography.labelSmall.copy(
                                        fontSize = 10.sp,
                                        fontWeight = if (isToday) FontWeight.Bold else FontWeight.Normal
                                    ),
                                    color = if (isToday) MaterialTheme.colorScheme.onPrimary
                                    else MaterialTheme.colorScheme.onSurfaceVariant,
                                    textAlign = TextAlign.Center
                                )
                            }
                        }
                    }
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.35f))

                    // Matrix rows per routine
                    habits.forEach { habit ->
                        val accent = IconColorCatalog.resolveColor(habit.colorHex)
                        Row(
                            modifier = Modifier.height(rowHeight),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            for (d in 1..daysInMonth) {
                                val iso = String.format(Locale.US, "%04d-%02d-%02d", year, monthZero + 1, d)
                                val log = logsLookup[habit.id to iso]
                                val isDone = log?.completed == true
                                val isFrozen = log?.isFrozen == true && !isDone
                                val isToday = iso == todayIso
                                val isFuture = iso > todayIso

                                Box(
                                    modifier = Modifier
                                        .width(cellWidth)
                                        .height(rowHeight)
                                        .background(
                                            if (isToday) MaterialTheme.colorScheme.primary.copy(alpha = 0.08f)
                                            else Color.Transparent
                                        ),
                                    contentAlignment = Alignment.Center
                                ) {
                                    when {
                                        isDone -> Box(
                                            modifier = Modifier
                                                .size(18.dp)
                                                .clip(RoundedCornerShape(5.dp))
                                                .background(accent),
                                            contentAlignment = Alignment.Center
                                        ) {
                                            Icon(
                                                imageVector = Icons.Outlined.Check,
                                                contentDescription = "Selesai",
                                                tint = Color.White,
                                                modifier = Modifier.size(12.dp)
                                            )
                                        }
                                        isFrozen -> Box(
                                            modifier = Modifier
                                                .size(18.dp)
                                                .clip(RoundedCornerShape(5.dp))
                                                .background(semantic.transferContainer),
                                            contentAlignment = Alignment.Center
                                        ) {
                                            Icon(
                                                imageVector = Icons.Outlined.AcUnit,
                                                contentDescription = "Freeze",
                                                tint = semantic.transfer,
                                                modifier = Modifier.size(11.dp)
                                            )
                                        }
                                        else -> Surface(
                                            shape = RoundedCornerShape(5.dp),
                                            color = Color.Transparent,
                                            border = BorderStroke(
                                                width = 1.dp,
                                                color = if (isFuture) {
                                                    MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.3f)
                                                } else {
                                                    MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.7f)
                                                }
                                            ),
                                            modifier = Modifier.size(16.dp)
                                        ) {}
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        Spacer(Modifier.height(10.dp))
        Row(
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                Box(
                    modifier = Modifier
                        .size(12.dp)
                        .clip(RoundedCornerShape(3.dp))
                        .background(MaterialTheme.colorScheme.primary)
                )
                Text("Selesai", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                Box(
                    modifier = Modifier
                        .size(12.dp)
                        .clip(RoundedCornerShape(3.dp))
                        .background(semantic.transferContainer)
                )
                Text("Freeze / Libur", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                Surface(
                    shape = RoundedCornerShape(3.dp),
                    color = Color.Transparent,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.7f)),
                    modifier = Modifier.size(12.dp)
                ) {}
                Text("Belum", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    }
}
