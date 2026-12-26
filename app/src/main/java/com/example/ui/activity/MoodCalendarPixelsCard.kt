package com.example.ui.activity

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.Canvas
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
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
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
import androidx.compose.material.icons.outlined.BarChart
import androidx.compose.material.icons.outlined.CalendarMonth
import androidx.compose.material.icons.outlined.CalendarToday
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.History
import androidx.compose.material.icons.outlined.ShowChart
import androidx.compose.material3.FilterChip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import com.example.data.social.ShareableAppCard
import com.example.ui.social.InsightsShareCardBuilder
import kotlin.math.roundToInt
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
    // 0 = Kalender, 1 = Garis, 2 = Batang
    var chartMode by remember { mutableIntStateOf(0) }
    var monthOffset by remember { mutableIntStateOf(0) }
    var yearOffset by remember { mutableIntStateOf(0) }
    var selectedDateIso by remember { mutableStateOf(todayIso) }

    val daySummaryByDate = remember(moods) { MoodVisualPalette.aggregateMoodsByDate(moods) }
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
                    text = when {
                        chartMode == 1 -> "Grafik Tren Mood"
                        chartMode == 2 -> "Distribusi Mood"
                        isYearView -> "Year in Colours"
                        else -> "Kalender Mood"
                    },
                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                    color = MaterialTheme.colorScheme.onSurface
                )
                Text(
                    text = when (chartMode) {
                        1 -> "Rata-rata skor mood harian (1–5)"
                        2 -> "Frekuensi tiap jenis mood pada periode ini"
                        else -> "Warna dari mood dominan/rata-rata tiap hari"
                    },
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

        Spacer(Modifier.height(6.dp))

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            FilterChip(
                selected = chartMode == 0,
                onClick = { chartMode = 0 },
                leadingIcon = {
                    Icon(
                        Icons.Outlined.CalendarMonth,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp)
                    )
                },
                label = { Text("Kalender", style = MaterialTheme.typography.labelSmall) },
                modifier = Modifier.testTag("mood_chart_mode_calendar")
            )
            FilterChip(
                selected = chartMode == 1,
                onClick = { chartMode = 1 },
                leadingIcon = {
                    Icon(
                        Icons.Outlined.ShowChart,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp)
                    )
                },
                label = { Text("Garis", style = MaterialTheme.typography.labelSmall) },
                modifier = Modifier.testTag("mood_chart_mode_line")
            )
            FilterChip(
                selected = chartMode == 2,
                onClick = { chartMode = 2 },
                leadingIcon = {
                    Icon(
                        Icons.Outlined.BarChart,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp)
                    )
                },
                label = { Text("Batang", style = MaterialTheme.typography.labelSmall) },
                modifier = Modifier.testTag("mood_chart_mode_bar")
            )
        }

        Spacer(Modifier.height(8.dp))

        // Shared period selector (Month / Year)
        val activeCalendar = remember(monthOffset) {
            Calendar.getInstance().apply {
                set(Calendar.DAY_OF_MONTH, 1)
                add(Calendar.MONTH, monthOffset)
            }
        }
        val activeYear = remember(yearOffset) {
            Calendar.getInstance().apply { add(Calendar.YEAR, yearOffset) }.get(Calendar.YEAR)
        }
        val monthTitle = remember(monthOffset) {
            SimpleDateFormat("MMMM yyyy", calLocaleId).format(activeCalendar.time)
                .replaceFirstChar { it.uppercase() }
        }
        val monthPrefix = remember(activeCalendar) {
            String.format(
                Locale.US,
                "%04d-%02d",
                activeCalendar.get(Calendar.YEAR),
                activeCalendar.get(Calendar.MONTH) + 1
            )
        }
        val yearPrefix = activeYear.toString()
        val scopedMoods = remember(moods, isYearView, monthPrefix, yearPrefix) {
            if (isYearView) moods.filter { it.logDate.startsWith(yearPrefix) }
            else moods.filter { it.logDate.startsWith(monthPrefix) }
        }
        val scopedDayCount = remember(scopedMoods) {
            scopedMoods.map { it.logDate }.toSet().size
        }

        if (chartMode != 0) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                IconButton(
                    onClick = { if (isYearView) yearOffset -= 1 else monthOffset -= 1 },
                    modifier = Modifier.testTag("mood_chart_prev_period")
                ) {
                    Icon(Icons.AutoMirrored.Outlined.KeyboardArrowLeft, contentDescription = "Periode sebelumnya")
                }
                Text(
                    text = if (isYearView) "$activeYear ($scopedDayCount hari)" else monthTitle,
                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold)
                )
                IconButton(
                    onClick = { if (isYearView) yearOffset += 1 else monthOffset += 1 },
                    modifier = Modifier.testTag("mood_chart_next_period")
                ) {
                    Icon(Icons.AutoMirrored.Outlined.KeyboardArrowRight, contentDescription = "Periode berikutnya")
                }
            }
            Spacer(Modifier.height(6.dp))
            if (chartMode == 1) {
                MoodTrendLineChart(
                    isYearView = isYearView,
                    calendar = activeCalendar,
                    targetYear = activeYear,
                    daySummaryByDate = daySummaryByDate,
                    scopedMoods = scopedMoods
                )
            } else {
                MoodFrequencyBarChart(scopedMoods = scopedMoods)
            }
        } else if (!isYearView) {
            val calendar = activeCalendar
            val monthTitleHeader = monthTitle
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
                Text(monthTitleHeader, style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold))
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
                                val daySummary = daySummaryByDate[iso]
                                val hasExtras = habitLogsByDate[iso].orEmpty().any { it.completed } ||
                                    activitiesByDate[iso].orEmpty().isNotEmpty() ||
                                    schedulesByDate[iso].orEmpty().isNotEmpty()
                                val isToday = iso == todayIso
                                val isSelected = iso == selectedDateIso
                                val isFuture = iso > todayIso

                                val bg = daySummary?.let { MoodVisualPalette.pastelCellBg(it.dominantLevel) }
                                    ?: MaterialTheme.colorScheme.surfaceContainerHigh
                                val fg = daySummary?.let { MoodVisualPalette.onPastelText(it.dominantLevel) }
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
                                                fontWeight = if (isToday || isSelected || daySummary != null) FontWeight.Bold else FontWeight.Normal
                                            ),
                                            color = fg
                                        )
                                        if (daySummary != null && daySummary.entryCount > 1) {
                                            Box(
                                                modifier = Modifier
                                                    .align(Alignment.TopEnd)
                                                    .padding(3.dp)
                                                    .size(5.dp)
                                                    .clip(CircleShape)
                                                    .background(fg.copy(alpha = 0.72f))
                                            )
                                        }
                                        if (hasExtras) {
                                            Box(
                                                modifier = Modifier
                                                    .align(Alignment.BottomCenter)
                                                    .padding(bottom = 3.dp)
                                                    .size(4.dp)
                                                    .clip(CircleShape)
                                                    .background(
                                                        if (daySummary != null) fg.copy(alpha = 0.7f)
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
            val targetYear = activeYear
            val yearDaySummaries = remember(daySummaryByDate, yearPrefix) {
                daySummaryByDate.filterKeys { it.startsWith(yearPrefix) }.values
            }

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
                    text = "$targetYear (${yearDaySummaries.size} hari)",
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
                                    val daySummary = daySummaryByDate[iso]
                                    val isSelected = iso == selectedDateIso
                                    val isToday = iso == todayIso
                                    val cellColor = daySummary?.let { MoodVisualPalette.orbColor(it.dominantLevel) }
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
                    val count = yearDaySummaries.count { it.dominantLevel == lvl }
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

        // Compact legend strip for Month Calendar view
        if (chartMode == 0 && !isYearView) {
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
            daySummary = daySummaryByDate[selectedDateIso],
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
    daySummary: DayMoodSummary?,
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
            if (daySummary != null) {
                val (emoji, label) = moodEmojiAndLabel(daySummary.dominantLevel)
                Surface(
                    shape = RoundedCornerShape(999.dp),
                    color = MoodVisualPalette.pastelCellBg(daySummary.dominantLevel)
                ) {
                    Text(
                        text = if (daySummary.entryCount > 1) {
                            "$emoji $label • ${String.format(Locale.US, "%.1f", daySummary.avgScore)}/5"
                        } else {
                            "$emoji $label"
                        },
                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                        color = MoodVisualPalette.onPastelText(daySummary.dominantLevel),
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

        if (daySummary != null && daySummary.entryCount > 1) {
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                daySummary.entries.forEach { entry ->
                    val slotIdx = MoodVisualPalette.slotIndexForTime(entry.recordedAt)
                    val (emoji, _) = moodEmojiAndLabel(entry.moodLevel)
                    Surface(
                        shape = RoundedCornerShape(999.dp),
                        color = MoodVisualPalette.pastelCellBg(entry.moodLevel).copy(alpha = 0.65f)
                    ) {
                        Text(
                            text = "${MoodVisualPalette.slotShortLabel(slotIdx)} $emoji",
                            style = MaterialTheme.typography.labelSmall,
                            color = MoodVisualPalette.onPastelText(entry.moodLevel),
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                        )
                    }
                }
            }
        }

        val noteText = daySummary?.entries?.lastOrNull { it.note.isNotBlank() }?.note
        if (!noteText.isNullOrBlank()) {
            Text(
                text = "“$noteText”",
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

@Composable
private fun MoodTrendLineChart(
    isYearView: Boolean,
    calendar: Calendar,
    targetYear: Int,
    daySummaryByDate: Map<String, DayMoodSummary>,
    scopedMoods: List<MoodLogEntity>
) {
    val primary = MaterialTheme.colorScheme.primary
    val gridColor = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f)
    val points: List<Pair<String, Double>> = remember(isYearView, calendar, targetYear, daySummaryByDate) {
        if (isYearView) {
            (0..11).mapNotNull { m ->
                val prefix = String.format(Locale.US, "%04d-%02d", targetYear, m + 1)
                val monthDays = daySummaryByDate.filterKeys { it.startsWith(prefix) }.values
                if (monthDays.isEmpty()) null
                else monthInitials[m] to monthDays.map { it.avgScore }.average()
            }
        } else {
            val year = calendar.get(Calendar.YEAR)
            val monthZero = calendar.get(Calendar.MONTH)
            val daysInMonth = calendar.getActualMaximum(Calendar.DAY_OF_MONTH)
            (1..daysInMonth).mapNotNull { d ->
                val iso = String.format(Locale.US, "%04d-%02d-%02d", year, monthZero + 1, d)
                daySummaryByDate[iso]?.let { "$d" to it.avgScore }
            }
        }
    }

    if (points.isEmpty()) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(140.dp),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = "Belum ada data mood pada periode ini.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        return
    }

    val avgScore = remember(scopedMoods) {
        if (scopedMoods.isEmpty()) 0.0 else scopedMoods.map { it.moodLevel }.average()
    }
    val minScore = points.minOf { it.second }
    val maxScore = points.maxOf { it.second }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("mood_line_chart"),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            ChartStatPill(
                label = "Rata-rata",
                value = String.format(Locale.US, "%.1f/5", avgScore),
                modifier = Modifier.weight(1f)
            )
            ChartStatPill(
                label = "Tertinggi",
                value = String.format(Locale.US, "%.1f", maxScore),
                modifier = Modifier.weight(1f)
            )
            ChartStatPill(
                label = "Terendah",
                value = String.format(Locale.US, "%.1f", minScore),
                modifier = Modifier.weight(1f)
            )
        }

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(164.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(
                modifier = Modifier
                    .width(24.dp)
                    .fillMaxHeight()
                    .padding(vertical = 8.dp),
                verticalArrangement = Arrangement.SpaceBetween,
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                (5 downTo 1).forEach { lvl ->
                    Text(
                        text = moodEmojiAndLabel(lvl).first,
                        fontSize = 11.sp
                    )
                }
            }
            Canvas(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxHeight()
                    .padding(vertical = 12.dp, horizontal = 6.dp)
            ) {
                val w = size.width
                val h = size.height
                val dash = PathEffect.dashPathEffect(floatArrayOf(8f, 8f), 0f)
                (0..4).forEach { i ->
                    val y = h * (i / 4f)
                    drawLine(
                        color = gridColor,
                        start = Offset(0f, y),
                        end = Offset(w, y),
                        strokeWidth = 1.dp.toPx(),
                        pathEffect = dash
                    )
                }

                val stepX = if (points.size <= 1) 0f else w / (points.size - 1)
                val coords = points.mapIndexed { idx, (_, score) ->
                    val x = if (points.size <= 1) w / 2f else idx * stepX
                    val yNorm = ((score - 1.0) / 4.0).toFloat().coerceIn(0f, 1f)
                    val y = h * (1f - yNorm)
                    Offset(x, y)
                }

                if (coords.size >= 2) {
                    val linePath = Path().apply {
                        moveTo(coords.first().x, coords.first().y)
                        coords.drop(1).forEach { pt -> lineTo(pt.x, pt.y) }
                    }
                    val fillPath = Path().apply {
                        addPath(linePath)
                        lineTo(coords.last().x, h)
                        lineTo(coords.first().x, h)
                        close()
                    }
                    drawPath(
                        path = fillPath,
                        brush = Brush.verticalGradient(
                            colors = listOf(primary.copy(alpha = 0.28f), Color.Transparent)
                        )
                    )
                    drawPath(
                        path = linePath,
                        color = primary,
                        style = Stroke(width = 2.5.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round)
                    )
                }

                coords.forEachIndexed { idx, pt ->
                    val lvl = points[idx].second.roundToInt().coerceIn(1, 5)
                    drawCircle(
                        color = Color.White,
                        radius = 5.dp.toPx(),
                        center = pt
                    )
                    drawCircle(
                        color = MoodVisualPalette.orbColor(lvl),
                        radius = 3.5.dp.toPx(),
                        center = pt
                    )
                }
            }
        }

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 24.dp, end = 4.dp),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            val firstLabel = if (isYearView) points.first().first else "Tgl ${points.first().first}"
            val lastLabel = if (isYearView) points.last().first else "Tgl ${points.last().first}"
            Text(firstLabel, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Text(
                text = "${points.size} titik (${scopedMoods.size} entri)",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            if (points.size > 1) {
                Text(lastLabel, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    }
}

@Composable
private fun MoodFrequencyBarChart(
    scopedMoods: List<MoodLogEntity>
) {
    if (scopedMoods.isEmpty()) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(140.dp),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = "Belum ada data mood pada periode ini.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        return
    }

    val total = scopedMoods.size
    val counts = remember(scopedMoods) {
        (1..5).associateWith { lvl -> scopedMoods.count { it.moodLevel == lvl } }
    }
    val maxCount = (counts.values.maxOrNull() ?: 1).coerceAtLeast(1)

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("mood_bar_chart"),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        (5 downTo 1).forEach { lvl ->
            val count = counts[lvl] ?: 0
            val pct = (count * 100.0 / total).roundToInt()
            val ratio = count.toFloat() / maxCount.toFloat()
            val (emoji, _) = moodEmojiAndLabel(lvl)

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text(text = emoji, fontSize = 18.sp)
                Text(
                    text = MoodVisualPalette.shortLabel(lvl),
                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Medium),
                    color = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.width(48.dp)
                )
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .height(16.dp)
                        .clip(RoundedCornerShape(999.dp))
                        .background(MaterialTheme.colorScheme.surfaceContainerHigh)
                ) {
                    if (ratio > 0f) {
                        Box(
                            modifier = Modifier
                                .fillMaxHeight()
                                .fillMaxWidth(ratio.coerceIn(0.06f, 1f))
                                .clip(RoundedCornerShape(999.dp))
                                .background(MoodVisualPalette.orbColor(lvl))
                        )
                    }
                }
                Text(
                    text = "$count ($pct%)",
                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.End,
                    modifier = Modifier.width(56.dp)
                )
            }
        }
        Text(
            text = "Total $total check-in mood pada periode ini",
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
            modifier = Modifier.fillMaxWidth()
        )
    }
}

@Composable
private fun ChartStatPill(
    label: String,
    value: String,
    modifier: Modifier = Modifier
) {
    Surface(
        shape = RoundedCornerShape(10.dp),
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.4f)),
        modifier = modifier
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 6.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(
                text = value,
                style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                color = MaterialTheme.colorScheme.onSurface
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}
