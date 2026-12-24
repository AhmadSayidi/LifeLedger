package com.example.ui.gamification

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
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
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.outlined.AcUnit
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.CardGiftcard
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.EmojiEvents
import androidx.compose.material.icons.outlined.Group
import androidx.compose.material.icons.outlined.LocalFireDepartment
import androidx.compose.material.icons.outlined.MonetizationOn
import androidx.compose.material.icons.outlined.Palette
import androidx.compose.material.icons.outlined.Star
import androidx.compose.material.icons.outlined.TrendingDown
import androidx.compose.material.icons.outlined.TrendingUp
import androidx.compose.material.icons.outlined.WorkspacePremium
import androidx.compose.material3.Button
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.ScrollableTabRow
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.export.MonthlyReportCalculator
import com.example.core.util.todayIsoDate
import com.example.domain.usecase.BadgeProgress
import com.example.domain.usecase.BadgeTier
import com.example.domain.usecase.GamificationEngine
import com.example.domain.usecase.MissionItem
import com.example.domain.usecase.RewardShopItem
import com.example.ui.components.LedgerCard
import com.example.ui.components.StatusPill
import com.example.ui.state.MainUiState

@Composable
fun GamificationScreen(
    state: MainUiState,
    snackbarHostState: SnackbarHostState,
    onOpenDailyChest: () -> Unit,
    onPurchaseOrEquip: (RewardShopItem) -> Unit,
    onDismissFreezeBanner: () -> Unit,
    onOpenSocial: () -> Unit = {},
    initialTab: Int = 0,
    onBack: () -> Unit
) {
    BackHandler { onBack() }
    var selectedTab by remember(initialTab) { mutableIntStateOf(initialTab) }
    val today = todayIsoDate()
    val profile = state.gamification.profile
    val events = state.gamification.events

    val levelInfo = remember(profile.totalXp) {
        GamificationEngine.computeLevelProgress(profile.totalXp)
    }
    val unlockedCosmetics = remember(profile.unlockedCosmeticsCsv) {
        GamificationEngine.parseUnlockedCosmetics(profile.unlockedCosmeticsCsv)
    }
    val dailyMissions = remember(
        today, state.finance.transactions, state.life.habits, state.life.habitLogs,
        state.life.journals, state.life.moods, state.finance.pulsaTransactions,
        state.prefs.modulePulsaEnabled, state.prefs.lockJournal
    ) {
        GamificationEngine.computeDailyMissions(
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
    }
    val weeklyMissions = remember(today, profile, events, state.finance.pulsaTransactions, state.prefs.modulePulsaEnabled) {
        GamificationEngine.computeWeeklyMissions(
            today = today,
            profile = profile,
            events = events,
            pulsaTransactions = state.finance.pulsaTransactions,
            modulePulsaEnabled = state.prefs.modulePulsaEnabled
        )
    }
    val badges = remember(profile, state.finance.transactions, state.life.habits, state.life.journals, state.finance.categoryBudgets, today) {
        GamificationEngine.computeBadges(
            profile = profile,
            transactions = state.finance.transactions,
            habits = state.life.habits,
            journals = state.life.journals,
            budgets = state.finance.categoryBudgets,
            today = today
        )
    }
    val personalBest = remember(profile, events, today) {
        GamificationEngine.computePersonalBest(profile, events, today)
    }
    val showFreezeBanner = profile.lastFreezeUsedDate == today && profile.lastFreezeBannerDismissedDate != today

    Scaffold(
        snackbarHost = { SnackbarHost(snackbarHostState) },
        containerColor = MaterialTheme.colorScheme.background
    ) { innerPadding ->
        Box(
            modifier = Modifier.fillMaxSize().padding(innerPadding),
            contentAlignment = Alignment.TopCenter
        ) {
            Column(modifier = Modifier.fillMaxSize().widthIn(max = 680.dp)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 6.dp)
                ) {
                    IconButton(onClick = onBack, modifier = Modifier.testTag("gamification_back_btn")) {
                        Icon(Icons.AutoMirrored.Outlined.ArrowBack, contentDescription = "Kembali")
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text("Gamifikasi & Misi", style = MaterialTheme.typography.headlineSmall)
                        Text("Offline • Sinkronisasi XP teman opsional", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    IconButton(
                        onClick = onOpenSocial,
                        modifier = Modifier.testTag("gamification_open_social_btn")
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.Group,
                            contentDescription = "Buka Teman & Leaderboard XP"
                        )
                    }
                }

                // Hero Profile Banner
                Surface(
                    shape = MaterialTheme.shapes.large,
                    border = androidx.compose.foundation.BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.18f)),
                    tonalElevation = 0.dp,
                    shadowElevation = 0.dp,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 6.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .background(
                                Brush.linearGradient(
                                    colors = listOf(
                                        MaterialTheme.colorScheme.primaryContainer,
                                        MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.7f)
                                    )
                                )
                            )
                            .padding(16.dp)
                    ) {
                        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                LevelFrameBadge(
                                    level = levelInfo.level,
                                    progressFraction = levelInfo.progressFraction,
                                    equippedFrame = profile.equippedFrame,
                                    size = 64.dp
                                )
                                Spacer(Modifier.width(14.dp))
                                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                                    Text(
                                        text = "Level ${levelInfo.level} • ${levelInfo.title}",
                                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                                        color = MaterialTheme.colorScheme.onPrimaryContainer
                                    )
                                    Text(
                                        text = "${levelInfo.xpInCurrentLevel} / ${levelInfo.xpRequiredForNextLevel} XP menuju Level ${levelInfo.level + 1}",
                                        style = MaterialTheme.typography.labelMedium,
                                        color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.8f)
                                    )
                                    LinearProgressIndicator(
                                        progress = { levelInfo.progressFraction },
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .height(7.dp)
                                            .clip(RoundedCornerShape(999.dp)),
                                        color = MaterialTheme.colorScheme.primary,
                                        trackColor = MaterialTheme.colorScheme.surface.copy(alpha = 0.55f)
                                    )
                                }
                            }
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                HeroStatPill(Icons.Outlined.Star, "${profile.totalXp} XP", "Total", Modifier.weight(1f), MaterialTheme.colorScheme.primary)
                                HeroStatPill(Icons.Outlined.MonetizationOn, "${profile.coins}", "Koin", Modifier.weight(1f), Color(0xFFB07D2B))
                                HeroStatPill(Icons.Outlined.LocalFireDepartment, "${profile.currentAppStreak}h", "Streak", Modifier.weight(1f), Color(0xFFD85A26))
                                HeroStatPill(Icons.Outlined.AcUnit, "${profile.streakFreezes}/3", "Freeze", Modifier.weight(1f), MaterialTheme.colorScheme.primary)
                            }
                        }
                    }
                }

                if (showFreezeBanner) {
                    StreakFreezeUsedBanner(
                        visible = true,
                        streakCount = profile.currentAppStreak,
                        onDismiss = onDismissFreezeBanner,
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp)
                    )
                }

                val tabs = listOf("Misi", "Toko", "Lencana", "Rekor")
                ScrollableTabRow(
                    selectedTabIndex = selectedTab,
                    edgePadding = 16.dp,
                    containerColor = MaterialTheme.colorScheme.background
                ) {
                    tabs.forEachIndexed { idx, label ->
                        Tab(
                            selected = selectedTab == idx,
                            onClick = { selectedTab = idx },
                            modifier = Modifier.testTag("gamification_tab_$idx"),
                            text = { Text(label, style = MaterialTheme.typography.labelLarge) }
                        )
                    }
                }

                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 36.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    when (selectedTab) {
                        0 -> {
                            val allDailyDone = dailyMissions.all { it.isCompleted }
                            val chestOpened = profile.lastChestOpenedDate == today
                            item {
                                DailyChestCard(
                                    allDailyDone = allDailyDone,
                                    chestOpenedToday = chestOpened,
                                    chestProgress = profile.freezeChestProgress,
                                    onOpenChest = onOpenDailyChest
                                )
                            }
                            item {
                                Text("Misi Harian (Reset tiap hari)", style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold))
                            }
                            items(dailyMissions, key = { it.id }) { mission ->
                                MissionCard(mission)
                            }
                            item {
                                Spacer(Modifier.height(4.dp))
                                Text("Misi Mingguan", style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold))
                            }
                            items(weeklyMissions, key = { it.id }) { mission ->
                                MissionCard(mission)
                            }
                            item {
                                LedgerCard(containerColor = MaterialTheme.colorScheme.surfaceContainerLow) {
                                    Text("Cara Dapat XP & Koin (Anti-Spam)", style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold))
                                    Spacer(Modifier.height(4.dp))
                                    Text(
                                        "• Catat transaksi baru: +10 XP, +5 Koin (maks. 5/hari)\n" +
                                            "• Selesaikan 1 kebiasaan harian: +15 XP, +5 Koin\n" +
                                            "• Tulis jurnal & mood hari ini: +20 XP, +10 Koin (1x/hari)\n" +
                                            "• Lunasi hutang/piutang atau penjualan pulsa sukses: +15 XP, +10 Koin",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                        }

                        1 -> {
                            item {
                                Text(
                                    "Tukar Koin yang kamu kumpulkan dari aktivitas nyata (100% gratis & offline).",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            items(GamificationEngine.shopItems, key = { it.id }) { item ->
                                RewardShopCard(
                                    item = item,
                                    coins = profile.coins,
                                    streakFreezes = profile.streakFreezes,
                                    unlockedCosmetics = unlockedCosmetics,
                                    equippedFrame = profile.equippedFrame,
                                    activePalette = state.prefs.accentPalette,
                                    onAction = { onPurchaseOrEquip(item) }
                                )
                            }
                        }

                        2 -> {
                            item {
                                Text(
                                    "Lencana terbuka otomatis dari statistik asli di perangkatmu: Perunggu → Perak → Emas → Berlian.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            items(badges, key = { it.id }) { badge ->
                                BadgeCard(badge)
                            }
                        }

                        3 -> {
                            item {
                                PersonalBestSection(
                                    xpThisWeek = personalBest.xpThisWeek,
                                    xpLastWeek = personalBest.xpLastWeek,
                                    xpThisMonth = personalBest.xpThisMonth,
                                    bestMonthlyXp = personalBest.bestMonthlyXp,
                                    bestMonthlyKey = personalBest.bestMonthlyKey,
                                    bestStreak = profile.bestAppStreak
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun HeroStatPill(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    value: String,
    label: String,
    modifier: Modifier = Modifier,
    tint: Color
) {
    Surface(
        shape = MaterialTheme.shapes.small,
        color = MaterialTheme.colorScheme.surface.copy(alpha = 0.78f),
        modifier = modifier
    ) {
        Column(
            modifier = Modifier.padding(vertical = 8.dp, horizontal = 6.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Icon(icon, contentDescription = null, tint = tint, modifier = Modifier.size(18.dp))
            Text(value, style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold), maxLines = 1)
            Text(label, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1)
        }
    }
}

@Composable
private fun DailyChestCard(
    allDailyDone: Boolean,
    chestOpenedToday: Boolean,
    chestProgress: Int,
    onOpenChest: () -> Unit
) {
    val bg = when {
        allDailyDone && !chestOpenedToday -> Color(0xFFFFF3CC)
        chestOpenedToday -> MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.6f)
        else -> MaterialTheme.colorScheme.surfaceContainerLow
    }
    Surface(
        shape = MaterialTheme.shapes.large,
        color = bg,
        border = if (allDailyDone && !chestOpenedToday) BorderStroke(1.5.dp, Color(0xFFD4A024)) else null,
        modifier = Modifier.fillMaxWidth().testTag("daily_chest_card")
    ) {
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Icon(
                    imageVector = Icons.Outlined.CardGiftcard,
                    contentDescription = null,
                    tint = if (allDailyDone && !chestOpenedToday) Color(0xFFB07D2B) else MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(28.dp)
                )
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = when {
                            chestOpenedToday -> "Peti Harian Terbuka"
                            allDailyDone -> "Peti Harian Siap Dibuka!"
                            else -> "Peti Harian (Daily Chest)"
                        },
                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                        color = if (allDailyDone && !chestOpenedToday) Color(0xFF4A3200) else MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = when {
                            chestOpenedToday -> "Bonus Combo +15% XP & Koin sudah diklaim hari ini."
                            allDailyDone -> "Selesaikan semua misi! Klaim Bonus Combo +15% XP & 15–50 Koin acak."
                            else -> "Selesaikan 3 misi harian untuk Bonus Combo +15% XP & hadiah 15–50 Koin."
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = if (allDailyDone && !chestOpenedToday) Color(0xFF6B4A00) else MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
            Text(
                text = "Progres bonus Peti Harian (XP, Koin & Freeze): $chestProgress / ${GamificationEngine.CHESTS_FOR_FREE_FREEZE} peti",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            LinearProgressIndicator(
                progress = { (chestProgress.toFloat() / GamificationEngine.CHESTS_FOR_FREE_FREEZE).coerceIn(0f, 1f) },
                modifier = Modifier.fillMaxWidth().height(6.dp).clip(RoundedCornerShape(999.dp))
            )
            if (allDailyDone && !chestOpenedToday) {
                Button(
                    onClick = onOpenChest,
                    modifier = Modifier.fillMaxWidth().testTag("open_daily_chest_btn")
                ) {
                    Icon(Icons.Outlined.AutoAwesome, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Buka Peti Harian")
                }
            }
        }
    }
}

@Composable
private fun MissionCard(mission: MissionItem) {
    LedgerCard(contentPadding = PaddingValues(14.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Icon(
                imageVector = Icons.Outlined.CheckCircle,
                contentDescription = null,
                tint = if (mission.isCompleted) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant,
                modifier = Modifier.size(22.dp)
            )
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                Text(mission.title, style = MaterialTheme.typography.titleSmall)
                Text(mission.subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                LinearProgressIndicator(
                    progress = { mission.progressFraction },
                    modifier = Modifier.fillMaxWidth().height(6.dp).clip(RoundedCornerShape(999.dp))
                )
            }
            Column(horizontalAlignment = Alignment.End) {
                Text(
                    "${mission.current}/${mission.target}",
                    style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                    color = if (mission.isCompleted) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface
                )
                Text(
                    "+${mission.xpReward} XP • +${mission.coinReward}",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

@Composable
private fun RewardShopCard(
    item: RewardShopItem,
    coins: Long,
    streakFreezes: Int,
    unlockedCosmetics: Set<String>,
    equippedFrame: String,
    activePalette: com.example.core.model.AccentPalette,
    onAction: () -> Unit
) {
    val isFreeze = item.category == "CONSUMABLE"
    val isUnlocked = !isFreeze && item.id in unlockedCosmetics
    val isEquipped = when (item.category) {
        "FRAME" -> equippedFrame == item.id
        "THEME" -> item.accentPalette != null && activePalette == item.accentPalette
        else -> false
    }
    val freezeFull = isFreeze && streakFreezes >= GamificationEngine.MAX_STREAK_FREEZES
    val canAfford = coins >= item.costCoins

    val icon = when (item.category) {
        "CONSUMABLE" -> Icons.Outlined.AcUnit
        "THEME" -> Icons.Outlined.Palette
        else -> Icons.Outlined.WorkspacePremium
    }
    val iconTint = when (item.id) {
        "streak_freeze" -> MaterialTheme.colorScheme.primary
        "theme_amethyst", "frame_amethyst" -> Color(0xFF8A3FA8)
        "theme_gold", "frame_gold" -> Color(0xFFB07D2B)
        else -> Color(0xFF7D66D4)
    }

    LedgerCard(contentPadding = PaddingValues(14.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Surface(
                shape = MaterialTheme.shapes.medium,
                color = iconTint.copy(alpha = 0.14f),
                modifier = Modifier.size(44.dp)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(icon, contentDescription = null, tint = iconTint, modifier = Modifier.size(22.dp))
                }
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(item.title, style = MaterialTheme.typography.titleSmall)
                Text(item.description, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                if (isFreeze) {
                    Text(
                        "Stok saat ini: $streakFreezes/${GamificationEngine.MAX_STREAK_FREEZES}",
                        style = MaterialTheme.typography.labelSmall,
                        color = iconTint
                    )
                }
            }
        }
        Spacer(Modifier.height(10.dp))
        when {
            isEquipped -> {
                OutlinedButton(
                    onClick = {},
                    enabled = false,
                    modifier = Modifier.fillMaxWidth()
                ) { Text("Sedang Dipakai") }
            }
            isUnlocked -> {
                FilledTonalButton(
                    onClick = onAction,
                    modifier = Modifier.fillMaxWidth().testTag("shop_equip_${item.id}")
                ) { Text("Pasang") }
            }
            freezeFull -> {
                OutlinedButton(
                    onClick = {},
                    enabled = false,
                    modifier = Modifier.fillMaxWidth()
                ) { Text("Stok Penuh (3/3)") }
            }
            else -> {
                Button(
                    onClick = onAction,
                    enabled = canAfford,
                    modifier = Modifier.fillMaxWidth().testTag("shop_buy_${item.id}")
                ) {
                    Icon(Icons.Outlined.MonetizationOn, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Tukar ${item.costCoins} Koin")
                }
            }
        }
    }
}

@Composable
private fun BadgeCard(badge: BadgeProgress) {
    val tierColor = Color(badge.tier.colorHex)
    LedgerCard(contentPadding = PaddingValues(14.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.weight(1f)) {
                Surface(
                    shape = MaterialTheme.shapes.medium,
                    color = tierColor.copy(alpha = 0.16f),
                    modifier = Modifier.size(44.dp)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(Icons.Outlined.EmojiEvents, contentDescription = null, tint = tierColor, modifier = Modifier.size(22.dp))
                    }
                }
                Column {
                    Text(badge.title, style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold))
                    Text(badge.description, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
            StatusPill(
                text = badge.tier.label,
                textColor = Color.White,
                containerColor = tierColor
            )
        }
        Spacer(Modifier.height(10.dp))
        LinearProgressIndicator(
            progress = { badge.progressFraction },
            modifier = Modifier.fillMaxWidth().height(7.dp).clip(RoundedCornerShape(999.dp)),
            color = tierColor,
            trackColor = MaterialTheme.colorScheme.surfaceContainerHigh
        )
        Spacer(Modifier.height(4.dp))
        val targetText = badge.nextTarget?.let { "Menuju ${nextTierLabel(badge.tier)}: ${badge.currentValue}/$it ${badge.unitLabel}" }
            ?: "Tier Berlian Tercapai! (${badge.currentValue} ${badge.unitLabel})"
        Text(targetText, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

private fun nextTierLabel(current: BadgeTier): String = when (current) {
    BadgeTier.LOCKED -> "Perunggu"
    BadgeTier.BRONZE -> "Perak"
    BadgeTier.SILVER -> "Emas"
    BadgeTier.GOLD -> "Berlian"
    BadgeTier.DIAMOND -> "Maks"
}

@Composable
private fun PersonalBestSection(
    xpThisWeek: Long,
    xpLastWeek: Long,
    xpThisMonth: Long,
    bestMonthlyXp: Long,
    bestMonthlyKey: String,
    bestStreak: Int
) {
    val maxWeek = maxOf(xpThisWeek, xpLastWeek, 100L).toFloat()
    val delta = xpThisWeek - xpLastWeek
    val isUp = delta >= 0L

    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        LedgerCard {
            Text("XP Minggu Ini vs Minggu Lalu", style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold))
            Spacer(Modifier.height(4.dp))
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                Icon(
                    imageVector = if (isUp) Icons.Outlined.TrendingUp else Icons.Outlined.TrendingDown,
                    contentDescription = null,
                    tint = if (isUp) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.error,
                    modifier = Modifier.size(18.dp)
                )
                Text(
                    text = if (isUp) "+$delta XP lebih tinggi dari minggu lalu" else "$delta XP dari minggu lalu",
                    style = MaterialTheme.typography.bodySmall,
                    color = if (isUp) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.error
                )
            }
            Spacer(Modifier.height(12.dp))
            ComparisonBarRow("Minggu Ini", xpThisWeek, (xpThisWeek / maxWeek).coerceIn(0f, 1f), MaterialTheme.colorScheme.primary)
            Spacer(Modifier.height(8.dp))
            ComparisonBarRow("Minggu Lalu", xpLastWeek, (xpLastWeek / maxWeek).coerceIn(0f, 1f), MaterialTheme.colorScheme.secondary)
        }

        LedgerCard(containerColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Icon(Icons.Outlined.Star, contentDescription = null, tint = Color(0xFFB07D2B), modifier = Modifier.size(28.dp))
                Column {
                    Text("Rekor XP Tertinggi dalam Sebulan", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onPrimaryContainer)
                    Text(
                        text = "$bestMonthlyXp XP",
                        style = MaterialTheme.typography.headlineMedium.copy(fontWeight = FontWeight.ExtraBold),
                        color = MaterialTheme.colorScheme.onPrimaryContainer
                    )
                    Text(
                        text = "Dicapai pada ${MonthlyReportCalculator.monthLabel(bestMonthlyKey)} • Bulan ini: $xpThisMonth XP",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.8f)
                    )
                }
            }
        }

        LedgerCard(containerColor = MaterialTheme.colorScheme.surfaceContainerLow) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Icon(Icons.Outlined.LocalFireDepartment, contentDescription = null, tint = Color(0xFFD85A26), modifier = Modifier.size(24.dp))
                Column {
                    Text("Rekor Streak Terbaik", style = MaterialTheme.typography.labelMedium)
                    Text("$bestStreak hari berturut-turut", style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold))
                }
            }
        }
    }
}

@Composable
private fun ComparisonBarRow(label: String, xp: Long, fraction: Float, color: Color) {
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text(label, style = MaterialTheme.typography.labelMedium)
            Text("$xp XP", style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold))
        }
        LinearProgressIndicator(
            progress = { fraction },
            modifier = Modifier.fillMaxWidth().height(10.dp).clip(RoundedCornerShape(999.dp)),
            color = color,
            trackColor = MaterialTheme.colorScheme.surfaceContainerHigh
        )
    }
}
