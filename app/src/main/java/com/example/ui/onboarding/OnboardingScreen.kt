package com.example.ui.onboarding

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AccountBalanceWallet
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.AutoGraph
import androidx.compose.material.icons.outlined.Book
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.Storefront
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.Icon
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.ui.components.IconCircleBadge

@Composable
fun OnboardingScreen(
    onComplete: (pulsaEnabled: Boolean, investmentsEnabled: Boolean, loadTemplates: Boolean) -> Unit,
    modifier: Modifier = Modifier
) {
    var usePulsa by remember { mutableStateOf(true) }
    var useInvestments by remember { mutableStateOf(true) }
    var useHabitJournal by remember { mutableStateOf(true) }
    var loadStarterTemplates by remember { mutableStateOf(true) }

    val primary = MaterialTheme.colorScheme.primary
    val bgTop = primary.copy(alpha = 0.12f)
    val bgBottom = MaterialTheme.colorScheme.background

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(Brush.verticalGradient(listOf(bgTop, bgBottom))),
        contentAlignment = Alignment.Center
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 560.dp)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 28.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Spacer(Modifier.height(8.dp))
            Box(
                modifier = Modifier
                    .size(56.dp)
                    .clip(CircleShape)
                    .background(MaterialTheme.colorScheme.primaryContainer),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Outlined.AccountBalanceWallet,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(30.dp)
                )
            }
            Text(
                text = "Mau pakai LifeLedger untuk apa?",
                style = MaterialTheme.typography.headlineMedium.copy(fontWeight = FontWeight.Bold),
                color = MaterialTheme.colorScheme.onBackground
            )
            Text(
                text = "Pilih modul yang kamu butuhkan agar tampilan tetap rapi. Tenang, semuanya bisa diubah kapan saja di Pengaturan.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            Spacer(Modifier.height(4.dp))

            OnboardingOptionCard(
                icon = Icons.Outlined.AccountBalanceWallet,
                title = "Keuangan Pribadi",
                subtitle = "Catat pemasukan, pengeluaran, rekening, hutang/piutang & laporan",
                badge = "Wajib",
                checked = true,
                enabled = false,
                onToggle = {},
                modifier = Modifier.testTag("onboarding_opt_personal")
            )

            OnboardingOptionCard(
                icon = Icons.Outlined.Storefront,
                title = "Bisnis Pulsa",
                subtitle = "Pembukuan konter, import Excel, harga modal, bagi untung & bon",
                checked = usePulsa,
                enabled = true,
                onToggle = { usePulsa = !usePulsa },
                modifier = Modifier.testTag("onboarding_opt_pulsa")
            )

            OnboardingOptionCard(
                icon = Icons.Outlined.AutoGraph,
                title = "Investasi",
                subtitle = "Portofolio reksadana, emas, saham & simulasi Avg / BEP",
                checked = useInvestments,
                enabled = true,
                onToggle = { useInvestments = !useInvestments },
                modifier = Modifier.testTag("onboarding_opt_investments")
            )

            OnboardingOptionCard(
                icon = Icons.Outlined.Book,
                title = "Kebiasaan & Jurnal",
                subtitle = "Habit tracker, alarm harian, mood tracker & refleksi pribadi",
                checked = useHabitJournal,
                enabled = true,
                onToggle = { useHabitJournal = !useHabitJournal },
                modifier = Modifier.testTag("onboarding_opt_habits")
            )

            Surface(
                onClick = { loadStarterTemplates = !loadStarterTemplates },
                shape = MaterialTheme.shapes.large,
                color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.65f),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("onboarding_opt_templates")
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = Icons.Outlined.AutoAwesome,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(20.dp)
                    )
                    Spacer(Modifier.width(10.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Muat Template Awal",
                            style = MaterialTheme.typography.titleSmall,
                            color = MaterialTheme.colorScheme.onSecondaryContainer
                        )
                        Text(
                            text = "Tambahkan kategori (Makan, Transport, Tagihan, Hiburan, Gaji) & kebiasaan populer",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSecondaryContainer.copy(alpha = 0.8f)
                        )
                    }
                    Checkbox(
                        checked = loadStarterTemplates,
                        onCheckedChange = { loadStarterTemplates = it }
                    )
                }
            }

            Spacer(Modifier.height(8.dp))

            Button(
                onClick = { onComplete(usePulsa, useInvestments, loadStarterTemplates) },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(52.dp)
                    .testTag("onboarding_start_button")
            ) {
                Icon(Icons.Outlined.CheckCircle, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(8.dp))
                Text(
                    text = "Mulai Gunakan LifeLedger",
                    style = MaterialTheme.typography.labelLarge
                )
            }
            Spacer(Modifier.height(12.dp))
        }
    }
}

@Composable
private fun OnboardingOptionCard(
    icon: ImageVector,
    title: String,
    subtitle: String,
    checked: Boolean,
    enabled: Boolean,
    onToggle: () -> Unit,
    badge: String? = null,
    modifier: Modifier = Modifier
) {
    val containerColor = if (checked) {
        MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f)
    } else {
        MaterialTheme.colorScheme.surfaceContainerLow
    }
    val border = if (checked) {
        BorderStroke(1.5.dp, MaterialTheme.colorScheme.primary)
    } else {
        BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
    }

    Surface(
        onClick = { if (enabled) onToggle() },
        enabled = enabled,
        shape = MaterialTheme.shapes.large,
        color = containerColor,
        border = border,
        modifier = modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconCircleBadge(
                icon = icon,
                tint = if (checked) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                containerColor = if (checked) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceContainerHigh
            )
            Spacer(Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text(
                        text = title,
                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    if (badge != null) {
                        Surface(
                            shape = CircleShape,
                            color = MaterialTheme.colorScheme.primary.copy(alpha = 0.14f)
                        ) {
                            Text(
                                text = badge,
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                            )
                        }
                    }
                }
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Checkbox(
                checked = checked,
                onCheckedChange = if (enabled) { _ -> onToggle() } else null,
                enabled = enabled
            )
        }
    }
}
