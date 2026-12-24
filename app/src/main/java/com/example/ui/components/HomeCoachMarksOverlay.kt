package com.example.ui.components

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AccountBalanceWallet
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.ArrowDownward
import androidx.compose.material.icons.outlined.ArrowUpward
import androidx.compose.material.icons.outlined.Group
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp

private data class CoachStep(
    val title: String,
    val message: String,
    val icon: ImageVector,
    val placement: Alignment,
    val pointsUp: Boolean
)

/**
 * Lightweight 2–3 step onboarding tooltip overlay displayed once for clean/new accounts
 * entering Home. Step 3 (Sosial tab) is shown only when the Social module is enabled.
 */
@Composable
fun HomeCoachMarksOverlay(
    showSocialStep: Boolean,
    onFinish: () -> Unit,
    modifier: Modifier = Modifier
) {
    val steps = remember(showSocialStep) {
        buildList {
            add(
                CoachStep(
                    title = "Tombol Tambah (+)",
                    message = "Catat transaksi atau kebiasaan pertamamu di sini.",
                    icon = Icons.Outlined.Add,
                    placement = Alignment.BottomEnd,
                    pointsUp = false
                )
            )
            add(
                CoachStep(
                    title = "Kartu Saldo & Rekening",
                    message = "Tambahkan saldo awal rekening atau dompetmu.",
                    icon = Icons.Outlined.AccountBalanceWallet,
                    placement = Alignment.TopCenter,
                    pointsUp = true
                )
            )
            if (showSocialStep) {
                add(
                    CoachStep(
                        title = "Tab Sosial",
                        message = "Tambah teman, chat, dan bagikan momen harianmu.",
                        icon = Icons.Outlined.Group,
                        placement = Alignment.BottomEnd,
                        pointsUp = false
                    )
                )
            }
        }
    }

    var currentIndex by remember(steps.size) { mutableIntStateOf(0) }
    val safeIndex = currentIndex.coerceIn(0, steps.lastIndex)
    val step = steps[safeIndex]
    val isLast = safeIndex == steps.lastIndex

    val extraPaddingModifier = when {
        step.placement == Alignment.TopCenter -> Modifier.padding(top = 200.dp, start = 20.dp, end = 20.dp)
        safeIndex == 0 -> Modifier.padding(bottom = 160.dp, start = 20.dp, end = 20.dp)
        else -> Modifier.padding(bottom = 96.dp, start = 20.dp, end = 20.dp)
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(Color.Black.copy(alpha = 0.42f))
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = {}
            )
            .testTag("home_coach_marks_overlay")
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .then(extraPaddingModifier),
            contentAlignment = step.placement
        ) {
            AnimatedContent(
                targetState = safeIndex,
                transitionSpec = { fadeIn() togetherWith fadeOut() },
                label = "coach_mark_step"
            ) { _ ->
                Column(
                    horizontalAlignment = if (step.placement == Alignment.BottomEnd) Alignment.End else Alignment.CenterHorizontally
                ) {
                    if (step.pointsUp) {
                        Surface(
                            shape = CircleShape,
                            color = MaterialTheme.colorScheme.primaryContainer,
                            modifier = Modifier.size(34.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.ArrowUpward,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.padding(7.dp)
                            )
                        }
                        Spacer(Modifier.height(6.dp))
                    }

                    Surface(
                        shape = RoundedCornerShape(22.dp),
                        color = MaterialTheme.colorScheme.surfaceContainerLowest,
                        tonalElevation = 6.dp,
                        shadowElevation = 8.dp,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.35f)),
                        modifier = Modifier.widthIn(max = 330.dp)
                    ) {
                        Column(
                            modifier = Modifier.padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Surface(
                                    shape = RoundedCornerShape(12.dp),
                                    color = MaterialTheme.colorScheme.primaryContainer,
                                    modifier = Modifier.size(38.dp)
                                ) {
                                    Icon(
                                        imageVector = step.icon,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.primary,
                                        modifier = Modifier.padding(8.dp)
                                    )
                                }
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = step.title,
                                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                    Text(
                                        text = "Langkah ${safeIndex + 1} dari ${steps.size}",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.primary
                                    )
                                }
                            }

                            Text(
                                text = step.message,
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Row(horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                                    steps.indices.forEach { dotIdx ->
                                        Box(
                                            modifier = Modifier
                                                .size(width = if (dotIdx == safeIndex) 16.dp else 6.dp, height = 6.dp)
                                                .clip(CircleShape)
                                                .background(
                                                    if (dotIdx == safeIndex) MaterialTheme.colorScheme.primary
                                                    else MaterialTheme.colorScheme.outlineVariant
                                                )
                                        )
                                    }
                                }
                                Row(
                                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    TextButton(
                                        onClick = onFinish,
                                        modifier = Modifier.testTag("coach_mark_skip_btn")
                                    ) {
                                        Text("Lewati")
                                    }
                                    Button(
                                        onClick = {
                                            if (isLast) onFinish() else currentIndex = safeIndex + 1
                                        },
                                        modifier = Modifier.testTag("coach_mark_next_btn")
                                    ) {
                                        Text(if (isLast) "Mengerti" else "Lanjut")
                                    }
                                }
                            }
                        }
                    }

                    if (!step.pointsUp) {
                        Spacer(Modifier.height(6.dp))
                        Surface(
                            shape = CircleShape,
                            color = MaterialTheme.colorScheme.primaryContainer,
                            modifier = Modifier
                                .padding(end = if (safeIndex == 0) 8.dp else 20.dp)
                                .size(34.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.ArrowDownward,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.padding(7.dp)
                            )
                        }
                    }
                }
            }
        }
    }
}
