package com.example.ui.activity

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.outlined.KeyboardArrowRight
import androidx.compose.material.icons.outlined.AcUnit
import androidx.compose.material.icons.outlined.BeachAccess
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.LocalFireDepartment
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.RadioButtonUnchecked
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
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
import com.example.core.util.isoDateToDisplay
import com.example.core.util.todayIsoDate
import com.example.data.local.entity.HabitEntity
import com.example.data.local.entity.HabitLogEntity
import com.example.domain.usecase.HabitStreakCalculator
import com.example.ui.components.LedgerCard
import com.example.ui.components.StatusPill
import com.example.ui.theme.LocalSemanticColors
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Locale

private val localeId = Locale("in", "ID")

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun HabitMonthlyHeatmapCard(
    habits: List<HabitEntity>,
    logs: List<HabitLogEntity>,
    onToggleHabitForDate: (Long, String) -> Unit,
    onToggleFreezeForDate: (Long, String) -> Unit,
    onMarkVacationLeave: (isoDate: String, reason: String) -> Unit = { _, _ -> },
    onOpenRewardShopDialog: () -> Unit = {}
) {
    val todayIso = todayIsoDate()
    val semantic = LocalSemanticColors.current
    var monthOffset by remember { mutableIntStateOf(0) }
    var selectedDateIso by remember { mutableStateOf(todayIso) }

    val calendar = remember(monthOffset) {
        Calendar.getInstance().apply {
            set(Calendar.DAY_OF_MONTH, 1)
            add(Calendar.MONTH, monthOffset)
        }
    }

    val monthTitle = remember(monthOffset) {
        SimpleDateFormat("MMMM yyyy", localeId).format(calendar.time)
            .replaceFirstChar { it.uppercase() }
    }

    val year = calendar.get(Calendar.YEAR)
    val monthZero = calendar.get(Calendar.MONTH)
    val daysInMonth = calendar.getActualMaximum(Calendar.DAY_OF_MONTH)
    // Monday-first leading empty cells (Calendar.MONDAY = 2 -> 0, SUNDAY = 1 -> 6)
    val firstDayOfWeek = calendar.get(Calendar.DAY_OF_WEEK)
    val leadingBlanks = (firstDayOfWeek + 5) % 7

    val logsByDate = remember(logs) { logs.groupBy { it.logDate } }
    val activeHabitCount = habits.size.coerceAtLeast(1)
    val totalActiveHabitIds = remember(habits) { habits.map { it.id }.toSet() }

    val totalCells = leadingBlanks + daysInMonth
    val weeks = (totalCells + 6) / 7

    LedgerCard(contentPadding = PaddingValues(14.dp)) {
        // Month header
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            IconButton(
                onClick = { monthOffset -= 1 },
                modifier = Modifier.testTag("heatmap_prev_month")
            ) {
                Icon(Icons.AutoMirrored.Outlined.KeyboardArrowLeft, contentDescription = "Bulan sebelumnya")
            }
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text(monthTitle, style = MaterialTheme.typography.titleSmall)
                Text(
                    "Kalender Heatmap Kebiasaan",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            IconButton(
                onClick = { monthOffset += 1 },
                modifier = Modifier.testTag("heatmap_next_month")
            ) {
                Icon(Icons.AutoMirrored.Outlined.KeyboardArrowRight, contentDescription = "Bulan berikutnya")
            }
        }

        Spacer(Modifier.height(6.dp))
        // Weekday labels
        Row(modifier = Modifier.fillMaxWidth()) {
            listOf("Sen", "Sel", "Rab", "Kam", "Jum", "Sab", "Min").forEach { day ->
                Text(
                    text = day,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.weight(1f)
                )
            }
        }
        Spacer(Modifier.height(6.dp))

        // Heatmap grid
        Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
            for (week in 0 until weeks) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(5.dp)
                ) {
                    for (col in 0 until 7) {
                        val cellIndex = week * 7 + col
                        val dayNum = cellIndex - leadingBlanks + 1
                        if (dayNum < 1 || dayNum > daysInMonth) {
                            Spacer(modifier = Modifier.weight(1f).aspectRatio(1f))
                        } else {
                            val iso = String.format(Locale.US, "%04d-%02d-%02d", year, monthZero + 1, dayNum)
                            val dayLogs = logsByDate[iso].orEmpty().filter { it.habitId in totalActiveHabitIds }
                            val completedCount = dayLogs.count { it.completed }
                            val hasFreeze = dayLogs.any { it.isFrozen && !it.completed }
                            val ratio = completedCount.toFloat() / activeHabitCount.toFloat()
                            val isToday = iso == todayIso
                            val isSelected = iso == selectedDateIso
                            val isFuture = iso > todayIso

                            val cellBg = when {
                                completedCount >= activeHabitCount && habits.isNotEmpty() ->
                                    MaterialTheme.colorScheme.primary
                                ratio >= 0.5f ->
                                    MaterialTheme.colorScheme.primary.copy(alpha = 0.55f)
                                completedCount > 0 ->
                                    MaterialTheme.colorScheme.primary.copy(alpha = 0.28f)
                                hasFreeze ->
                                    semantic.transferContainer
                                else ->
                                    MaterialTheme.colorScheme.surfaceContainerHigh
                            }
                            val textColor = when {
                                completedCount >= activeHabitCount && habits.isNotEmpty() ->
                                    MaterialTheme.colorScheme.onPrimary
                                ratio >= 0.5f ->
                                    MaterialTheme.colorScheme.onPrimary
                                hasFreeze ->
                                    semantic.transfer
                                isFuture ->
                                    MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.45f)
                                else ->
                                    MaterialTheme.colorScheme.onSurface
                            }

                            Surface(
                                shape = RoundedCornerShape(8.dp),
                                color = cellBg,
                                border = when {
                                    isSelected -> BorderStroke(2.dp, MaterialTheme.colorScheme.onBackground)
                                    isToday -> BorderStroke(1.5.dp, MaterialTheme.colorScheme.primary)
                                    else -> null
                                },
                                modifier = Modifier
                                    .weight(1f)
                                    .aspectRatio(1f)
                                    .clickable { selectedDateIso = iso }
                                    .testTag("heatmap_day_$dayNum")
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Text(
                                        text = dayNum.toString(),
                                        style = MaterialTheme.typography.labelSmall.copy(
                                            fontWeight = if (isToday || isSelected) FontWeight.Bold else FontWeight.Medium
                                        ),
                                        color = textColor
                                    )
                                    if (hasFreeze) {
                                        Icon(
                                            imageVector = Icons.Outlined.AcUnit,
                                            contentDescription = "Streak Freeze",
                                            tint = semantic.transfer,
                                            modifier = Modifier
                                                .align(Alignment.TopEnd)
                                                .padding(2.dp)
                                                .size(10.dp)
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        // Legend
        Spacer(Modifier.height(10.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            LegendDot(MaterialTheme.colorScheme.surfaceContainerHigh, "0%")
            LegendDot(MaterialTheme.colorScheme.primary.copy(alpha = 0.35f), "Sebagian")
            LegendDot(MaterialTheme.colorScheme.primary, "100%")
            LegendDot(semantic.transferContainer, "Freeze", hasSnowflake = true)
        }

        // Selected day quick detail
        if (habits.isNotEmpty()) {
            Spacer(Modifier.height(12.dp))
            Surface(
                shape = MaterialTheme.shapes.medium,
                color = MaterialTheme.colorScheme.surfaceContainerLow,
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    val isEditable = selectedDateIso == todayIso
                    val isFutureDate = selectedDateIso > todayIso
                    val usedLeaveDays = remember(logs, selectedDateIso) {
                        HabitStreakCalculator.countMonthlyLeaveDates(logs, selectedDateIso.take(7))
                    }
                    val remainingLeaveDays = (HabitStreakCalculator.MAX_MONTHLY_LEAVE_DAYS - usedLeaveDays).coerceAtLeast(0)

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = if (isEditable) "Hari Ini • ${isoDateToDisplay(selectedDateIso)}"
                            else isoDateToDisplay(selectedDateIso),
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.primary
                        )
                        if (!isEditable) {
                            Surface(
                                shape = RoundedCornerShape(999.dp),
                                color = MaterialTheme.colorScheme.surfaceContainerHigh
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Outlined.Lock,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier.size(12.dp)
                                    )
                                    Text(
                                        text = if (isFutureDate) "Mendatang (terkunci)" else "Riwayat (terkunci)",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                        }
                    }
                    val selectedLogs = logsByDate[selectedDateIso].orEmpty().associateBy { it.habitId }
                    val activeVacationReason = logsByDate[selectedDateIso]
                        .orEmpty()
                        .firstOrNull { it.isFrozen && !it.completed && it.freezeReason.isNotBlank() }
                        ?.freezeReason
                        .orEmpty()
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp),
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.BeachAccess,
                                contentDescription = null,
                                tint = semantic.transfer,
                                modifier = Modifier.size(14.dp)
                            )
                            Text(
                                text = "Mode Libur / Sakit / Cuti",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Text(
                            text = "Sisa kuota bulan ini: $remainingLeaveDays/${HabitStreakCalculator.MAX_MONTHLY_LEAVE_DAYS}",
                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                            color = if (remainingLeaveDays == 0) MaterialTheme.colorScheme.error
                            else semantic.transfer,
                            modifier = Modifier.testTag("vacation_quota_label")
                        )
                    }
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        listOf("LIBUR" to "Libur", "SAKIT" to "Sakit", "CUTI" to "Cuti").forEach { (code, label) ->
                            val selected = activeVacationReason.equals(code, ignoreCase = true)
                            val chipEnabled = isEditable && (selected || remainingLeaveDays > 0)
                            FilterChip(
                                selected = selected,
                                enabled = chipEnabled,
                                onClick = {
                                    onMarkVacationLeave(selectedDateIso, if (selected) "" else code)
                                },
                                label = { Text(label) },
                                modifier = Modifier.testTag("vacation_chip_${code.lowercase()}")
                            )
                        }
                    }
                    if (isEditable && remainingLeaveDays == 0 && activeVacationReason.isBlank()) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                text = "Kuota bulan ini habis (0/4). Gunakan item Freeze untuk menjaga streak.",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.weight(1f)
                            )
                            TextButton(
                                onClick = onOpenRewardShopDialog,
                                contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp),
                                modifier = Modifier.testTag("vacation_open_freeze_shop_btn")
                            ) {
                                Text("Beli Freeze", style = MaterialTheme.typography.labelSmall)
                            }
                        }
                    }
                    habits.forEach { habit ->
                        val log = selectedLogs[habit.id]
                        val isDone = log?.completed == true
                        val isFrozen = log?.isFrozen == true && !isDone
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                text = habit.name,
                                style = MaterialTheme.typography.bodySmall,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f)
                            )
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                if (!isDone) {
                                    IconButton(
                                        onClick = { onToggleFreezeForDate(habit.id, selectedDateIso) },
                                        enabled = isEditable,
                                        modifier = Modifier.testTag("day_freeze_${habit.id}")
                                    ) {
                                        Icon(
                                            imageVector = Icons.Outlined.AcUnit,
                                            contentDescription = if (isFrozen) "Batalkan Freeze" else "Pakai Streak Freeze",
                                            tint = when {
                                                !isEditable -> MaterialTheme.colorScheme.outline.copy(alpha = 0.4f)
                                                isFrozen -> semantic.transfer
                                                else -> MaterialTheme.colorScheme.outline
                                            },
                                            modifier = Modifier.size(18.dp)
                                        )
                                    }
                                }
                                IconButton(
                                    onClick = { onToggleHabitForDate(habit.id, selectedDateIso) },
                                    enabled = isEditable,
                                    modifier = Modifier.testTag("day_done_${habit.id}")
                                ) {
                                    Icon(
                                        imageVector = if (isDone) Icons.Outlined.CheckCircle else Icons.Outlined.RadioButtonUnchecked,
                                        contentDescription = if (isDone) "Batalkan selesai" else "Tandai selesai",
                                        tint = when {
                                            !isEditable && isDone -> MaterialTheme.colorScheme.primary.copy(alpha = 0.55f)
                                            !isEditable -> MaterialTheme.colorScheme.outline.copy(alpha = 0.4f)
                                            isDone -> MaterialTheme.colorScheme.primary
                                            else -> MaterialTheme.colorScheme.outline
                                        },
                                        modifier = Modifier.size(20.dp)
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

@Composable
private fun LegendDot(color: Color, label: String, hasSnowflake: Boolean = false) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
        Box(
            modifier = Modifier
                .size(12.dp)
                .clip(RoundedCornerShape(3.dp))
                .background(color),
            contentAlignment = Alignment.Center
        ) {
            if (hasSnowflake) {
                Icon(
                    imageVector = Icons.Outlined.AcUnit,
                    contentDescription = null,
                    tint = LocalSemanticColors.current.transfer,
                    modifier = Modifier.size(8.dp)
                )
            }
        }
        Text(label, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

@Composable
fun HabitWeekStrip(
    habitId: Long,
    logs: List<HabitLogEntity>,
    datesLast7: List<String>
) {
    val semantic = LocalSemanticColors.current
    val map = logs.filter { it.habitId == habitId }.associateBy { it.logDate }

    Row(
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        datesLast7.forEach { date ->
            val log = map[date]
            val isDone = log?.completed == true
            val isFrozen = log?.isFrozen == true && !isDone
            Box(
                modifier = Modifier
                    .size(22.dp)
                    .clip(CircleShape)
                    .background(
                        when {
                            isDone -> MaterialTheme.colorScheme.primary
                            isFrozen -> semantic.transferContainer
                            else -> MaterialTheme.colorScheme.surfaceContainerHigh
                        }
                    ),
                contentAlignment = Alignment.Center
            ) {
                when {
                    isDone -> Icon(
                        imageVector = Icons.Outlined.LocalFireDepartment,
                        contentDescription = "Selesai",
                        tint = MaterialTheme.colorScheme.onPrimary,
                        modifier = Modifier.size(13.dp)
                    )
                    isFrozen -> Icon(
                        imageVector = Icons.Outlined.AcUnit,
                        contentDescription = "Dilindungi Freeze",
                        tint = semantic.transfer,
                        modifier = Modifier.size(12.dp)
                    )
                    else -> Box(
                        modifier = Modifier
                            .size(5.dp)
                            .clip(CircleShape)
                            .background(MaterialTheme.colorScheme.outline.copy(alpha = 0.5f))
                    )
                }
            }
        }
    }
}
