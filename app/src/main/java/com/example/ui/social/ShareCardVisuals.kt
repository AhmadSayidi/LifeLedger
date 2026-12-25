package com.example.ui.social

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.core.util.moodEmojiAndLabel
import com.example.ui.activity.MoodVisualPalette
import org.json.JSONObject

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun MoodBubbleShareVisual(
    payloadJson: String,
    accent: Color
) {
    val parsed = remember(payloadJson) {
        runCatching { JSONObject(payloadJson) }.getOrNull()
    }
    val total = parsed?.optInt("total", 0) ?: 0
    val pcts = remember(parsed) {
        val arr = parsed?.optJSONArray("pcts")
        (1..5).associateWith { lvl -> arr?.optInt(lvl - 1, 0) ?: 0 }
    }
    val counts = remember(parsed) {
        val arr = parsed?.optJSONArray("counts")
        (1..5).associateWith { lvl -> arr?.optInt(lvl - 1, 0) ?: 0 }
    }
    val gradientStops = remember(counts, total) {
        if (total <= 0) {
            listOf(Color(0xFFE9D5FF), Color(0xFFBFDBFE), Color(0xFFFCE7F3), Color(0xFFE9D5FF))
        } else {
            val list = mutableListOf<Color>()
            (5 downTo 1).forEach { lvl ->
                val c = (counts[lvl] ?: 0).coerceAtMost(8)
                repeat(c) { list.add(MoodVisualPalette.orbColor(lvl)) }
            }
            if (list.isEmpty()) listOf(accent, accent.copy(alpha = 0.6f), accent)
            else if (list.size == 1) listOf(list[0], list[0].copy(alpha = 0.7f), list[0])
            else list + list.first()
        }
    }

    Column(
        modifier = Modifier.fillMaxWidth(),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Canvas(modifier = Modifier.size(104.dp)) {
            val center = Offset(size.width / 2f, size.height / 2f)
            val radius = size.minDimension / 2f * 0.9f
            drawCircle(
                brush = Brush.sweepGradient(colors = gradientStops, center = center),
                radius = radius,
                center = center
            )
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(Color.White.copy(alpha = 0.65f), Color.Transparent),
                    center = Offset(center.x - radius * 0.3f, center.y - radius * 0.32f),
                    radius = radius * 0.75f
                ),
                radius = radius,
                center = center
            )
            drawCircle(
                color = Color.White.copy(alpha = 0.55f),
                radius = radius,
                center = center,
                style = Stroke(width = 2.dp.toPx())
            )
        }

        if (total > 0) {
            // Proportional bar
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(8.dp)
                    .clip(RoundedCornerShape(999.dp))
            ) {
                (5 downTo 1).forEach { lvl ->
                    val w = (counts[lvl] ?: 0).toFloat()
                    if (w > 0f) {
                        Box(
                            modifier = Modifier
                                .weight(w)
                                .height(8.dp)
                                .background(MoodVisualPalette.orbColor(lvl))
                        )
                    }
                }
            }

            FlowRow(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp, Alignment.CenterHorizontally),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                (5 downTo 1).forEach { lvl ->
                    val pct = pcts[lvl] ?: 0
                    if (pct > 0) {
                        Surface(
                            shape = RoundedCornerShape(999.dp),
                            color = MoodVisualPalette.pastelCellBg(lvl)
                        ) {
                            Text(
                                text = "${moodEmojiAndLabel(lvl).first} $pct%",
                                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                color = MoodVisualPalette.onPastelText(lvl),
                                modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp)
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun InsightsSummaryShareVisual(
    payloadJson: String,
    accent: Color,
    container: Color
) {
    val parsed = remember(payloadJson) {
        runCatching { JSONObject(payloadJson) }.getOrNull()
    }
    if (parsed == null) return
    val consistency = parsed.optInt("consistency", 0).coerceIn(0, 100)
    val productiveDay = parsed.optString("productiveDay", "-")
    val avgMood = parsed.optString("avgMood", "-")
    val completedDays = parsed.optInt("completedDays", 0)
    val note = parsed.optString("note", "")

    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = "Konsistensi Rutinitas",
                    style = MaterialTheme.typography.labelSmall,
                    color = Color(0xFF52525B)
                )
                Text(
                    text = "$consistency%",
                    style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                    color = accent
                )
            }
            LinearProgressIndicator(
                progress = { consistency / 100f },
                color = accent,
                trackColor = container,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(7.dp)
                    .clip(RoundedCornerShape(999.dp))
            )
        }
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            MiniInsightPill("Hari Produktif", productiveDay, container, accent, Modifier.weight(1f))
            MiniInsightPill("Rata-rata Mood", avgMood, container, accent, Modifier.weight(1f))
            MiniInsightPill("Hari Aktif", "${completedDays}h", container, accent, Modifier.weight(0.75f))
        }
        if (note.isNotBlank()) {
            Surface(
                shape = RoundedCornerShape(10.dp),
                color = container.copy(alpha = 0.5f)
            ) {
                Text(
                    text = note,
                    style = MaterialTheme.typography.labelSmall,
                    color = Color(0xFF27272A),
                    modifier = Modifier.padding(horizontal = 9.dp, vertical = 6.dp)
                )
            }
        }
    }
}

@Composable
private fun MiniInsightPill(
    label: String,
    value: String,
    bg: Color,
    accent: Color,
    modifier: Modifier = Modifier
) {
    Surface(
        shape = RoundedCornerShape(10.dp),
        color = bg.copy(alpha = 0.65f),
        modifier = modifier
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 6.dp, vertical = 5.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.sp),
                color = Color(0xFF52525B),
                maxLines = 1
            )
            Text(
                text = value,
                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                color = accent,
                maxLines = 1
            )
        }
    }
}

@Composable
fun MoodCalendarShareVisual(
    payloadJson: String
) {
    val parsed = remember(payloadJson) {
        runCatching { JSONObject(payloadJson) }.getOrNull()
    } ?: return
    val mode = parsed.optString("mode", "MONTH")
    if (mode == "MONTH") {
        val leading = parsed.optInt("leading", 0).coerceIn(0, 6)
        val arr = parsed.optJSONArray("days") ?: return
        val levels = List(arr.length()) { idx -> arr.optInt(idx, 0) }
        val dayHeaders = listOf("S", "S", "R", "K", "J", "S", "M")
        val totalCells = leading + levels.size
        val rows = (totalCells + 6) / 7
        Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
            Row(modifier = Modifier.fillMaxWidth()) {
                dayHeaders.forEach { d ->
                    Text(
                        text = d,
                        style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.sp, fontWeight = FontWeight.Bold),
                        color = Color(0xFF71717A),
                        textAlign = TextAlign.Center,
                        modifier = Modifier.weight(1f)
                    )
                }
            }
            for (r in 0 until rows) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(3.dp)
                ) {
                    for (c in 0..6) {
                        val idx = r * 7 + c - leading
                        if (idx in levels.indices) {
                            val lvl = levels[idx]
                            val bg = if (lvl in 1..5) MoodVisualPalette.pastelCellBg(lvl)
                            else Color(0xFFF4F4F5)
                            val fg = if (lvl in 1..5) MoodVisualPalette.onPastelText(lvl)
                            else Color(0xFFA1A1AA)
                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .aspectRatio(1.1f)
                                    .clip(RoundedCornerShape(5.dp))
                                    .background(bg),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = "${idx + 1}",
                                    style = MaterialTheme.typography.labelSmall.copy(fontSize = 8.sp, fontWeight = FontWeight.SemiBold),
                                    color = fg
                                )
                            }
                        } else {
                            Box(modifier = Modifier.weight(1f).aspectRatio(1.1f))
                        }
                    }
                }
            }
        }
    } else {
        val monthsArr = parsed.optJSONArray("months") ?: return
        val initials = listOf("J", "F", "M", "A", "M", "J", "J", "A", "S", "O", "N", "D")
        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
            for (m in 0 until minOf(12, monthsArr.length())) {
                val str = monthsArr.optString(m)
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(1.5.dp)
                ) {
                    Text(
                        text = initials[m],
                        style = MaterialTheme.typography.labelSmall.copy(fontSize = 8.sp, fontWeight = FontWeight.Bold),
                        color = Color(0xFF71717A),
                        modifier = Modifier.size(width = 11.dp, height = 8.dp)
                    )
                    for (d in 0 until 31) {
                        val lvl = str.getOrNull(d)?.digitToIntOrNull() ?: -1
                        val color = when (lvl) {
                            in 1..5 -> MoodVisualPalette.orbColor(lvl)
                            0 -> Color(0xFFE4E4E7)
                            else -> Color.Transparent
                        }
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .aspectRatio(1f)
                                .clip(CircleShape)
                                .background(color)
                        )
                    }
                }
            }
        }
    }
}
