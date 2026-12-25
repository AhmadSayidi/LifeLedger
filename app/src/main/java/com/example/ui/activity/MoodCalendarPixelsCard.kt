package com.example.ui.activity

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.outlined.KeyboardArrowRight
import androidx.compose.material.icons.outlined.AcUnit
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.CalendarToday
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.History
import com.example.data.social.ShareableAppCard
import com.example.ui.social.InsightsShareCardBuilder
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.core.util.formatTimeOnly
import com.example.core.util.isoDateToDisplay
import com.example.core.util.moodEmojiAndLabel
import com.example.core.util.todayIsoDate
import com.example.data.local.entity.ActivityLogEntity
import com.example.data.local.entity.HabitEntity
import com.example.data.local.entity.HabitLogEntity
import com.example.data.local.entity.MoodLogEntity
import com.example.data.local.entity.ScheduleEntity
import com.example.ui.components.LedgerCard
import com.example.ui.theme.LocalSemanticColors
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Locale

private val calLocaleId = Locale("in", "ID")
private val monthInitials = listOf("J", "F", "M", "A", "M", "J", "J", "A", "S", "O", "N", "D")

@Composable
fun MoodCalendarPixelsCard(
    moods: List<MoodLogEntity>,
    habits: List<HabitEntity>,
    habitLogs: List<HabitLogEntity>,
    activities: List<ActivityLogEntity>,
    schedules: List<ScheduleEntity>,
    onShareCard: ((ShareableAppCard) -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    val todayIso = todayIsoDate()
    var isYearView by remember { mutableStateOf(false) }
    var monthOffset by remember { mutableIntStateOf(0) }
    var yearOffset by remember { mutableIntStateOf(0) }
    var selectedDateIso by remember { mutableStateOf(todayIso) }

    val moodByDate = remember(moods) { moods.associateBy { it.logDate } }
    val activeHabitIds = remember(habits) { habits.map { it.id }.toSet() }
    val habitNameById = remember(habits) { habits.associate { it.id to it.name } }
    val habitLogsByDate = remember(habitLogs, activeHabitIds) {
        habitLogs.filter { activeHabitIds.isEmpty() || it.habitId in activeHabitIds }
            .groupBy { it.logDate }
    }
    val activitiesByDate = remember(activities) { activities.groupBy { it.logDate } }
    val schedulesByDate = remember(schedules) {
        schedules.groupBy { MoodVisualPalette.epochMillisToIsoDate(it.startTime) }
    }

    LedgerCard(
        modifier = modifier.testTag("mood_calendar_pixels_card"),
        containerColor = MaterialTheme.colorScheme.surfaceContainerLowest,
        borderColor = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f),
        contentPadding = PaddingValues(14.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = if (isYearView) "Year in Colours" else "Kalender Mood",
                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                    color = MaterialTheme.colorScheme.onSurface
                )
                Text(
                    text = "Ketuk tanggal untuk melihat ringkasan hari itu",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            if (onShareCard != null) {
                IconButton(
                    onClick = {
                        onShareCard(
                            InsightsShareCardBuilder.buildMoodCalendarCard(
                                moods = moods,
                                isYearView = isYearView,
                                monthOffset = monthOffset,
                                yearOffset = yearOffset
                            )
                        )
                    },
                    modifier = Modifier.testTag("mood_calendar_share_btn")
                ) {
                    Icon(
                        imageVector = Icons.Outlined.AutoAwesome,
                        contentDescription = "Bagikan Momen Kalender Mood",
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(18.dp)
                    )
                }
            }
        }

        Spacer(Modifier.height(10.dp))

        SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
            SegmentedButton(
                selected = !isYearView,
                onClick = { isYearView = false },
                shape = SegmentedButtonDefaults.itemShape(index = 0, count = 2),
                modifier = Modifier.testTag("mood_cal_toggle_month")
            ) {
                Text("Bulan")
            }
            SegmentedButton(
                selected = isYearView,
                onClick = { isYearView = true },
                shape = SegmentedButtonDefaults.itemShape(index = 1, count = 2),
                modifier = Modifier.testTag("mood_cal_toggle_year")
            ) {
                Text("Tahun")
            }
        }

        Spacer(Modifier.height(10.dp))

        if (!isYearView) {
            val calendar = remember(monthOffset) {
                Calendar.getInstance().apply {
                    set(Calendar.DAY_OF_MONTH, 1)
                    add(Calendar.MONTH, monthOffset)
                }
            }
            val monthTitle = remember(monthOffset) {
                SimpleDateFormat("MMMM yyyy", calLocaleId).format(calendar.time)
                    .replaceFirstChar { it.uppercase() }
            }
            val year = calendar.get(Calendar.YEAR)
            val monthZero = calendar.get(Calendar.MONTH)
            val daysInMonth = calendar.getActualMaximum(Calendar.DAY_OF_MONTH)
            val leadingBlanks = (calendar.get(Calendar.DAY_OF_WEEK) + 5) % 7
            val weeks = (leadingBlanks + daysInMonth + 6) / 7

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                IconButton(
                    onClick = { monthOffset -= 1 },
                    modifier = Modifier.testTag("mood_cal_prev_month")
                ) {
                    Icon(Icons.AutoMirrored.Outlined.KeyboardArrowLeft, contentDescription = "Bulan sebelumnya")
                }
                Text(monthTitle, style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold))
                IconButton(
                    onClick = { monthOffset += 1 },
                    modifier = Modifier.testTag("mood_cal_next_month")
                ) {
                    Icon(Icons.AutoMirrored.Outlined.KeyboardArrowRight, contentDescription = "Bulan berikutnya")
                }
            }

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

            Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
                for (week in 0 until weeks) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(5.dp)
                    ) {
                        for (col in 0 until 7) {
                            val dayNum = (week * 7 + col) - leadingBlanks + 1
                            if (dayNum < 1 || dayNum > daysInMonth) {
                                Spacer(modifier = Modifier.weight(1f).aspectRatio(1f))
                            } else {
                                val iso = String.format(Locale.US, "%04d-%02d-%02d", year, monthZero + 1, dayNum)
                                val mood = moodByDate[iso]
                                val hasExtras = habitLogsByDate[iso].orEmpty().any { it.completed } ||
                                    activitiesByDate[iso].orEmpty().isNotEmpty() ||
                                    schedulesByDate[iso].orEmpty().isNotEmpty()
                                val isToday = iso == todayIso
                                val isSelected = iso == selectedDateIso
                                val isFuture = iso > todayIso

                                val bg = mood?.let { MoodVisualPalette.pastelCellBg(it.moodLevel) }
                                    ?: MaterialTheme.colorScheme.surfaceContainerHigh
                                val fg = mood?.let { MoodVisualPalette.onPastelText(it.moodLevel) }
                                    ?: if (isFuture) MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.45f)
                                    else MaterialTheme.colorScheme.onSurface

                                Surface(
                                    shape = RoundedCornerShape(10.dp),
                                    color = bg,
                                    border = when {
                                        isSelected -> BorderStroke(2.dp, MaterialTheme.colorScheme.onSurface)
                                        isToday -> BorderStroke(1.5.dp, MaterialTheme.colorScheme.primary)
                                        else -> null
                                    },
                                    modifier = Modifier
                                        .weight(1f)
                                        .aspectRatio(1f)
                                        .clip(RoundedCornerShape(10.dp))
                                        .clickable { selectedDateIso = iso }
                                        .testTag("mood_cal_day_$dayNum")
                                ) {
                                    Box(contentAlignment = Alignment.Center) {
                                        Text(
                                            text = dayNum.toString(),
                                            style = MaterialTheme.typography.labelSmall.copy(
                                                fontWeight = if (isToday || isSelected || mood != null) FontWeight.Bold else FontWeight.Normal
                                            ),
                                            color = fg
                                        )
                                        if (hasExtras) {
                                            Box(
                                                modifier = Modifier
                                                    .align(Alignment.BottomCenter)
                                                    .padding(bottom = 3.dp)
                                                    .size(4.dp)
                                                    .clip(CircleShape)
                                                    .background(
                                                        if (mood != null) fg.copy(alpha = 0.7f)
                                                        else MaterialTheme.colorScheme.primary.copy(alpha = 0.7f)
                                                    )
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        } else {
            val targetYear = remember(yearOffset) {
                Calendar.getInstance().apply { add(Calendar.YEAR, yearOffset) }.get(Calendar.YEAR)
            }
            val yearPrefix = targetYear.toString()
            val yearMoods = remember(moods, yearPrefix) { moods.filter { it.logDate.startsWith(yearPrefix) } }

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                IconButton(
                    onClick = { yearOffset -= 1 },
                    modifier = Modifier.testTag("mood_year_prev")
                ) {
                    Icon(Icons.AutoMirrored.Outlined.KeyboardArrowLeft, contentDescription = "Tahun sebelumnya")
                }
                Text(
                    text = "$targetYear (${yearMoods.size} hari)",
                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold)
                )
                IconButton(
                    onClick = { yearOffset += 1 },
                    modifier = Modifier.testTag("mood_year_next")
                ) {
                    Icon(Icons.AutoMirrored.Outlined.KeyboardArrowRight, contentDescription = "Tahun berikutnya")
                }
            }

            val daysInMonthList = remember(targetYear) {
                (0..11).map { m ->
                    Calendar.getInstance().apply {
                        set(targetYear, m, 1)
                    }.getActualMaximum(Calendar.DAY_OF_MONTH)
                }
            }

            // Year in Pixels 12-month dot matrix
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState())
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                    // Header J..D
                    Row(horizontalArrangement = Arrangement.spacedBy(3.dp)) {
                        Spacer(modifier = Modifier.width(22.dp))
                        monthInitials.forEach { initial ->
                            Text(
                                text = initial,
                                style = MaterialTheme.typography.labelSmall.copy(
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 10.sp
                                ),
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                textAlign = TextAlign.Center,
                                modifier = Modifier.width(20.dp)
                            )
                        }
                    }

                    for (day in 1..31) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(3.dp)
                        ) {
                            Text(
                                text = day.toString(),
                                style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.sp),
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                textAlign = TextAlign.End,
                                modifier = Modifier.width(22.dp).padding(end = 3.dp)
                            )
                            for (mIdx in 0..11) {
                                if (day > daysInMonthList[mIdx]) {
                                    Spacer(modifier = Modifier.size(20.dp, 12.dp))
                                } else {
                                    val iso = String.format(Locale.US, "%04d-%02d-%02d", targetYear, mIdx + 1, day)
                                    val mood = moodByDate[iso]
                                    val isSelected = iso == selectedDateIso
                                    val isToday = iso == todayIso
                                    val cellColor = mood?.let { MoodVisualPalette.orbColor(it.moodLevel) }
                                        ?: MaterialTheme.colorScheme.surfaceContainerHigh

                                    Box(
                                        modifier = Modifier
                                            .size(width = 20.dp, height = 12.dp)
                                            .clip(RoundedCornerShape(3.dp))
                                            .background(cellColor)
                                            .clickable { selectedDateIso = iso },
                                        contentAlignment = Alignment.Center
                                    ) {
                                        if (isSelected || isToday) {
                                            Box(
                                                modifier = Modifier
                                                    .size(width = 20.dp, height = 12.dp)
                                                    .clip(RoundedCornerShape(3.dp))
                                                    .background(
                                                        if (isSelected) MaterialTheme.colorScheme.onSurface.copy(alpha = 0.22f)
                                                        else MaterialTheme.colorScheme.primary.copy(alpha = 0.18f)
                                                    )
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }

            Spacer(Modifier.height(10.dp))

            // Legend with day counts per mood
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                (5 downTo 1).forEach { lvl ->
                    val count = yearMoods.count { it.moodLevel == lvl }
                    val (emoji, _) = moodEmojiAndLabel(lvl)
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = MoodVisualPalette.pastelCellBg(lvl).copy(alpha = 0.55f),
                        modifier = Modifier.weight(1f)
                    ) {
                        Column(
                            modifier = Modifier.padding(vertical = 5.dp),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Text(emoji, fontSize = 14.sp)
                            Text(
                                text = "${count}h",
                                style = MaterialTheme.typography.labelSmall.copy(
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 10.sp
                                ),
                                color = MoodVisualPalette.onPastelText(lvl)
                            )
                        }
                    }
                }
            }
        }

        Spacer(Modifier.height(10.dp))

        // Compact legend strip for Month view
        if (!isYearView) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                listOf(5, 4, 3, 2, 1).forEach { lvl ->
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(3.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(10.dp)
                                .clip(RoundedCornerShape(3.dp))
                                .background(MoodVisualPalette.pastelCellBg(lvl))
                        )
                        Text(
                            text = MoodVisualPalette.shortLabel(lvl),
                            style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        }

        Spacer(Modifier.height(12.dp))
        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.4f))
        Spacer(Modifier.height(10.dp))

        // Selected day summary panel (connected across Mood, Rutinitas, Aktivitas, Jadwal)
        SelectedDaySummaryPanel(
            selectedDateIso = selectedDateIso,
            isToday = selectedDateIso == todayIso,
            mood = moodByDate[selectedDateIso],
            dayHabitLogs = habitLogsByDate[selectedDateIso].orEmpty(),
            habitNameById = habitNameById,
            dayActivities = activitiesByDate[selectedDateIso].orEmpty(),
            daySchedules = schedulesByDate[selectedDateIso].orEmpty()
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun SelectedDaySummaryPanel(
    selectedDateIso: String,
    isToday: Boolean,
    mood: MoodLogEntity?,
    dayHabitLogs: List<HabitLogEntity>,
    habitNameById: Map<Long, String>,
    dayActivities: List<ActivityLogEntity>,
    daySchedules: List<ScheduleEntity>
) {
    val semantic = LocalSemanticColors.current
    val doneLogs = dayHabitLogs.filter { it.completed }
    val frozenLogs = dayHabitLogs.filter { it.isFrozen && !it.completed }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("mood_cal_selected_summary"),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(
                text = if (isToday) "Hari Ini • ${isoDateToDisplay(selectedDateIso)}"
                else isoDateToDisplay(selectedDateIso),
                style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                color = MaterialTheme.colorScheme.primary
            )
            if (mood != null) {
                val (emoji, label) = moodEmojiAndLabel(mood.moodLevel)
                Surface(
                    shape = RoundedCornerShape(999.dp),
                    color = MoodVisualPalette.pastelCellBg(mood.moodLevel)
                ) {
                    Text(
                        text = "$emoji $label",
                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                        color = MoodVisualPalette.onPastelText(mood.moodLevel),
                        modifier = Modifier.padding(horizontal = 9.dp, vertical = 3.dp)
                    )
                }
            } else {
                Text(
                    text = "Belum ada mood",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }

        if (!mood?.note.isNullOrBlank()) {
            Text(
                text = "“${mood.note}”",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }

        if (doneLogs.isEmpty() && frozenLogs.isEmpty() && dayActivities.isEmpty() && daySchedules.isEmpty()) {
            Text(
                text = "Belum ada rutinitas, aktivitas, atau jadwal tercatat pada tanggal ini.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        } else {
            if (doneLogs.isNotEmpty() || frozenLogs.isNotEmpty()) {
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    doneLogs.forEach { log ->
                        val name = habitNameById[log.habitId] ?: "Rutinitas"
                        DaySummaryChip(
                            icon = Icons.Outlined.CheckCircle,
                            label = name,
                            tint = MaterialTheme.colorScheme.primary,
                            container = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.65f)
                        )
                    }
                    frozenLogs.firstOrNull()?.let { f ->
                        val reason = f.freezeReason.ifBlank { "Freeze" }
                        DaySummaryChip(
                            icon = Icons.Outlined.AcUnit,
                            label = reason.lowercase().replaceFirstChar { it.uppercase() },
                            tint = semantic.transfer,
                            container = semantic.transferContainer
                        )
                    }
                }
            }

            dayActivities.forEach { act ->
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Icon(
                        imageVector = Icons.Outlined.History,
                        contentDescription = null,
                        tint = semantic.business,
                        modifier = Modifier.size(14.dp)
                    )
                    Text(
                        text = "${act.title} • ${act.durationMinutes} mnt",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            daySchedules.forEach { sch ->
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Icon(
                        imageVector = Icons.Outlined.CalendarToday,
                        contentDescription = null,
                        tint = semantic.transfer,
                        modifier = Modifier.size(14.dp)
                    )
                    Text(
                        text = "${sch.title} • ${formatTimeOnly(sch.startTime)}" +
                            if (sch.isCompleted) " (Selesai)" else "",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }
    }
}

@Composable
private fun DaySummaryChip(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    label: String,
    tint: androidx.compose.ui.graphics.Color,
    container: androidx.compose.ui.graphics.Color
) {
    Surface(
        shape = RoundedCornerShape(999.dp),
        color = container
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Icon(icon, contentDescription = null, tint = tint, modifier = Modifier.size(13.dp))
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = tint,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}
