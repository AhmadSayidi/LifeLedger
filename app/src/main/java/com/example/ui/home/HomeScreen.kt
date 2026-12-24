package com.example.ui.home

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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AccountBalanceWallet
import androidx.compose.material.icons.outlined.AutoGraph
import androidx.compose.material.icons.outlined.CalendarToday
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.DarkMode
import androidx.compose.material.icons.outlined.LightMode
import androidx.compose.material.icons.outlined.LocalFireDepartment
import androidx.compose.material.icons.outlined.NorthEast
import androidx.compose.material.icons.outlined.NotificationsActive
import androidx.compose.material.icons.outlined.PieChart
import androidx.compose.material.icons.outlined.RadioButtonUnchecked
import androidx.compose.material.icons.outlined.ReceiptLong
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.outlined.SouthWest
import androidx.compose.material.icons.outlined.Storefront
import androidx.compose.material.icons.outlined.Summarize
import androidx.compose.material.icons.outlined.SwapHoriz
import androidx.compose.material.icons.outlined.Visibility
import androidx.compose.material.icons.outlined.VisibilityOff
import androidx.compose.foundation.BorderStroke
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material3.Button
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.TextButton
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
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.core.model.ThemeMode
import com.example.core.model.TransactionType
import com.example.core.util.formatDateTime
import com.example.core.util.formatRupiah
import com.example.core.util.greetingByHour
import com.example.core.util.isoDateToDisplay
import com.example.core.util.moodEmojiAndLabel
import com.example.core.util.todayIsoDate
import com.example.data.local.entity.AccountEntity
import com.example.data.local.entity.NotificationTxDraftEntity
import com.example.data.local.entity.TransactionEntity
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.IconCircleBadge
import com.example.ui.components.LedgerCard
import com.example.ui.components.PrivacyAmountText
import com.example.ui.components.SectionHeader
import com.example.ui.components.StatusPill
import com.example.ui.components.TransferBadge
import com.example.ui.state.MainUiState
import com.example.ui.theme.LocalSemanticColors
import com.example.ui.theme.MoneyHeroStyle
import com.example.ui.theme.MoneyMediumStyle
import com.example.ui.theme.MoneySmallStyle

import com.example.ui.gamification.GamificationMiniBanner
import com.example.ui.gamification.StreakFreezeUsedBanner
import com.example.ui.finance.computeBillDaysRemaining

@Composable
fun HomeScreen(
    state: MainUiState,
    isDarkActive: Boolean,
    onTogglePrivacy: () -> Unit,
    onToggleTheme: () -> Unit,
    onOpenSettings: () -> Unit,
    onOpenGlobalSearch: () -> Unit,
    onOpenDailySummary: () -> Unit,
    onOpenMonthlyReport: () -> Unit,
    onOpenRecurringBills: () -> Unit,
    onMarkBillPaid: (Long, String) -> Unit,
    onNavigateFinance: (Int) -> Unit,
    onNavigateActivity: (Int) -> Unit,
    onToggleSchedule: (Long, Boolean) -> Unit,
    onQuickMoodLog: () -> Unit,
    onEditTransaction: (TransactionEntity) -> Unit,
    onReviewDraft: (NotificationTxDraftEntity) -> Unit,
    onDismissDraft: (NotificationTxDraftEntity) -> Unit,
    onOpenGamification: () -> Unit = {},
    onOpenDailyChest: () -> Unit = {},
    onDismissFreezeBanner: () -> Unit = {},
    onExitDemoMode: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    val privacy = state.prefs.isPrivacyEnabled
    val semantic = LocalSemanticColors.current
    val today = todayIsoDate()
    val completedTodayHabitIds = state.life.habitLogs
        .filter { it.logDate == today && it.completed }
        .map { it.habitId }
        .toSet()
    val habitTotal = state.life.habits.size
    val habitDone = state.life.habits.count { it.id in completedTodayHabitIds }
    val accountMap = state.finance.accounts.associateBy { it.id }

    Box(
        modifier = modifier.fillMaxSize(),
        contentAlignment = Alignment.TopCenter
    ) {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 680.dp),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 140.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            // Top Header
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = greetingByHour(),
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.primary
                        )
                        Text(
                            text = "LifeLedger",
                            style = MaterialTheme.typography.headlineSmall,
                            color = MaterialTheme.colorScheme.onBackground
                        )
                        Text(
                            text = isoDateToDisplay(today),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    IconButton(
                        onClick = onOpenGlobalSearch,
                        modifier = Modifier.testTag("home_global_search_button")
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.Search,
                            contentDescription = "Pencarian global",
                            tint = MaterialTheme.colorScheme.onBackground
                        )
                    }
                    IconButton(
                        onClick = onTogglePrivacy,
                        modifier = Modifier.testTag("home_privacy_toggle")
                    ) {
                        Icon(
                            imageVector = if (privacy) Icons.Outlined.VisibilityOff else Icons.Outlined.Visibility,
                            contentDescription = if (privacy) "Tampilkan saldo" else "Sembunyikan saldo",
                            tint = MaterialTheme.colorScheme.onBackground
                        )
                    }
                    IconButton(
                        onClick = onToggleTheme,
                        modifier = Modifier.testTag("home_theme_toggle")
                    ) {
                        Icon(
                            imageVector = if (isDarkActive) Icons.Outlined.LightMode else Icons.Outlined.DarkMode,
                            contentDescription = "Ganti tema terang/gelap",
                            tint = MaterialTheme.colorScheme.onBackground
                        )
                    }
                    IconButton(
                        onClick = onOpenSettings,
                        modifier = Modifier.testTag("home_settings_button")
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.Settings,
                            contentDescription = "Buka pengaturan",
                            tint = MaterialTheme.colorScheme.onBackground
                        )
                    }
                }
            }

            // Mode Demo banner (when exploring sample data without account)
            if (state.prefs.isDemoMode) {
                item {
                    Surface(
                        shape = MaterialTheme.shapes.large,
                        color = MaterialTheme.colorScheme.tertiaryContainer,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.tertiary.copy(alpha = 0.45f)),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("home_demo_mode_banner")
                    ) {
                        Column(
                            modifier = Modifier.padding(14.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.Info,
                                    contentDescription = "Mode Demo aktif",
                                    tint = MaterialTheme.colorScheme.onTertiaryContainer,
                                    modifier = Modifier.size(20.dp)
                                )
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = "Mode Demo Aktif",
                                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                                        color = MaterialTheme.colorScheme.onTertiaryContainer
                                    )
                                    Text(
                                        text = "Kamu sedang mencoba data contoh. Data ini tidak terhubung ke akun asli.",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onTertiaryContainer.copy(alpha = 0.85f)
                                    )
                                }
                            }
                            Button(
                                onClick = onExitDemoMode,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("home_exit_demo_button")
                            ) {
                                Text("Mulai dengan Akun Asli")
                            }
                        }
                    }
                }
            }

            // Gamification Mini Banner & Auto-Freeze Notice
            item {
                val gProfile = state.gamification.profile
                val showFreezeBanner = gProfile.lastFreezeUsedDate == today &&
                    gProfile.lastFreezeBannerDismissedDate != today
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    StreakFreezeUsedBanner(
                        visible = showFreezeBanner,
                        streakCount = gProfile.currentAppStreak,
                        onDismiss = onDismissFreezeBanner
                    )
                    GamificationMiniBanner(
                        state = state,
                        onClick = onOpenGamification,
                        onOpenChestClick = onOpenDailyChest
                    )
                }
            }

            // Notification Auto-Detect Draft Banner (when pending drafts exist)
            if (state.finance.notificationDrafts.isNotEmpty()) {
                item {
                    NotificationDraftBannerCard(
                        drafts = state.finance.notificationDrafts,
                        onReviewDraft = onReviewDraft,
                        onDismissDraft = onDismissDraft
                    )
                }
            }

            // Net Worth Dashboard Card
            item {
                NetWorthDashboardCard(
                    state = state,
                    privacy = privacy
                )
            }

            // Hero Balance Card with subtle radial sage atmosphere
            item {
                val primary = MaterialTheme.colorScheme.primary
                val primaryContainer = MaterialTheme.colorScheme.primaryContainer
                Surface(
                    shape = MaterialTheme.shapes.extraLarge,
                    color = primaryContainer,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(
                                Brush.linearGradient(
                                    colors = listOf(
                                        primary.copy(alpha = if (isDarkActive) 0.34f else 0.14f),
                                        primaryContainer
                                    )
                                )
                            )
                            .padding(20.dp)
                    ) {
                        Column(modifier = Modifier.fillMaxWidth()) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(
                                    text = "Total Saldo Gabungan",
                                    style = MaterialTheme.typography.labelLarge,
                                    color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.8f)
                                )
                                StatusPill(
                                    text = if (privacy) "Privasi Aktif" else "${state.finance.accounts.size} Rekening",
                                    textColor = MaterialTheme.colorScheme.onPrimaryContainer,
                                    containerColor = MaterialTheme.colorScheme.surface.copy(alpha = 0.55f)
                                )
                            }
                            Spacer(Modifier.height(8.dp))
                            PrivacyAmountText(
                                amount = state.finance.balances.totalBalance,
                                isPrivacyEnabled = privacy,
                                style = MoneyHeroStyle,
                                color = MaterialTheme.colorScheme.onPrimaryContainer
                            )
                            Spacer(Modifier.height(18.dp))
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                BalanceMiniTile(
                                    label = "Pribadi",
                                    amount = state.finance.balances.personalBalance,
                                    icon = Icons.Outlined.AccountBalanceWallet,
                                    isPrivacyEnabled = privacy,
                                    onClick = { onNavigateFinance(0) },
                                    modifier = Modifier.weight(1f)
                                )
                                if (state.prefs.modulePulsaEnabled) {
                                    BalanceMiniTile(
                                        label = "Bisnis",
                                        amount = state.finance.balances.businessBalance,
                                        icon = Icons.Outlined.Storefront,
                                        isPrivacyEnabled = privacy,
                                        onClick = { onNavigateFinance(1) },
                                        modifier = Modifier.weight(1f)
                                    )
                                }
                                if (state.prefs.moduleInvestmentsEnabled) {
                                    BalanceMiniTile(
                                        label = "Investasi",
                                        amount = state.finance.balances.investmentBalance,
                                        icon = Icons.Outlined.AutoGraph,
                                        isPrivacyEnabled = privacy,
                                        onClick = { onNavigateFinance(2) },
                                        modifier = Modifier.weight(1f)
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // Cashflow Allocation Map Card
            item {
                CashflowMapCard(
                    state = state,
                    privacy = privacy
                )
            }

            // Today's Mood & Habit Progress side-by-side
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    // Mood card
                    LedgerCard(
                        onClick = onQuickMoodLog,
                        modifier = Modifier.weight(1f)
                    ) {
                        val todayMood = state.life.latestMoodToday
                        Text(
                            text = "Mood Hari Ini",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Spacer(Modifier.height(8.dp))
                        if (todayMood != null) {
                            val (emoji, label) = moodEmojiAndLabel(todayMood.moodLevel)
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Text(text = emoji, style = MaterialTheme.typography.headlineSmall)
                                Spacer(Modifier.width(8.dp))
                                Column {
                                    Text(
                                        text = label,
                                        style = MaterialTheme.typography.titleSmall,
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                    Text(
                                        text = todayMood.tags.ifBlank { "Ketuk untuk ubah" },
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                        } else {
                            Text(
                                text = "Belum dicatat",
                                style = MaterialTheme.typography.titleSmall,
                                color = MaterialTheme.colorScheme.primary
                            )
                            Text(
                                text = "Ketuk untuk log mood",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }

                    // Habit progress card
                    LedgerCard(
                        onClick = { onNavigateActivity(3) },
                        modifier = Modifier.weight(1f)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                text = "Kebiasaan",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Icon(
                                imageVector = Icons.Outlined.LocalFireDepartment,
                                contentDescription = null,
                                tint = semantic.business,
                                modifier = Modifier.size(16.dp)
                            )
                        }
                        Spacer(Modifier.height(8.dp))
                        Text(
                            text = if (habitTotal == 0) "0 / 0" else "$habitDone / $habitTotal selesai",
                            style = MaterialTheme.typography.titleSmall,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Spacer(Modifier.height(8.dp))
                        LinearProgressIndicator(
                            progress = { if (habitTotal == 0) 0f else habitDone.toFloat() / habitTotal.toFloat() },
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(6.dp)
                                .clip(CircleShape),
                            color = MaterialTheme.colorScheme.primary,
                            trackColor = MaterialTheme.colorScheme.surfaceContainerHigh
                        )
                    }
                }
            }

            // Daily Recap & Monthly Report quick cards
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    LedgerCard(
                        onClick = onOpenDailySummary,
                        containerColor = MaterialTheme.colorScheme.secondaryContainer,
                        contentPadding = PaddingValues(12.dp),
                        modifier = Modifier.weight(1f).testTag("home_daily_summary_btn")
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            IconCircleBadge(
                                icon = Icons.Outlined.Summarize,
                                tint = MaterialTheme.colorScheme.onSecondaryContainer,
                                containerColor = MaterialTheme.colorScheme.surface.copy(alpha = 0.6f),
                                size = 34.dp,
                                iconSize = 18.dp
                            )
                            Spacer(Modifier.width(8.dp))
                            Column {
                                Text("Rekap Hari Ini", style = MaterialTheme.typography.titleSmall)
                                Text(
                                    "Tutup buku harian",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }
                    LedgerCard(
                        onClick = onOpenMonthlyReport,
                        containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
                        contentPadding = PaddingValues(12.dp),
                        modifier = Modifier.weight(1f).testTag("home_monthly_report_card")
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            IconCircleBadge(
                                icon = Icons.Outlined.PieChart,
                                tint = MaterialTheme.colorScheme.primary,
                                containerColor = MaterialTheme.colorScheme.primaryContainer,
                                size = 34.dp,
                                iconSize = 18.dp
                            )
                            Spacer(Modifier.width(8.dp))
                            Column {
                                Text("Laporan Bulan", style = MaterialTheme.typography.titleSmall)
                                Text(
                                    "Grafik & CSV/PDF",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }
                }
            }

            // Optional H-3 Recurring Bills Reminder Banner
            val currentMonthKey = today.take(7)
            val dueSoonBills = if (state.prefs.recurringBillsEnabled) {
                state.finance.recurringBills.filter { bill ->
                    bill.isActive &&
                        bill.lastPaidMonthKey != currentMonthKey &&
                        computeBillDaysRemaining(bill.dueDayOfMonth) in 0..3
                }
            } else emptyList()
            if (dueSoonBills.isNotEmpty()) {
                item {
                    LedgerCard(
                        onClick = onOpenRecurringBills,
                        containerColor = semantic.businessContainer,
                        contentPadding = PaddingValues(14.dp),
                        modifier = Modifier.testTag("home_recurring_bills_banner")
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier.weight(1f)
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.NotificationsActive,
                                    contentDescription = "Pengingat tagihan rutin",
                                    tint = semantic.business,
                                    modifier = Modifier.size(20.dp)
                                )
                                Spacer(Modifier.width(8.dp))
                                Text(
                                    text = "${dueSoonBills.size} tagihan rutin jatuh tempo ≤ 3 hari",
                                    style = MaterialTheme.typography.titleSmall,
                                    color = MaterialTheme.colorScheme.onTertiaryContainer
                                )
                            }
                            TextButton(onClick = onOpenRecurringBills) {
                                Text("Kelola")
                            }
                        }
                        Spacer(Modifier.height(6.dp))
                        dueSoonBills.take(3).forEach { bill ->
                            val d = computeBillDaysRemaining(bill.dueDayOfMonth)
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 2.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = "${bill.name} (${if (d == 0) "Hari ini" else "H-$d"})",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onTertiaryContainer
                                    )
                                    Text(
                                        text = formatRupiah(bill.amount, privacy),
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onTertiaryContainer.copy(alpha = 0.8f)
                                    )
                                }
                                TextButton(onClick = { onMarkBillPaid(bill.id, currentMonthKey) }) {
                                    Text("Lunas")
                                }
                            }
                        }
                    }
                }
            }

            // Upcoming Schedules
            item {
                SectionHeader(
                    title = "Jadwal Terdekat",
                    actionLabel = "Lihat semua",
                    onActionClick = { onNavigateActivity(2) }
                )
            }
            if (state.life.upcomingSchedules.isEmpty()) {
                item {
                    EmptyStateCard(
                        icon = Icons.Outlined.CalendarToday,
                        title = "Tidak ada jadwal mendesak",
                        subtitle = "Tambahkan agenda baru lewat tombol + Quick Add."
                    )
                }
            } else {
                item {
                    LedgerCard(contentPadding = PaddingValues(vertical = 6.dp, horizontal = 12.dp)) {
                        state.life.upcomingSchedules.forEachIndexed { idx, item ->
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 4.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                IconButton(onClick = { onToggleSchedule(item.id, !item.isCompleted) }) {
                                    Icon(
                                        imageVector = if (item.isCompleted) Icons.Outlined.CheckCircle else Icons.Outlined.RadioButtonUnchecked,
                                        contentDescription = "Tandai selesai",
                                        tint = if (item.isCompleted) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline
                                    )
                                }
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = item.title,
                                        style = MaterialTheme.typography.titleSmall,
                                        color = MaterialTheme.colorScheme.onSurface,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        text = formatDateTime(item.startTime),
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                StatusPill(
                                    text = item.priority.label,
                                    textColor = MaterialTheme.colorScheme.onSecondaryContainer,
                                    containerColor = MaterialTheme.colorScheme.secondaryContainer
                                )
                            }
                            if (idx < state.life.upcomingSchedules.lastIndex) {
                                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                            }
                        }
                    }
                }
            }

            // Recent Transactions
            item {
                SectionHeader(
                    title = "Transaksi Terbaru",
                    actionLabel = "Keuangan",
                    onActionClick = { onNavigateFinance(0) }
                )
            }
            val recentTx = state.finance.transactions.take(5)
            if (recentTx.isEmpty()) {
                item {
                    EmptyStateCard(
                        icon = Icons.Outlined.ReceiptLong,
                        title = "Belum ada transaksi",
                        subtitle = "Catat pemasukan, pengeluaran, atau transfer pertama Anda."
                    )
                }
            } else {
                items(recentTx, key = { it.id }) { tx ->
                    CompactTransactionRow(
                        tx = tx,
                        accountMap = accountMap,
                        isPrivacyEnabled = privacy,
                        onEdit = { onEditTransaction(tx) }
                    )
                }
            }
        }
    }
}

@Composable
private fun BalanceMiniTile(
    label: String,
    amount: Long,
    icon: ImageVector,
    isPrivacyEnabled: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        onClick = onClick,
        shape = MaterialTheme.shapes.medium,
        color = MaterialTheme.colorScheme.surface.copy(alpha = 0.72f),
        modifier = modifier
    ) {
        Column(modifier = Modifier.padding(10.dp)) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(16.dp)
            )
            Spacer(Modifier.height(6.dp))
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1
            )
            Spacer(Modifier.height(2.dp))
            PrivacyAmountText(
                amount = amount,
                isPrivacyEnabled = isPrivacyEnabled,
                style = MoneySmallStyle.copy(fontWeight = FontWeight.SemiBold),
                color = MaterialTheme.colorScheme.onSurface
            )
        }
    }
}

@Composable
fun CompactTransactionRow(
    tx: TransactionEntity,
    accountMap: Map<Long, AccountEntity>,
    isPrivacyEnabled: Boolean,
    categoryName: String? = null,
    onEdit: (() -> Unit)? = null,
    onDelete: (() -> Unit)? = null
) {
    val semantic = LocalSemanticColors.current
    val fromName = accountMap[tx.accountId]?.name ?: "Rekening"
    val toName = tx.toAccountId?.let { accountMap[it]?.name } ?: ""

    val (icon, tint, bg) = when (tx.type) {
        TransactionType.PEMASUKAN -> Triple(Icons.Outlined.SouthWest, semantic.income, semantic.incomeContainer)
        TransactionType.PENGELUARAN -> Triple(Icons.Outlined.NorthEast, semantic.expense, semantic.expenseContainer)
        TransactionType.TRANSFER -> Triple(Icons.Outlined.SwapHoriz, semantic.transfer, semantic.transferContainer)
    }

    val signedAmount = when (tx.type) {
        TransactionType.PEMASUKAN -> tx.amount
        TransactionType.PENGELUARAN -> -tx.amount
        TransactionType.TRANSFER -> tx.amount
    }

    LedgerCard(
        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 12.dp),
        onClick = onEdit
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconCircleBadge(icon = icon, tint = tint, containerColor = bg)
            Spacer(Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = tx.title,
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                if (tx.receiptPath.isNotBlank()) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(3.dp),
                        modifier = Modifier.padding(top = 2.dp)
                    ) {
                        Icon(
                            Icons.Outlined.ReceiptLong,
                            contentDescription = "Ada lampiran struk",
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(12.dp)
                        )
                        Text(
                            text = "Lampiran struk",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                }
                Spacer(Modifier.height(2.dp))
                Text(
                    text = buildString {
                        if (tx.type == TransactionType.TRANSFER && toName.isNotEmpty()) {
                            append("$fromName → $toName")
                        } else {
                            append(fromName)
                            if (!categoryName.isNullOrBlank()) append(" • $categoryName")
                        }
                        append(" • ${formatDateTime(tx.occurredAt)}")
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                if (tx.type == TransactionType.TRANSFER) {
                    Spacer(Modifier.height(4.dp))
                    TransferBadge(transferLabel = tx.transferLabel)
                    if (tx.adminFeeAmount > 0L) {
                        val received = (tx.amount - tx.adminFeeAmount).coerceAtLeast(0L)
                        Spacer(Modifier.height(2.dp))
                        Text(
                            text = if (isPrivacyEnabled) {
                                "Admin: •••• • Masuk: ••••"
                            } else {
                                "Admin: ${formatRupiah(tx.adminFeeAmount)} • Masuk: ${formatRupiah(received)}"
                            },
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
            Spacer(Modifier.width(8.dp))
            Column(horizontalAlignment = Alignment.End) {
                PrivacyAmountText(
                    amount = signedAmount,
                    isPrivacyEnabled = isPrivacyEnabled,
                    style = MoneyMediumStyle,
                    color = tint,
                    signed = tx.type != TransactionType.TRANSFER
                )
                Row {
                    if (onEdit != null) {
                        androidx.compose.material3.TextButton(
                            onClick = onEdit,
                            contentPadding = PaddingValues(horizontal = 6.dp, vertical = 0.dp)
                        ) {
                            Text(
                                text = "Edit",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.primary
                            )
                        }
                    }
                    if (onDelete != null) {
                        androidx.compose.material3.TextButton(
                            onClick = onDelete,
                            contentPadding = PaddingValues(horizontal = 6.dp, vertical = 0.dp)
                        ) {
                            Text(
                                text = "Hapus",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.error
                            )
                        }
                    }
                }
            }
        }
    }
}
