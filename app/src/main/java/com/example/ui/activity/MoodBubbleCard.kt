package com.example.ui.activity

import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import com.example.data.social.ShareableAppCard
import com.example.ui.social.InsightsShareCardBuilder
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.core.util.moodEmojiAndLabel
import com.example.core.util.todayIsoDate
import com.example.data.local.entity.MoodLogEntity
import com.example.ui.components.LedgerCard
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin

@Composable
fun MoodBubbleCard(
    moods: List<MoodLogEntity>,
    onShareCard: ((ShareableAppCard) -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    val todayIso = todayIsoDate()
    val todayMonthPrefix = todayIso.take(7)
    // 0 = Hari Ini, 1 = Bulan, 2 = Semua
    var scopeMode by remember { mutableStateOf(1) }

    val filteredMoods = remember(moods, scopeMode, todayIso, todayMonthPrefix) {
        when (scopeMode) {
            0 -> moods.filter { it.logDate == todayIso }
            1 -> moods.filter { it.logDate.startsWith(todayMonthPrefix) }
            else -> moods
        }
    }

    val totalCount = filteredMoods.size
    val uniqueDaysCount = remember(filteredMoods) {
        filteredMoods.map { it.logDate }.toSet().size
    }
    val countsByLevel = remember(filteredMoods) {
        (1..5).associateWith { lvl -> filteredMoods.count { it.moodLevel == lvl } }
    }
    val pctByLevel = remember(countsByLevel, totalCount) {
        if (totalCount == 0) {
            (1..5).associateWith { 0 }
        } else {
            (1..5).associateWith { lvl ->
                ((countsByLevel[lvl] ?: 0) * 100.0 / totalCount).roundToInt()
            }
        }
    }

    // Build ordered gradient color stops proportional to mood percentages
    val gradientColors = remember(countsByLevel, totalCount) {
        if (totalCount == 0) {
            listOf(Color(0xFFE9D5FF), Color(0xFFBFDBFE), Color(0xFFFCE7F3), Color(0xFFE9D5FF))
        } else {
            val stops = mutableListOf<Color>()
            (5 downTo 1).forEach { lvl ->
                val count = countsByLevel[lvl] ?: 0
                repeat(count.coerceAtMost(12)) {
                    stops.add(MoodVisualPalette.orbColor(lvl))
                }
            }
            if (stops.size == 1) {
                listOf(stops[0], stops[0].copy(alpha = 0.72f), stops[0])
            } else {
                stops + stops.first()
            }
        }
    }

    val dominantLevel = remember(countsByLevel, totalCount) {
        if (totalCount == 0) null
        else countsByLevel.entries.maxWithOrNull(compareBy({ it.value }, { it.key }))?.key
    }
    val dominantPct = dominantLevel?.let { pctByLevel[it] ?: 0 } ?: 0
    val dominantScale by animateFloatAsState(
        targetValue = if (totalCount > 0) 1f else 0.96f,
        animationSpec = spring(stiffness = Spring.StiffnessLow),
        label = "moodBubbleScale"
    )

    LedgerCard(
        modifier = modifier.testTag("mood_bubble_card"),
        containerColor = MaterialTheme.colorScheme.surfaceContainerLowest,
        borderColor = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f),
        contentPadding = PaddingValues(16.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "Mood Bubble",
                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                    color = MaterialTheme.colorScheme.onSurface
                )
                Text(
                    text = when {
                        totalCount == 0 && scopeMode == 0 -> "Check-in tiap 4 jam untuk isi gradasi hari ini"
                        totalCount == 0 -> "Catat mood untuk mengisi bola warnamu"
                        scopeMode == 0 -> "Komposisi $totalCount check-in hari ini"
                        else -> "Komposisi $totalCount entri • $uniqueDaysCount hari tercatat"
                    },
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            if (onShareCard != null) {
                IconButton(
                    onClick = {
                        onShareCard(
                            InsightsShareCardBuilder.buildMoodBubbleCard(moods, allTime = scopeMode == 2)
                        )
                    },
                    modifier = Modifier.testTag("mood_bubble_share_btn")
                ) {
                    Icon(
                        imageVector = Icons.Outlined.AutoAwesome,
                        contentDescription = "Bagikan Momen Mood Bubble",
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(18.dp)
                    )
                }
            }
        }
        Spacer(Modifier.height(6.dp))
        Row(
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            FilterChip(
                selected = scopeMode == 0,
                onClick = { scopeMode = 0 },
                label = { Text("Hari Ini", style = MaterialTheme.typography.labelSmall) },
                modifier = Modifier.testTag("mood_bubble_scope_today")
            )
            FilterChip(
                selected = scopeMode == 1,
                onClick = { scopeMode = 1 },
                label = { Text("Bulan", style = MaterialTheme.typography.labelSmall) },
                modifier = Modifier.testTag("mood_bubble_scope_month")
            )
            FilterChip(
                selected = scopeMode == 2,
                onClick = { scopeMode = 2 },
                label = { Text("Semua", style = MaterialTheme.typography.labelSmall) },
                modifier = Modifier.testTag("mood_bubble_scope_all")
            )
        }

        Spacer(Modifier.height(14.dp))

        // Dynamic Widgetable-inspired Mood Bubble Orb
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(180.dp),
            contentAlignment = Alignment.Center
        ) {
            val haloColor = dominantLevel?.let { MoodVisualPalette.orbColor(it) }
                ?: MaterialTheme.colorScheme.primary
            val rimWhite = Color.White

            Canvas(modifier = Modifier.size(176.dp)) {
                val center = Offset(size.width / 2f, size.height / 2f)
                val outerRadius = (size.minDimension / 2f) * dominantScale

                // Soft ambient halo
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(
                            haloColor.copy(alpha = 0.28f),
                            haloColor.copy(alpha = 0.08f),
                            Color.Transparent
                        ),
                        center = center,
                        radius = outerRadius * 1.12f
                    ),
                    radius = outerRadius * 1.12f,
                    center = center
                )

                val orbRadius = outerRadius * 0.84f

                // Main sweep gradient blending actual mood proportions
                drawCircle(
                    brush = Brush.sweepGradient(colors = gradientColors, center = center),
                    radius = orbRadius,
                    center = center
                )

                // Soft radial inner blobs for organic Widgetable mixing feel
                if (totalCount > 0) {
                    val activeLevels = (5 downTo 1).filter { (countsByLevel[it] ?: 0) > 0 }
                    var angleCursor = -PI / 2.0
                    activeLevels.forEach { lvl ->
                        val ratio = (countsByLevel[lvl] ?: 0).toDouble() / totalCount.toDouble()
                        val midAngle = angleCursor + (ratio * PI)
                        val blobOffset = Offset(
                            x = center.x + (cos(midAngle) * orbRadius * 0.34f).toFloat(),
                            y = center.y + (sin(midAngle) * orbRadius * 0.34f).toFloat()
                        )
                        val blobColor = MoodVisualPalette.orbColor(lvl)
                        drawCircle(
                            brush = Brush.radialGradient(
                                colors = listOf(
                                    blobColor.copy(alpha = 0.88f),
                                    blobColor.copy(alpha = 0.25f),
                                    Color.Transparent
                                ),
                                center = blobOffset,
                                radius = orbRadius * (0.48f + (ratio.toFloat() * 0.32f))
                            ),
                            radius = orbRadius * 0.88f,
                            center = center
                        )
                        angleCursor += ratio * 2.0 * PI
                    }
                }

                // Soft translucent glassy sheen over the top half
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(
                            rimWhite.copy(alpha = 0.58f),
                            rimWhite.copy(alpha = 0.14f),
                            Color.Transparent
                        ),
                        center = Offset(center.x - orbRadius * 0.28f, center.y - orbRadius * 0.32f),
                        radius = orbRadius * 0.92f
                    ),
                    radius = orbRadius,
                    center = center
                )

                // Small specular drop highlight
                drawCircle(
                    color = rimWhite.copy(alpha = 0.65f),
                    radius = orbRadius * 0.11f,
                    center = Offset(center.x - orbRadius * 0.34f, center.y - orbRadius * 0.36f)
                )

                // Crisp inner pearl ring
                drawCircle(
                    color = rimWhite.copy(alpha = 0.5f),
                    radius = orbRadius - 2f,
                    center = center,
                    style = Stroke(width = 3f)
                )
            }

            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                if (dominantLevel != null) {
                    val (emoji, label) = moodEmojiAndLabel(dominantLevel)
                    Text(text = emoji, fontSize = 44.sp)
                    Spacer(Modifier.height(2.dp))
                    Surface(
                        shape = RoundedCornerShape(999.dp),
                        color = Color.White.copy(alpha = 0.86f)
                    ) {
                        Text(
                            text = "$label $dominantPct%",
                            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                            color = Color(0xFF18181B),
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 3.dp)
                        )
                    }
                } else {
                    Text(text = "🫧", fontSize = 40.sp)
                    Spacer(Modifier.height(4.dp))
                    Text(
                        text = "Belum ada data",
                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                        color = Color(0xFF3F3F46)
                    )
                }
            }
        }

        Spacer(Modifier.height(12.dp))

        // Segmented proportional bar
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(8.dp)
                .clip(RoundedCornerShape(999.dp))
                .background(MaterialTheme.colorScheme.surfaceContainerHigh)
        ) {
            if (totalCount > 0) {
                (5 downTo 1).forEach { lvl ->
                    val count = countsByLevel[lvl] ?: 0
                    if (count > 0) {
                        Box(
                            modifier = Modifier
                                .weight(count.toFloat())
                                .fillMaxSize()
                                .background(MoodVisualPalette.orbColor(lvl))
                        )
                    }
                }
            }
        }

        Spacer(Modifier.height(12.dp))

        // Percentage breakdown row
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            (5 downTo 1).forEach { lvl ->
                val (emoji, _) = moodEmojiAndLabel(lvl)
                val pct = pctByLevel[lvl] ?: 0
                val hasValue = (countsByLevel[lvl] ?: 0) > 0
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = if (hasValue) MoodVisualPalette.pastelCellBg(lvl).copy(alpha = 0.65f)
                    else MaterialTheme.colorScheme.surfaceContainerLow,
                    border = BorderStroke(
                        width = 1.dp,
                        color = if (hasValue) MoodVisualPalette.orbColor(lvl).copy(alpha = 0.38f)
                        else MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.35f)
                    ),
                    modifier = Modifier.weight(1f)
                ) {
                    Column(
                        modifier = Modifier.padding(vertical = 8.dp, horizontal = 2.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Text(text = emoji, fontSize = 18.sp)
                        Spacer(Modifier.height(2.dp))
                        Text(
                            text = "$pct%",
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontWeight = if (hasValue) FontWeight.Bold else FontWeight.Normal
                            ),
                            color = if (hasValue) MoodVisualPalette.onPastelText(lvl)
                            else MaterialTheme.colorScheme.onSurfaceVariant,
                            textAlign = TextAlign.Center
                        )
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(2.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(6.dp)
                                    .clip(CircleShape)
                                    .background(MoodVisualPalette.orbColor(lvl).copy(alpha = if (hasValue) 1f else 0.35f))
                            )
                            Text(
                                text = MoodVisualPalette.shortLabel(lvl),
                                style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.sp),
                                color = if (hasValue) MoodVisualPalette.onPastelText(lvl).copy(alpha = 0.85f)
                                else MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.7f),
                                maxLines = 1
                            )
                        }
                    }
                }
            }
        }
    }
}
