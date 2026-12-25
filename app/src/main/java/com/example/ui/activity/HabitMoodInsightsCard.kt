package com.example.ui.activity

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.CalendarMonth
import androidx.compose.material.icons.outlined.Insights
import androidx.compose.material.icons.outlined.Mood
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import com.example.data.social.ShareableAppCard
import com.example.ui.social.InsightsShareCardBuilder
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
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.core.util.HabitMoodInsightsCalculator
import com.example.core.util.moodEmojiAndLabel
import com.example.core.util.todayIsoDate
import com.example.data.local.entity.ActivityLogEntity
import com.example.data.local.entity.HabitEntity
import com.example.data.local.entity.HabitLogEntity
import com.example.data.local.entity.MoodLogEntity
import com.example.data.local.entity.ScheduleEntity
import com.example.ui.components.LedgerCard
import com.example.ui.theme.LocalSemanticColors
import java.util.Locale
import kotlin.math.roundToInt

@Composable
fun HabitMoodInsightsCard(
    habits: List<HabitEntity>,
    habitLogs: List<HabitLogEntity>,
    moods: List<MoodLogEntity>,
    activities: List<ActivityLogEntity> = emptyList(),
    schedules: List<ScheduleEntity> = emptyList(),
    onShareCard: ((ShareableAppCard) -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    val semantic = LocalSemanticColors.current
    val todayIso = todayIsoDate()
    val monthPrefix = todayIso.take(7)
    var trendDays by remember { mutableIntStateOf(14) }

    val insight = remember(habits, habitLogs, moods, todayIso) {
        HabitMoodInsightsCalculator.calculateForCurrentMonth(habits, habitLogs, moods, todayIso)
    }
    val scheduleNote = remember(moods, schedules, monthPrefix) {
        HabitMoodInsightsCalculator.computeScheduleCorrelationNote(
            moods = moods,
            scheduleDates = schedules.map { MoodVisualPalette.epochMillisToIsoDate(it.startTime) },
            monthPrefix = monthPrefix
        )
    }
    val activeHabitIds = remember(habits) { habits.map { it.id }.toSet() }
    val trendPoints = remember(moods, habitLogs, activeHabitIds, activities, trendDays, todayIso) {
        HabitMoodInsightsCalculator.computeDailyTrendPoints(
            moods = moods,
            habitLogs = habitLogs,
            activeHabitIds = activeHabitIds,
            activityDates = activities.map { it.logDate },
            daysCount = trendDays,
            todayIso = todayIso
        )
    }

    LedgerCard(
        modifier = modifier.testTag("activity_insights_card"),
        containerColor = MaterialTheme.colorScheme.surfaceContainerLowest,
        borderColor = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f),
        contentPadding = PaddingValues(14.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    imageVector = Icons.Outlined.Insights,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(20.dp)
                )
                Spacer(Modifier.width(8.dp))
                Text(
                    text = "Insights Bulan Ini",
                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                    color = MaterialTheme.colorScheme.onSurface
                )
            }
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = insight.monthLabel,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                if (onShareCard != null) {
                    IconButton(
                        onClick = {
                            onShareCard(
                                InsightsShareCardBuilder.buildInsightsSummaryCard(
                                    habits = habits,
                                    habitLogs = habitLogs,
                                    moods = moods,
                                    schedules = schedules,
                                    todayIso = todayIso
                                )
                            )
                        },
                        modifier = Modifier.testTag("insights_card_share_btn")
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.AutoAwesome,
                            contentDescription = "Bagikan Momen Insights",
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }
            }
        }

        Spacer(Modifier.height(10.dp))

        // Consistency bar
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "Skor Konsistensi Rutinitas",
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Text(
                text = "${insight.consistencyPercent}%",
                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                color = when {
                    insight.consistencyPercent >= 70 -> semantic.income
                    insight.consistencyPercent >= 40 -> semantic.business
                    else -> MaterialTheme.colorScheme.onSurface
                }
            )
        }
        Spacer(Modifier.height(6.dp))
        LinearProgressIndicator(
            progress = { (insight.consistencyPercent / 100f).coerceIn(0f, 1f) },
            modifier = Modifier
                .fillMaxWidth()
                .height(8.dp)
                .clip(RoundedCornerShape(4.dp)),
            color = when {
                insight.consistencyPercent >= 70 -> semantic.income
                insight.consistencyPercent >= 40 -> semantic.business
                else -> MaterialTheme.colorScheme.primary
            },
            trackColor = MaterialTheme.colorScheme.surfaceContainerHigh
        )
        if (insight.expectedSlotsCount > 0) {
            Spacer(Modifier.height(4.dp))
            Text(
                text = "${insight.totalCompletions} dari ${insight.expectedSlotsCount} target harian bulan ini (${insight.completedDaysCount} hari aktif)",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }

        Spacer(Modifier.height(12.dp))

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = MaterialTheme.colorScheme.surfaceContainerLow,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.35f)),
                modifier = Modifier.weight(1f)
            ) {
                Column(modifier = Modifier.padding(10.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        Icon(Icons.Outlined.CalendarMonth, contentDescription = null, tint = semantic.transfer, modifier = Modifier.size(14.dp))
                        Text("Hari Produktif", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    Spacer(Modifier.height(4.dp))
                    Text(
                        text = insight.mostProductiveDay ?: "Belum ada",
                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    if (insight.mostProductiveDay != null) {
                        Text(
                            text = "${insight.mostProductiveCount} selesai",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }

            Surface(
                shape = RoundedCornerShape(12.dp),
                color = MaterialTheme.colorScheme.surfaceContainerLow,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.35f)),
                modifier = Modifier.weight(1f)
            ) {
                Column(modifier = Modifier.padding(10.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        Icon(Icons.Outlined.Mood, contentDescription = null, tint = semantic.income, modifier = Modifier.size(14.dp))
                        Text("Rata-rata Mood", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    Spacer(Modifier.height(4.dp))
                    val avgMood = insight.avgMoodScore
                    if (avgMood != null) {
                        val (emoji, label) = moodEmojiAndLabel(avgMood.roundToInt().coerceIn(1, 5))
                        Text(
                            text = "$emoji ${String.format(Locale.US, "%.1f", avgMood)}/5",
                            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = "$label • ${insight.moodCount} hari",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    } else {
                        Text(
                            text = "Belum ada",
                            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }
                }
            }
        }

        Spacer(Modifier.height(10.dp))

        // Auto-correlation strip (Rutinitas + Jadwal Padat)
        Surface(
            shape = RoundedCornerShape(12.dp),
            color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.35f),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier.padding(10.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.Top,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(
                        imageVector = Icons.Outlined.AutoAwesome,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(18.dp).padding(top = 1.dp)
                    )
                    Text(
                        text = insight.topHabitMoodCorrelation
                            ?: "Catat mood dan centang rutinitas di hari yang sama untuk melihat pola hubungan antara rutinitas dan perasaanmu.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }
                if (!scheduleNote.isNullOrBlank()) {
                    Text(
                        text = scheduleNote,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(start = 26.dp)
                    )
                }
            }
        }

        Spacer(Modifier.height(12.dp))
        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.4f))
        Spacer(Modifier.height(10.dp))

        // Mini Bullet-Journal Trend Chart (Mood line vs Rutinitas + Aktivitas bars)
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(
                text = "Tren Mood vs Aktivitas",
                style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                color = MaterialTheme.colorScheme.onSurface
            )
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                listOf(7, 14, 30).forEach { d ->
                    FilterChip(
                        selected = trendDays == d,
                        onClick = { trendDays = d },
                        label = { Text("${d}H", style = MaterialTheme.typography.labelSmall) },
                        modifier = Modifier.testTag("insights_trend_${d}d")
                    )
                }
            }
        }

        Spacer(Modifier.height(6.dp))

        BulletJournalTrendChart(
            points = trendPoints,
            modifier = Modifier
                .fillMaxWidth()
                .height(124.dp)
        )

        Spacer(Modifier.height(6.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(14.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                Box(
                    modifier = Modifier
                        .size(8.dp)
                        .clip(CircleShape)
                        .background(MaterialTheme.colorScheme.primary)
                )
                Text(
                    "Skor Mood (1–5)",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                Box(
                    modifier = Modifier
                        .size(10.dp, 8.dp)
                        .clip(RoundedCornerShape(2.dp))
                        .background(MaterialTheme.colorScheme.secondary.copy(alpha = 0.45f))
                )
                Text(
                    "Rutinitas & Aktivitas",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

@Composable
private fun BulletJournalTrendChart(
    points: List<HabitMoodInsightsCalculator.DailyTrendPoint>,
    modifier: Modifier = Modifier
) {
    if (points.isEmpty()) return
    val lineColor = MaterialTheme.colorScheme.primary
    val barColor = MaterialTheme.colorScheme.secondary.copy(alpha = 0.35f)
    val gridColor = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f)
    val dotCenterBg = MaterialTheme.colorScheme.surfaceContainerLowest
    val maxBarCount = remember(points) {
        (points.maxOfOrNull { it.routineAndActivityCount } ?: 1).coerceAtLeast(1)
    }

    Column(modifier = modifier) {
        Canvas(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f)
                .padding(horizontal = 4.dp, vertical = 4.dp)
        ) {
            val w = size.width
            val h = size.height
            val dash = PathEffect.dashPathEffect(floatArrayOf(6f, 6f))

            // Bullet-journal dotted horizontal guide lines (levels 1, 3, 5)
            listOf(0f, 0.5f, 1f).forEach { frac ->
                val y = h * frac
                drawLine(
                    color = gridColor,
                    start = Offset(0f, y),
                    end = Offset(w, y),
                    strokeWidth = 1.5f,
                    pathEffect = dash
                )
            }

            val stepX = if (points.size > 1) w / (points.size - 1).toFloat() else w
            val barWidth = (stepX * 0.52f).coerceIn(4f, 22f)

            // Draw routine + activity bars behind mood line
            points.forEachIndexed { idx, pt ->
                if (pt.routineAndActivityCount > 0) {
                    val xCenter = if (points.size > 1) idx * stepX else w / 2f
                    val barH = (pt.routineAndActivityCount.toFloat() / maxBarCount.toFloat()) * (h * 0.85f)
                    drawRoundRect(
                        color = barColor,
                        topLeft = Offset(xCenter - barWidth / 2f, h - barH),
                        size = Size(barWidth, barH),
                        cornerRadius = CornerRadius(4f, 4f)
                    )
                }
            }

            // Connect recorded mood levels with a smooth line
            val path = Path()
            var hasStarted = false
            points.forEachIndexed { idx, pt ->
                val lvl = pt.moodLevel ?: return@forEachIndexed
                val x = if (points.size > 1) idx * stepX else w / 2f
                val normY = 1f - ((lvl - 1).toFloat() / 4f)
                val y = (normY * (h - 10f)) + 5f
                if (!hasStarted) {
                    path.moveTo(x, y)
                    hasStarted = true
                } else {
                    path.lineTo(x, y)
                }
            }
            if (hasStarted) {
                drawPath(
                    path = path,
                    color = lineColor,
                    style = Stroke(width = 4f, cap = StrokeCap.Round, join = StrokeJoin.Round)
                )
            }

            // Draw color-coded dots per mood point
            points.forEachIndexed { idx, pt ->
                val lvl = pt.moodLevel ?: return@forEachIndexed
                val x = if (points.size > 1) idx * stepX else w / 2f
                val normY = 1f - ((lvl - 1).toFloat() / 4f)
                val y = (normY * (h - 10f)) + 5f
                drawCircle(
                    color = dotCenterBg,
                    radius = if (points.size <= 14) 7f else 5f,
                    center = Offset(x, y)
                )
                drawCircle(
                    color = MoodVisualPalette.orbColor(lvl),
                    radius = if (points.size <= 14) 5f else 3.5f,
                    center = Offset(x, y)
                )
            }
        }

        // Sparse X-axis labels
        val tickStep = when {
            points.size <= 7 -> 1
            points.size <= 14 -> 3
            else -> 6
        }
        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 4.dp),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            points.forEachIndexed { idx, pt ->
                if (idx % tickStep == 0 || idx == points.lastIndex) {
                    Text(
                        text = pt.shortLabel,
                        style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.sp),
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }
    }
}
