package com.example.ui.social

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.Send
import androidx.compose.material.icons.outlined.AccountBalanceWallet
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.AutoStories
import androidx.compose.material.icons.outlined.BubbleChart
import androidx.compose.material.icons.outlined.CalendarToday
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.GridView
import androidx.compose.material.icons.outlined.History
import androidx.compose.material.icons.outlined.Insights
import androidx.compose.material.icons.outlined.LocalFireDepartment
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.SwapHoriz
import androidx.compose.material.icons.outlined.VisibilityOff
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.core.model.HabitTargetPeriod
import com.example.core.model.TransactionType
import com.example.core.util.formatDateTime
import com.example.core.util.formatRupiah
import com.example.core.util.isoDateToShort
import com.example.core.util.moodEmojiAndLabel
import com.example.core.util.todayIsoDate
import com.example.data.social.RemoteFriendEntry
import com.example.data.social.ShareableAppCard
import com.example.data.social.SocialConstants
import com.example.data.social.SocialUiState
import com.example.domain.usecase.HabitStreakCalculator
import com.example.ui.state.MainUiState

data class AppCardCategoryMeta(
    val key: String,
    val label: String,
    val icon: ImageVector,
    val accent: Color,
    val container: Color
)

@Composable
fun appCardCategoryMeta(category: String): AppCardCategoryMeta {
    val scheme = MaterialTheme.colorScheme
    return when (category.uppercase()) {
        SocialConstants.APP_CARD_FINANCE -> AppCardCategoryMeta(
            key = SocialConstants.APP_CARD_FINANCE,
            label = "Keuangan",
            icon = Icons.Outlined.AccountBalanceWallet,
            accent = Color(0xFF0F766E),
            container = Color(0xFFCCFBF1)
        )
        SocialConstants.APP_CARD_HABIT -> AppCardCategoryMeta(
            key = SocialConstants.APP_CARD_HABIT,
            label = "Streak & Rutinitas",
            icon = Icons.Outlined.LocalFireDepartment,
            accent = Color(0xFFC2410C),
            container = Color(0xFFFFEDD5)
        )
        SocialConstants.APP_CARD_ACTIVITY -> AppCardCategoryMeta(
            key = SocialConstants.APP_CARD_ACTIVITY,
            label = "Aktivitas",
            icon = Icons.Outlined.CalendarToday,
            accent = Color(0xFF1D4ED8),
            container = Color(0xFFDBEAFE)
        )
        SocialConstants.APP_CARD_JOURNAL -> AppCardCategoryMeta(
            key = SocialConstants.APP_CARD_JOURNAL,
            label = "Jurnal",
            icon = Icons.Outlined.AutoStories,
            accent = Color(0xFF6D28D9),
            container = Color(0xFFEDE9FE)
        )
        SocialConstants.APP_CARD_MOOD_BUBBLE -> AppCardCategoryMeta(
            key = SocialConstants.APP_CARD_MOOD_BUBBLE,
            label = "Mood Bubble",
            icon = Icons.Outlined.BubbleChart,
            accent = Color(0xFF9333EA),
            container = Color(0xFFF3E8FF)
        )
        SocialConstants.APP_CARD_INSIGHTS -> AppCardCategoryMeta(
            key = SocialConstants.APP_CARD_INSIGHTS,
            label = "Insights",
            icon = Icons.Outlined.Insights,
            accent = Color(0xFF0F766E),
            container = Color(0xFFCCFBF1)
        )
        SocialConstants.APP_CARD_MOOD_CALENDAR -> AppCardCategoryMeta(
            key = SocialConstants.APP_CARD_MOOD_CALENDAR,
            label = "Kalender Warna",
            icon = Icons.Outlined.GridView,
            accent = Color(0xFFBE185D),
            container = Color(0xFFFCE7F3)
        )
        else -> AppCardCategoryMeta(
            key = category,
            label = "Kartu Momen",
            icon = Icons.Outlined.AutoAwesome,
            accent = scheme.primary,
            container = scheme.primaryContainer
        )
    }
}

@Composable
fun AppCardVisual(
    category: String,
    title: String,
    subtitle: String,
    metricText: String,
    hideAmount: Boolean,
    payload: String = "",
    isDarkBackdrop: Boolean = false,
    modifier: Modifier = Modifier
) {
    val meta = appCardCategoryMeta(category)
    val surfaceBg = if (isDarkBackdrop) {
        Color.White.copy(alpha = 0.96f)
    } else {
        MaterialTheme.colorScheme.surfaceContainerLowest
    }
    val titleColor = Color(0xFF18181B)
    val bodyColor = Color(0xFF52525B)

    Surface(
        shape = RoundedCornerShape(18.dp),
        color = surfaceBg,
        border = BorderStroke(1.dp, meta.accent.copy(alpha = 0.28f)),
        shadowElevation = 0.dp,
        tonalElevation = 0.dp,
        modifier = modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Box(
                    modifier = Modifier
                        .size(38.dp)
                        .clip(CircleShape)
                        .background(meta.container),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = meta.icon,
                        contentDescription = null,
                        tint = meta.accent,
                        modifier = Modifier.size(20.dp)
                    )
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = meta.label,
                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                        color = meta.accent,
                        maxLines = 1
                    )
                    Text(
                        text = title.ifBlank { "Kartu LifeLedger" },
                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                        color = titleColor,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            if (hideAmount) {
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = meta.container.copy(alpha = 0.65f)
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.VisibilityOff,
                            contentDescription = null,
                            tint = meta.accent,
                            modifier = Modifier.size(14.dp)
                        )
                        Text(
                            text = "Nominal disembunyikan",
                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                            color = meta.accent
                        )
                    }
                }
            } else if (metricText.isNotBlank()) {
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = meta.container.copy(alpha = 0.72f)
                ) {
                    Text(
                        text = metricText,
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                        color = meta.accent,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                    )
                }
            }

            if (payload.isNotBlank()) {
                when (category.uppercase()) {
                    SocialConstants.APP_CARD_MOOD_BUBBLE -> MoodBubbleShareVisual(payload, meta.accent)
                    SocialConstants.APP_CARD_INSIGHTS -> InsightsSummaryShareVisual(payload, meta.accent, meta.container)
                    SocialConstants.APP_CARD_MOOD_CALENDAR -> MoodCalendarShareVisual(payload)
                }
            } else if (subtitle.isNotBlank()) {
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = bodyColor,
                    maxLines = 3,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

private enum class ShareDestination { CHAT, STATUS }

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ShareAppDataBottomSheet(
    state: MainUiState,
    socialState: SocialUiState,
    preselectedFriend: RemoteFriendEntry? = null,
    initialCard: ShareableAppCard? = null,
    defaultToStatus: Boolean = false,
    onOpenTransferSaldo: (() -> Unit)? = null,
    onSendToChat: (friendUid: String, card: ShareableAppCard, note: String) -> Unit,
    onPostToStatus: (card: ShareableAppCard, caption: String) -> Unit,
    onDismiss: () -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val acceptedFriends = remember(socialState.friends, socialState.acceptedRequestUids) {
        socialState.friends.filter { it.friendUid in socialState.acceptedRequestUids }
    }

    val initialTabCategory = remember(initialCard) {
        when (initialCard?.category) {
            SocialConstants.APP_CARD_MOOD_BUBBLE,
            SocialConstants.APP_CARD_MOOD_CALENDAR,
            SocialConstants.APP_CARD_INSIGHTS -> SocialConstants.APP_CARD_INSIGHTS
            null -> SocialConstants.APP_CARD_HABIT
            else -> initialCard.category
        }
    }
    var selectedCategory by remember(initialCard) { mutableStateOf(initialTabCategory) }
    var hideAmount by remember(initialCard) {
        mutableStateOf(
            if (initialCard?.category == SocialConstants.APP_CARD_FINANCE) initialCard.hideAmount
            else true
        )
    }
    var rawSelectedCard by remember(initialCard) { mutableStateOf(initialCard) }
    var destination by remember(preselectedFriend, defaultToStatus) {
        mutableStateOf(
            if (defaultToStatus || preselectedFriend == null) ShareDestination.STATUS
            else ShareDestination.CHAT
        )
    }
    var targetFriendUid by remember(preselectedFriend, acceptedFriends) {
        mutableStateOf(preselectedFriend?.friendUid ?: acceptedFriends.firstOrNull()?.friendUid.orEmpty())
    }
    var noteDraft by remember { mutableStateOf("") }

    val effectiveCard = remember(rawSelectedCard, hideAmount) {
        rawSelectedCard?.let { card ->
            if (card.category == SocialConstants.APP_CARD_FINANCE) {
                card.copy(
                    hideAmount = hideAmount,
                    metricText = if (hideAmount) "" else card.metricText
                )
            } else {
                card
            }
        }
    }

    val today = todayIsoDate()
    val activeHabitIds = remember(state.life.habits) { state.life.habits.map { it.id }.toSet() }
    val globalStreak = remember(state.life.habitLogs, activeHabitIds, today) {
        HabitStreakCalculator.computeGlobalStreak(
            logs = state.life.habitLogs,
            activeHabitIds = activeHabitIds,
            referenceDate = today
        ).currentStreak
    }
    val completedTodayCount = remember(state.life.habitLogs, today) {
        state.life.habitLogs.count { it.logDate == today && it.completed }
    }
    val recentTransactions = remember(state.finance.transactions) {
        state.finance.transactions.sortedByDescending { it.occurredAt }.take(12)
    }
    val recentActivities = remember(state.life.activities) {
        state.life.activities.sortedByDescending { it.startedAt }.take(8)
    }
    val upcomingSchedules = remember(state.life.schedules) {
        state.life.schedules.sortedBy { it.startTime }.take(8)
    }
    val recentJournals = remember(state.life.journals) {
        state.life.journals.sortedByDescending { it.entryDate }.take(10)
    }

    val categoryOptions = remember {
        listOf(
            SocialConstants.APP_CARD_HABIT to "Streak",
            SocialConstants.APP_CARD_INSIGHTS to "Insights",
            SocialConstants.APP_CARD_FINANCE to "Keuangan",
            SocialConstants.APP_CARD_ACTIVITY to "Aktivitas",
            SocialConstants.APP_CARD_JOURNAL to "Jurnal"
        )
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = MaterialTheme.colorScheme.surface
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(horizontal = 16.dp)
                .padding(bottom = 16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(40.dp)
                        .clip(CircleShape)
                        .background(MaterialTheme.colorScheme.primaryContainer),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Outlined.AutoAwesome,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(22.dp)
                    )
                }
                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(
                        text = "Bagikan Momen",
                        style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold)
                    )
                    Text(
                        text = "100% opsional. Pilih kartu yang ingin dibagikan ke Chat atau Status.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            if (!socialState.isSignedIn) {
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.7f),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = "Masuk dengan akun Google di tab Sosial terlebih dahulu untuk mengirim ke Chat atau Status.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onErrorContainer,
                        modifier = Modifier.padding(12.dp)
                    )
                }
            }

            // Category chips
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                categoryOptions.forEach { (catKey, label) ->
                    FilterChip(
                        selected = selectedCategory == catKey,
                        onClick = { selectedCategory = catKey },
                        label = { Text(label) },
                        modifier = Modifier.testTag("share_cat_$catKey")
                    )
                }
            }

            // Privacy toggle for finance
            if (selectedCategory == SocialConstants.APP_CARD_FINANCE) {
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = MaterialTheme.colorScheme.surfaceContainerLow,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Sembunyikan nominal",
                                style = MaterialTheme.typography.titleSmall
                            )
                            Text(
                                text = "Jaga privasi angka Rupiah pada kartu yang dibagikan",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Switch(
                            checked = hideAmount,
                            onCheckedChange = { hideAmount = it },
                            modifier = Modifier.testTag("share_hide_amount_switch")
                        )
                    }
                }
            }

            val insightChoices = remember(
                state.life.moods,
                state.life.habits,
                state.life.habitLogs,
                state.life.schedules,
                today
            ) {
                listOf(
                    InsightsShareCardBuilder.buildMoodBubbleCard(state.life.moods, allTime = false),
                    InsightsShareCardBuilder.buildInsightsSummaryCard(
                        habits = state.life.habits,
                        habitLogs = state.life.habitLogs,
                        moods = state.life.moods,
                        schedules = state.life.schedules,
                        todayIso = today
                    ),
                    InsightsShareCardBuilder.buildMoodCalendarCard(state.life.moods, isYearView = false),
                    InsightsShareCardBuilder.buildMoodCalendarCard(state.life.moods, isYearView = true),
                    InsightsShareCardBuilder.buildMoodBubbleCard(state.life.moods, allTime = true)
                )
            }

            // Scrollable item picker
            LazyColumn(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 120.dp, max = 230.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
                contentPadding = PaddingValues(vertical = 2.dp)
            ) {
                when (selectedCategory) {
                    SocialConstants.APP_CARD_INSIGHTS -> {
                        items(insightChoices, key = { "ins_${it.category}_${it.title}" }) { card ->
                            val isSelected = rawSelectedCard?.category == card.category &&
                                rawSelectedCard?.title == card.title
                            ShareCandidateRow(
                                title = card.title,
                                subtitle = card.metricText,
                                selected = isSelected,
                                onClick = { rawSelectedCard = card }
                            )
                        }
                    }

                    SocialConstants.APP_CARD_FINANCE -> {
                        if (onOpenTransferSaldo != null) {
                            item(key = "finance_transfer_saldo_shortcut") {
                                Surface(
                                    onClick = {
                                        onDismiss()
                                        onOpenTransferSaldo()
                                    },
                                    shape = RoundedCornerShape(14.dp),
                                    color = Color(0xFFCCFBF1),
                                    border = BorderStroke(1.dp, Color(0xFF0F766E).copy(alpha = 0.35f)),
                                    shadowElevation = 0.dp,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .testTag("share_finance_transfer_saldo_btn")
                                ) {
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(horizontal = 12.dp, vertical = 10.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                                    ) {
                                        Icon(
                                            imageVector = Icons.Outlined.SwapHoriz,
                                            contentDescription = null,
                                            tint = Color(0xFF0F766E),
                                            modifier = Modifier.size(22.dp)
                                        )
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(
                                                text = "Transfer Saldo ke Teman",
                                                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                                                color = Color(0xFF0F766E)
                                            )
                                            Text(
                                                text = "Kirim catatan transfer tersinkron (Pengeluaran / Pemasukan)",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = Color(0xFF115E59)
                                            )
                                        }
                                    }
                                }
                            }
                        }
                        if (recentTransactions.isEmpty()) {
                            item {
                                ShareEmptyHint("Belum ada transaksi keuangan untuk dibagikan.")
                            }
                        } else {
                            items(recentTransactions, key = { "tx_${it.id}" }) { tx ->
                                val typeLabel = when (tx.type) {
                                    TransactionType.PEMASUKAN -> "Pemasukan"
                                    TransactionType.PENGELUARAN -> "Pengeluaran"
                                    TransactionType.TRANSFER -> "Transfer"
                                }
                                val candidate = ShareableAppCard(
                                    category = SocialConstants.APP_CARD_FINANCE,
                                    title = tx.title.ifBlank { typeLabel },
                                    subtitle = buildString {
                                        append(typeLabel)
                                        append(" • ")
                                        append(formatDateTime(tx.occurredAt))
                                        if (tx.note.isNotBlank()) {
                                            append("\n")
                                            append(tx.note.take(120))
                                        }
                                    },
                                    metricText = formatRupiah(tx.amount),
                                    hideAmount = hideAmount
                                )
                                val isSelected = rawSelectedCard?.category == SocialConstants.APP_CARD_FINANCE &&
                                    rawSelectedCard?.title == candidate.title &&
                                    rawSelectedCard?.subtitle == candidate.subtitle
                                ShareCandidateRow(
                                    title = candidate.title,
                                    subtitle = if (hideAmount) "$typeLabel • Nominal disembunyikan"
                                    else "$typeLabel • ${candidate.metricText}",
                                    selected = isSelected,
                                    onClick = { rawSelectedCard = candidate }
                                )
                            }
                        }
                    }

                    SocialConstants.APP_CARD_HABIT -> {
                        item(key = "habit_global_summary") {
                            val totalHabits = state.life.habits.size
                            val summaryCard = ShareableAppCard(
                                category = SocialConstants.APP_CARD_HABIT,
                                title = "Ringkasan Streak & Rutinitas",
                                subtitle = "Selesai hari ini: $completedTodayCount/$totalHabits rutinitas",
                                metricText = "$globalStreak hari streak"
                            )
                            val isSelected = rawSelectedCard?.category == SocialConstants.APP_CARD_HABIT &&
                                rawSelectedCard?.title == summaryCard.title
                            ShareCandidateRow(
                                title = summaryCard.title,
                                subtitle = "${summaryCard.metricText} • ${summaryCard.subtitle}",
                                selected = isSelected,
                                onClick = { rawSelectedCard = summaryCard }
                            )
                        }
                        items(state.life.habits, key = { "hab_${it.id}" }) { habit ->
                            val period = HabitTargetPeriod.entries.firstOrNull { it.name == habit.targetPeriod }
                                ?: HabitTargetPeriod.DAILY
                            val habitCard = ShareableAppCard(
                                category = SocialConstants.APP_CARD_HABIT,
                                title = habit.name,
                                subtitle = "${period.label} • Best ${habit.bestStreak} hari",
                                metricText = "${habit.currentStreak} hari streak"
                            )
                            val isSelected = rawSelectedCard?.category == SocialConstants.APP_CARD_HABIT &&
                                rawSelectedCard?.title == habitCard.title
                            ShareCandidateRow(
                                title = habit.name,
                                subtitle = "${habit.currentStreak} hari • Best ${habit.bestStreak}",
                                selected = isSelected,
                                onClick = { rawSelectedCard = habitCard }
                            )
                        }
                    }

                    SocialConstants.APP_CARD_ACTIVITY -> {
                        if (recentActivities.isEmpty() && upcomingSchedules.isEmpty()) {
                            item {
                                ShareEmptyHint("Belum ada log aktivitas atau jadwal untuk dibagikan.")
                            }
                        } else {
                            items(recentActivities, key = { "act_${it.id}" }) { act ->
                                val actCard = ShareableAppCard(
                                    category = SocialConstants.APP_CARD_ACTIVITY,
                                    title = act.title,
                                    subtitle = buildString {
                                        append(act.category)
                                        append(" • ")
                                        append(isoDateToShort(act.logDate))
                                        if (act.note.isNotBlank()) append("\n${act.note.take(100)}")
                                    },
                                    metricText = "${act.durationMinutes} menit"
                                )
                                val isSelected = rawSelectedCard?.category == SocialConstants.APP_CARD_ACTIVITY &&
                                    rawSelectedCard?.title == actCard.title &&
                                    rawSelectedCard?.metricText == actCard.metricText
                                ShareCandidateRow(
                                    title = act.title,
                                    subtitle = "${act.category} • ${act.durationMinutes} mnt",
                                    selected = isSelected,
                                    onClick = { rawSelectedCard = actCard }
                                )
                            }
                            items(upcomingSchedules, key = { "sch_${it.id}" }) { sch ->
                                val statusText = if (sch.isCompleted) "Selesai" else "Terjadwal"
                                val schCard = ShareableAppCard(
                                    category = SocialConstants.APP_CARD_ACTIVITY,
                                    title = sch.title,
                                    subtitle = buildString {
                                        append(formatDateTime(sch.startTime))
                                        if (sch.description.isNotBlank()) append("\n${sch.description.take(100)}")
                                    },
                                    metricText = statusText
                                )
                                val isSelected = rawSelectedCard?.category == SocialConstants.APP_CARD_ACTIVITY &&
                                    rawSelectedCard?.title == schCard.title &&
                                    rawSelectedCard?.metricText == schCard.metricText
                                ShareCandidateRow(
                                    title = sch.title,
                                    subtitle = "$statusText • ${formatDateTime(sch.startTime)}",
                                    selected = isSelected,
                                    onClick = { rawSelectedCard = schCard }
                                )
                            }
                        }
                    }

                    SocialConstants.APP_CARD_JOURNAL -> {
                        if (state.prefs.lockJournal) {
                            item {
                                Surface(
                                    shape = RoundedCornerShape(12.dp),
                                    color = MaterialTheme.colorScheme.surfaceContainerLow,
                                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f)),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Row(
                                        modifier = Modifier.padding(12.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                                    ) {
                                        Icon(
                                            Icons.Outlined.Lock,
                                            contentDescription = null,
                                            tint = MaterialTheme.colorScheme.primary
                                        )
                                        Text(
                                            text = "Jurnal sedang dikunci demi privasi. Buka kunci dari tab Jurnal jika ingin membagikan cuplikan.",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                }
                            }
                        } else if (recentJournals.isEmpty()) {
                            item {
                                ShareEmptyHint("Belum ada entri jurnal untuk dibagikan.")
                            }
                        } else {
                            items(recentJournals, key = { "jrn_${it.id}" }) { entry ->
                                val moodPart = entry.moodLevel?.let { lvl ->
                                    val (e, l) = moodEmojiAndLabel(lvl)
                                    "$e $l"
                                } ?: ""
                                val snippet = entry.content.trim().take(120)
                                val jCard = ShareableAppCard(
                                    category = SocialConstants.APP_CARD_JOURNAL,
                                    title = entry.title.ifBlank { "Jurnal ${isoDateToShort(entry.entryDate)}" },
                                    subtitle = snippet.ifBlank { entry.gratitudeNote.take(120) },
                                    metricText = listOf(isoDateToShort(entry.entryDate), moodPart)
                                        .filter { it.isNotBlank() }
                                        .joinToString(" • ")
                                )
                                val isSelected = rawSelectedCard?.category == SocialConstants.APP_CARD_JOURNAL &&
                                    rawSelectedCard?.title == jCard.title &&
                                    rawSelectedCard?.metricText == jCard.metricText
                                ShareCandidateRow(
                                    title = jCard.title,
                                    subtitle = jCard.metricText,
                                    selected = isSelected,
                                    onClick = { rawSelectedCard = jCard }
                                )
                            }
                        }
                    }
                }
            }

            if (effectiveCard != null) {
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.4f))
                Text(
                    text = "Pratinjau Kartu",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                AppCardVisual(
                    category = effectiveCard.category,
                    title = effectiveCard.title,
                    subtitle = effectiveCard.subtitle,
                    metricText = effectiveCard.metricText,
                    hideAmount = effectiveCard.hideAmount,
                    payload = effectiveCard.payload
                )
            }

            // Destination selector
            SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                SegmentedButton(
                    selected = destination == ShareDestination.CHAT,
                    onClick = { destination = ShareDestination.CHAT },
                    shape = SegmentedButtonDefaults.itemShape(index = 0, count = 2),
                    modifier = Modifier.testTag("share_dest_chat")
                ) {
                    Text("Room Chat", maxLines = 1)
                }
                SegmentedButton(
                    selected = destination == ShareDestination.STATUS,
                    onClick = { destination = ShareDestination.STATUS },
                    shape = SegmentedButtonDefaults.itemShape(index = 1, count = 2),
                    modifier = Modifier.testTag("share_dest_status")
                ) {
                    Text("Status & Story", maxLines = 1)
                }
            }

            // Friend picker when destination is Room Chat and no preselected friend
            if (destination == ShareDestination.CHAT && preselectedFriend == null) {
                if (acceptedFriends.isEmpty()) {
                    Text(
                        text = "Belum ada teman yang diterima untuk menerima kartu chat.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                } else {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        acceptedFriends.forEach { friend ->
                            val shortName = friend.displayName.trim().ifBlank { friend.friendCode }
                            FilterChip(
                                selected = targetFriendUid == friend.friendUid,
                                onClick = { targetFriendUid = friend.friendUid },
                                label = { Text(shortName, maxLines = 1) }
                            )
                        }
                    }
                }
            }

            OutlinedTextField(
                value = noteDraft,
                onValueChange = { noteDraft = it.take(160) },
                label = {
                    Text(
                        if (destination == ShareDestination.CHAT) "Catatan singkat (opsional)"
                        else "Caption Status (opsional)"
                    )
                },
                singleLine = true,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("share_note_input")
            )

            val canSubmit = socialState.isSignedIn &&
                effectiveCard != null &&
                (destination == ShareDestination.STATUS || targetFriendUid.isNotBlank())

            Button(
                onClick = {
                    val card = effectiveCard ?: return@Button
                    if (destination == ShareDestination.CHAT) {
                        onSendToChat(targetFriendUid, card, noteDraft.trim())
                    } else {
                        onPostToStatus(card, noteDraft.trim())
                    }
                },
                enabled = canSubmit,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp)
                    .testTag("share_confirm_submit_btn")
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Outlined.Send,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(Modifier.width(8.dp))
                Text(
                    text = if (destination == ShareDestination.CHAT) {
                        val destName = preselectedFriend?.displayName
                            ?: acceptedFriends.firstOrNull { it.friendUid == targetFriendUid }?.displayName
                            ?: "Chat"
                        "Kirim ke ${destName.substringBefore(" ")}"
                    } else {
                        "Bagikan ke Status"
                    }
                )
            }
        }
    }
}

@Composable
private fun ShareCandidateRow(
    title: String,
    subtitle: String,
    selected: Boolean,
    onClick: () -> Unit
) {
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(12.dp),
        color = if (selected) MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.7f)
        else MaterialTheme.colorScheme.surfaceContainerLow,
        border = BorderStroke(
            width = if (selected) 1.5.dp else 1.dp,
            color = if (selected) MaterialTheme.colorScheme.primary
            else MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.4f)
        ),
        shadowElevation = 0.dp,
        tonalElevation = 0.dp,
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleSmall,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                if (subtitle.isNotBlank()) {
                    Text(
                        text = subtitle,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
            if (selected) {
                Icon(
                    imageVector = Icons.Outlined.CheckCircle,
                    contentDescription = "Terpilih",
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(20.dp)
                )
            }
        }
    }
}

@Composable
private fun ShareEmptyHint(text: String) {
    Surface(
        shape = RoundedCornerShape(12.dp),
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        modifier = Modifier.fillMaxWidth()
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(14.dp)
        )
    }
}
