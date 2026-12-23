package com.example.ui.gamification

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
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
import androidx.compose.material.icons.automirrored.outlined.KeyboardArrowRight
import androidx.compose.material.icons.outlined.AcUnit
import androidx.compose.material.icons.outlined.CardGiftcard
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.EmojiEvents
import androidx.compose.material.icons.outlined.LocalFireDepartment
import androidx.compose.material.icons.outlined.MonetizationOn
import androidx.compose.material.icons.outlined.Star
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.core.util.todayIsoDate
import com.example.domain.usecase.GamificationEngine
import com.example.domain.usecase.MissionItem
import com.example.ui.state.MainUiState

@Composable
fun LevelFrameBadge(
    level: Int,
    progressFraction: Float,
    equippedFrame: String,
    size: Dp = 54.dp,
    trackColor: Color = MaterialTheme.colorScheme.surfaceContainerHigh
) {
    val frameColor = when (equippedFrame) {
        "frame_emerald" -> Color(0xFF2D8A68)
        "frame_amethyst" -> Color(0xFF8A3FA8)
        "frame_gold" -> Color(0xFFD4A024)
        else -> MaterialTheme.colorScheme.primary
    }
    val innerBg = when (equippedFrame) {
        "frame_gold" -> Color(0xFFFFF3CC)
        "frame_amethyst" -> Color(0xFFF3E2FA)
        "frame_emerald" -> Color(0xFFDDF5EB)
        else -> MaterialTheme.colorScheme.primaryContainer
    }
    val textColor = when (equippedFrame) {
        "frame_gold" -> Color(0xFF5A3D00)
        "frame_amethyst" -> Color(0xFF3E1054)
        "frame_emerald" -> Color(0xFF103F2E)
        else -> MaterialTheme.colorScheme.onPrimaryContainer
    }

    Box(modifier = Modifier.size(size), contentAlignment = Alignment.Center) {
        Canvas(modifier = Modifier.matchParentSize()) {
            val strokeWidth = 4.dp.toPx()
            drawArc(
                color = trackColor,
                startAngle = 0f,
                sweepAngle = 360f,
                useCenter = false,
                style = Stroke(width = strokeWidth, cap = StrokeCap.Round)
            )
            drawArc(
                color = frameColor,
                startAngle = -90f,
                sweepAngle = (progressFraction.coerceIn(0f, 1f) * 360f),
                useCenter = false,
                style = Stroke(width = strokeWidth, cap = StrokeCap.Round)
            )
        }
        Box(
            modifier = Modifier
                .size(size - 11.dp)
                .clip(CircleShape)
                .background(innerBg),
            contentAlignment = Alignment.Center
        ) {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text(
                    text = "LV",
                    style = MaterialTheme.typography.labelSmall.copy(
                        fontWeight = FontWeight.Bold
                    ),
                    color = textColor.copy(alpha = 0.72f)
                )
                Text(
                    text = "$level",
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.ExtraBold),
                    color = textColor
                )
            }
        }
    }
}

@Composable
fun StreakFreezeUsedBanner(
    visible: Boolean,
    streakCount: Int,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier
) {
    if (!visible) return
    Surface(
        shape = MaterialTheme.shapes.medium,
        color = Color(0xFFE3F2FD),
        border = BorderStroke(1.dp, Color(0xFF64B5F6)),
        modifier = modifier
            .fillMaxWidth()
            .testTag("streak_freeze_used_banner")
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                imageVector = Icons.Outlined.AcUnit,
                contentDescription = null,
                tint = Color(0xFF1565C0),
                modifier = Modifier.size(22.dp)
            )
            Spacer(Modifier.width(10.dp))
            Text(
                text = "Streak Freeze otomatis menyelamatkan streak $streakCount harimu kemarin!",
                style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.Medium),
                color = Color(0xFF0D47A1),
                modifier = Modifier.weight(1f)
            )
            IconButton(onClick = onDismiss) {
                Icon(
                    imageVector = Icons.Outlined.Close,
                    contentDescription = "Tutup pemberitahuan",
                    tint = Color(0xFF1565C0),
                    modifier = Modifier.size(18.dp)
                )
            }
        }
    }
}

@Composable
fun GamificationMiniBanner(
    state: MainUiState,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val profile = state.gamification.profile
    val levelInfo = GamificationEngine.computeLevelProgress(profile.totalXp)
    val today = todayIsoDate()
    val dailyMissions = GamificationEngine.computeDailyMissions(
        today = today,
        transactions = state.finance.transactions,
        habits = state.life.habits,
        habitLogs = state.life.habitLogs,
        journals = state.life.journals,
        moods = state.life.moods,
        pulsaTransactions = state.finance.pulsaTransactions,
        modulePulsaEnabled = state.prefs.modulePulsaEnabled,
        journalLocked = state.prefs.lockJournal
    )
    val doneCount = dailyMissions.count { it.isCompleted }
    val chestReady = doneCount == dailyMissions.size && profile.lastChestOpenedDate != today

    val primary = MaterialTheme.colorScheme.primary
    val container = MaterialTheme.colorScheme.primaryContainer

    Surface(
        onClick = onClick,
        shape = MaterialTheme.shapes.large,
        tonalElevation = 1.dp,
        modifier = modifier
            .fillMaxWidth()
            .testTag("gamification_mini_banner")
    ) {
        Box(
            modifier = Modifier
                .background(
                    Brush.horizontalGradient(
                        colors = listOf(container, MaterialTheme.colorScheme.surfaceContainerLow)
                    )
                )
                .padding(horizontal = 14.dp, vertical = 12.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                LevelFrameBadge(
                    level = levelInfo.level,
                    progressFraction = levelInfo.progressFraction,
                    equippedFrame = profile.equippedFrame,
                    size = 48.dp
                )
                Spacer(Modifier.width(12.dp))
                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Text(
                            text = levelInfo.title,
                            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        if (chestReady) {
                            Surface(
                                shape = RoundedCornerShape(999.dp),
                                color = Color(0xFFFFD54F)
                            ) {
                                Text(
                                    text = "Peti Siap!",
                                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                    color = Color(0xFF4E3400),
                                    modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp)
                                )
                            }
                        }
                    }
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        MiniStatChip(Icons.Outlined.LocalFireDepartment, "${profile.currentAppStreak}h", Color(0xFFD85A26))
                        MiniStatChip(Icons.Outlined.MonetizationOn, "${profile.coins}", Color(0xFFB07D2B))
                        MiniStatChip(Icons.Outlined.Star, "${profile.totalXp} XP", primary)
                    }
                    LinearProgressIndicator(
                        progress = { levelInfo.progressFraction },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(5.dp)
                            .clip(RoundedCornerShape(999.dp)),
                        color = primary,
                        trackColor = MaterialTheme.colorScheme.surfaceContainerHighest
                    )
                    Text(
                        text = "Misi hari ini: $doneCount/${dailyMissions.size} selesai • Freeze: ${profile.streakFreezes}/3",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Icon(
                    imageVector = Icons.AutoMirrored.Outlined.KeyboardArrowRight,
                    contentDescription = "Buka halaman Gamifikasi",
                    tint = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

@Composable
private fun MiniStatChip(icon: androidx.compose.ui.graphics.vector.ImageVector, value: String, tint: Color) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(2.dp)) {
        Icon(icon, contentDescription = null, tint = tint, modifier = Modifier.size(14.dp))
        Text(value, style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold), color = MaterialTheme.colorScheme.onSurface)
    }
}

@Composable
fun DailyMissionsPreviewCard(
    missions: List<MissionItem>,
    chestOpenedToday: Boolean,
    onOpenChest: () -> Unit,
    onOpenGamification: () -> Unit,
    modifier: Modifier = Modifier
) {
    val allDone = missions.isNotEmpty() && missions.all { it.isCompleted }
    Surface(
        shape = MaterialTheme.shapes.large,
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        tonalElevation = 1.dp,
        modifier = modifier
            .fillMaxWidth()
            .testTag("activity_daily_missions_card")
    ) {
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    Icon(Icons.Outlined.EmojiEvents, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(20.dp))
                    Text("Misi Hari Ini", style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold))
                }
                Surface(
                    onClick = onOpenGamification,
                    shape = RoundedCornerShape(999.dp),
                    color = MaterialTheme.colorScheme.primaryContainer
                ) {
                    Text(
                        text = "Toko & Lencana",
                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                        color = MaterialTheme.colorScheme.onPrimaryContainer,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                    )
                }
            }

            missions.forEach { mission ->
                Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.weight(1f)) {
                            Icon(
                                imageVector = Icons.Outlined.CheckCircle,
                                contentDescription = null,
                                tint = if (mission.isCompleted) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant,
                                modifier = Modifier.size(16.dp)
                            )
                            Text(
                                text = mission.title,
                                style = MaterialTheme.typography.bodySmall.copy(
                                    fontWeight = if (mission.isCompleted) FontWeight.SemiBold else FontWeight.Normal
                                ),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        Text(
                            text = "${mission.current}/${mission.target}",
                            style = MaterialTheme.typography.labelSmall,
                            color = if (mission.isCompleted) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    LinearProgressIndicator(
                        progress = { mission.progressFraction },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(5.dp)
                            .clip(RoundedCornerShape(999.dp))
                    )
                }
            }

            if (allDone && !chestOpenedToday) {
                Button(
                    onClick = onOpenChest,
                    modifier = Modifier.fillMaxWidth().testTag("activity_open_daily_chest_btn")
                ) {
                    Icon(Icons.Outlined.CardGiftcard, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Buka Peti Harian (Bonus Combo +15% XP)")
                }
            } else if (chestOpenedToday) {
                Text(
                    text = "Peti Harian hari ini sudah dibuka! Sampai jumpa besok.",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.primary
                )
            }
        }
    }
}
