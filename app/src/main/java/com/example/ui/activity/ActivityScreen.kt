package com.example.ui.activity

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
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AcUnit
import androidx.compose.material.icons.outlined.CalendarToday
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.History
import androidx.compose.material.icons.outlined.LocalFireDepartment
import androidx.compose.material.icons.outlined.Mood
import androidx.compose.material.icons.outlined.RadioButtonUnchecked
import androidx.compose.material.icons.outlined.Repeat
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.ScrollableTabRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.Alarm
import androidx.compose.material.icons.outlined.AlarmOff
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.NotificationsActive
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.core.model.HabitTargetPeriod
import com.example.core.util.IconColorCatalog
import com.example.core.util.formatDateTime
import com.example.core.util.formatTimeOnly
import com.example.core.util.isoDateToShort
import com.example.core.util.moodEmojiAndLabel
import com.example.core.util.shiftIsoDate
import com.example.core.util.todayIsoDate
import com.example.data.local.entity.HabitEntity
import com.example.data.local.entity.HabitLogEntity
import com.example.data.social.ShareableAppCard
import com.example.data.social.SocialConstants
import com.example.notification.HabitAlarmScheduler
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.IconCircleBadge
import com.example.ui.components.LedgerCard
import com.example.ui.components.SectionHeader
import com.example.ui.components.StatusPill
import com.example.domain.usecase.GamificationEngine
import com.example.domain.usecase.HabitStreakCalculator
import com.example.ui.gamification.DailyMissionsPreviewCard
import com.example.ui.gamification.GamificationMiniBanner
import com.example.ui.gamification.StreakFreezeUsedBanner
import com.example.ui.state.MainUiState
import com.example.ui.theme.LocalSemanticColors
import java.util.Calendar

@Composable
fun ActivityScreen(
    state: MainUiState,
    selectedTab: Int,
    onSelectTab: (Int) -> Unit,
    onAddMoodQuick: (Int) -> Unit,
    onDeleteMood: (Long) -> Unit,
    onDeleteActivity: (Long) -> Unit,
    onToggleSchedule: (Long, Boolean) -> Unit,
    onDeleteSchedule: (Long) -> Unit,
    onToggleHabitForDate: (Long, String) -> Unit,
    onIncrementHabitProgress: (Long, String) -> Unit,
    onUpdateHabitTarget: (Long, String, String, String, Int) -> Unit,
    onToggleFreezeForDate: (Long, String) -> Unit,
    onOpenRewardShopDialog: () -> Unit = {},
    onSaveHabitAlarm: (HabitEntity, String, Boolean, String, Boolean, Boolean) -> Unit,
    onMarkVacationLeave: (String, String) -> Unit = { _, _ -> },
    onDeleteHabit: (Long) -> Unit,
    onDismissTip: () -> Unit = {},
    onOpenGamification: () -> Unit = {},
    onOpenDailyChest: () -> Unit = {},
    onDismissFreezeBanner: () -> Unit = {},
    onShareCard: (ShareableAppCard?) -> Unit = {},
    modifier: Modifier = Modifier
) {
    val tabs = listOf("Mood", "Log Aktivitas", "Jadwal", "Rutinitas")
    val today = todayIsoDate()
    val completedTodayHabitIds = state.life.habitLogs
        .filter { it.logDate == today && it.completed }
        .map { it.habitId }
        .toSet()

    Box(modifier = modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 680.dp)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 12.dp)
            ) {
                Text(
                    text = "Aktivitas",
                    style = MaterialTheme.typography.headlineSmall,
                    color = MaterialTheme.colorScheme.onBackground
                )
                Text(
                    text = "Mood harian, aktivitas, jadwal & streak rutinitas",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            val gProfile = state.gamification.profile
            val showFreezeBanner = gProfile.lastFreezeUsedDate == today &&
                gProfile.lastFreezeBannerDismissedDate != today
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 16.dp, end = 16.dp, bottom = 8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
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

            ScrollableTabRow(
                selectedTabIndex = selectedTab,
                edgePadding = 16.dp,
                containerColor = MaterialTheme.colorScheme.background,
                contentColor = MaterialTheme.colorScheme.primary
            ) {
                tabs.forEachIndexed { index, label ->
                    Tab(
                        selected = selectedTab == index,
                        onClick = { onSelectTab(index) },
                        modifier = Modifier.testTag("activity_tab_$index"),
                        text = { Text(label, style = MaterialTheme.typography.labelLarge, maxLines = 1) }
                    )
                }
            }

            com.example.ui.components.OnboardingTipBanner(
                visible = !state.prefs.tooltipActivitySeen,
                title = "Tips Aktivitas",
                message = "Mood cukup dicatat 1x sehari (ketuk ulang untuk memperbarui). Di tab Rutinitas kamu bisa atur alarm, matriks bulanan & mode libur streak.",
                onDismiss = onDismissTip,
                testTag = "tooltip_activity",
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 6.dp)
            )

            when (selectedTab) {
                0 -> MoodTabContent(
                    state = state,
                    onAddMoodQuick = onAddMoodQuick,
                    onDeleteMood = onDeleteMood,
                    onOpenGamification = onOpenGamification,
                    onOpenDailyChest = onOpenDailyChest,
                    onShareCard = onShareCard
                )
                1 -> ActivityLogTabContent(state, onDeleteActivity, onShareCard)
                2 -> ScheduleTabContent(state, onToggleSchedule, onDeleteSchedule, onShareCard)
                3 -> HabitTabContent(
                    state = state,
                    completedTodayIds = completedTodayHabitIds,
                    onToggleHabitForDate = onToggleHabitForDate,
                    onIncrementHabitProgress = onIncrementHabitProgress,
                    onUpdateHabitTarget = onUpdateHabitTarget,
                    onToggleFreezeForDate = onToggleFreezeForDate,
                    onOpenRewardShopDialog = onOpenRewardShopDialog,
                    onSaveHabitAlarm = onSaveHabitAlarm,
                    onMarkVacationLeave = onMarkVacationLeave,
                    onDeleteHabit = onDeleteHabit,
                    onShareCard = onShareCard
                )
            }
        }
    }
}

@Composable
private fun MoodTabContent(
    state: MainUiState,
    onAddMoodQuick: (Int) -> Unit,
    onDeleteMood: (Long) -> Unit,
    onOpenGamification: () -> Unit,
    onOpenDailyChest: () -> Unit,
    onShareCard: (ShareableAppCard?) -> Unit
) {
    val today = todayIsoDate()
    val dailyMissions = remember(
        today,
        state.finance.transactions,
        state.life.habits,
        state.life.habitLogs,
        state.life.journals,
        state.life.moods,
        state.finance.pulsaTransactions,
        state.prefs.modulePulsaEnabled,
        state.prefs.lockJournal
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

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 16.dp, bottom = 140.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            val currentSlot = MoodVisualPalette.slotIndexForTime(System.currentTimeMillis())
            val currentSlotName = MoodVisualPalette.slotLabel(currentSlot)
            val currentSlotRange = MoodVisualPalette.slotRangeLabel(currentSlot)
            val todayMoods = state.life.moods
                .filter { it.logDate == today }
                .sortedBy { it.recordedAt }
            val currentSlotMood = todayMoods.lastOrNull {
                MoodVisualPalette.slotIndexForTime(it.recordedAt) == currentSlot
            }

            LedgerCard(containerColor = MaterialTheme.colorScheme.primaryContainer) {
                Text(
                    text = "Bagaimana perasaanmu sekarang?",
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onPrimaryContainer
                )
                Spacer(Modifier.height(2.dp))
                Text(
                    text = if (currentSlotMood != null) {
                        val (tEmoji, tLabel) = moodEmojiAndLabel(currentSlotMood.moodLevel)
                        "Slot $currentSlotName ($currentSlotRange): $tEmoji $tLabel • Ketuk untuk memperbarui"
                    } else {
                        "Slot $currentSlotName ($currentSlotRange) • Bisa check-in tiap 4 jam"
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.85f)
                )
                Spacer(Modifier.height(12.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    (1..5).forEach { level ->
                        val (emoji, label) = moodEmojiAndLabel(level)
                        val isSelected = currentSlotMood?.moodLevel == level
                        Surface(
                            onClick = { onAddMoodQuick(level) },
                            shape = MaterialTheme.shapes.medium,
                            color = if (isSelected) {
                                MaterialTheme.colorScheme.surface
                            } else {
                                MaterialTheme.colorScheme.surface.copy(alpha = 0.65f)
                            },
                            border = if (isSelected) {
                                BorderStroke(2.dp, MaterialTheme.colorScheme.primary)
                            } else {
                                BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f))
                            },
                            tonalElevation = 0.dp,
                            modifier = Modifier
                                .weight(1f)
                                .padding(horizontal = 3.dp)
                                .testTag("quick_mood_$level")
                        ) {
                            Column(
                                modifier = Modifier.padding(vertical = 10.dp),
                                horizontalAlignment = Alignment.CenterHorizontally
                            ) {
                                Text(emoji, style = MaterialTheme.typography.titleLarge)
                                Spacer(Modifier.height(2.dp))
                                Text(
                                    text = label,
                                    style = MaterialTheme.typography.labelSmall.copy(
                                        fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Normal
                                    ),
                                    color = if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }
                }
                if (todayMoods.isNotEmpty()) {
                    Spacer(Modifier.height(10.dp))
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        todayMoods.forEach { entry ->
                            val sIdx = MoodVisualPalette.slotIndexForTime(entry.recordedAt)
                            val (eEmoji, _) = moodEmojiAndLabel(entry.moodLevel)
                            Surface(
                                shape = RoundedCornerShape(999.dp),
                                color = MaterialTheme.colorScheme.surface.copy(alpha = 0.78f)
                            ) {
                                Text(
                                    text = "${MoodVisualPalette.slotShortLabel(sIdx)} $eEmoji",
                                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                                    color = MaterialTheme.colorScheme.onSurface,
                                    modifier = Modifier.padding(horizontal = 9.dp, vertical = 4.dp)
                                )
                            }
                        }
                    }
                }
            }
        }

        item {
            MoodBubbleCard(
                moods = state.life.moods,
                onShareCard = { card -> onShareCard(card) }
            )
        }

        item {
            MoodCalendarPixelsCard(
                moods = state.life.moods,
                habits = state.life.habits,
                habitLogs = state.life.habitLogs,
                activities = state.life.activities,
                schedules = state.life.schedules,
                onShareCard = { card -> onShareCard(card) }
            )
        }

        item {
            HabitMoodInsightsCard(
                habits = state.life.habits,
                habitLogs = state.life.habitLogs,
                moods = state.life.moods,
                activities = state.life.activities,
                schedules = state.life.schedules,
                onShareCard = { card -> onShareCard(card) }
            )
        }

        item {
            DailyMissionsPreviewCard(
                missions = dailyMissions,
                chestOpenedToday = state.gamification.profile.lastChestOpenedDate == today,
                onOpenChest = onOpenDailyChest,
                onOpenGamification = onOpenGamification
            )
        }

        item { SectionHeader(title = "Riwayat Mood") }
        if (state.life.moods.isEmpty()) {
            item {
                EmptyStateCard(
                    icon = Icons.Outlined.Mood,
                    title = "Belum ada catatan mood",
                    subtitle = "Pilih salah satu emoji di atas untuk mulai mencatat."
                )
            }
        } else {
            val activeHabitIds = state.life.habits.map { it.id }.toSet()
            val doneRoutinesByDate = state.life.habitLogs
                .filter { it.completed && (activeHabitIds.isEmpty() || it.habitId in activeHabitIds) }
                .groupBy { it.logDate }
                .mapValues { (_, list) -> list.map { it.habitId }.toSet().size }
            val activitiesByDate = state.life.activities.groupBy { it.logDate }
            val schedulesByDate = state.life.schedules.groupBy {
                MoodVisualPalette.epochMillisToIsoDate(it.startTime)
            }

            items(state.life.moods, key = { "mood_${it.id}" }) { mood ->
                val (emoji, label) = moodEmojiAndLabel(mood.moodLevel)
                val routineCount = doneRoutinesByDate[mood.logDate] ?: 0
                val actCount = activitiesByDate[mood.logDate].orEmpty().size
                val schCount = schedulesByDate[mood.logDate].orEmpty().size

                LedgerCard(contentPadding = PaddingValues(14.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(emoji, style = MaterialTheme.typography.headlineSmall)
                        Spacer(Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(label, style = MaterialTheme.typography.titleSmall)
                            if (mood.note.isNotBlank()) {
                                Text(
                                    text = mood.note,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            val slotName = MoodVisualPalette.slotLabel(
                                MoodVisualPalette.slotIndexForTime(mood.recordedAt)
                            )
                            Text(
                                text = "$slotName • ${formatDateTime(mood.recordedAt)}",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            if (routineCount > 0 || actCount > 0 || schCount > 0) {
                                Spacer(Modifier.height(6.dp))
                                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                    if (routineCount > 0) {
                                        StatusPill(
                                            text = "$routineCount rutinitas",
                                            textColor = MaterialTheme.colorScheme.primary,
                                            containerColor = MaterialTheme.colorScheme.primaryContainer
                                        )
                                    }
                                    if (actCount > 0) {
                                        StatusPill(
                                            text = "$actCount aktivitas",
                                            textColor = LocalSemanticColors.current.business,
                                            containerColor = LocalSemanticColors.current.businessContainer
                                        )
                                    }
                                    if (schCount > 0) {
                                        StatusPill(
                                            text = "$schCount jadwal",
                                            textColor = LocalSemanticColors.current.transfer,
                                            containerColor = LocalSemanticColors.current.transferContainer
                                        )
                                    }
                                }
                            }
                        }
                        IconButton(onClick = { onDeleteMood(mood.id) }) {
                            Icon(Icons.Outlined.DeleteOutline, contentDescription = "Hapus mood", modifier = Modifier.size(18.dp))
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ActivityLogTabContent(
    state: MainUiState,
    onDeleteActivity: (Long) -> Unit,
    onShareCard: (ShareableAppCard?) -> Unit
) {
    val totalMinutes = state.life.activities.filter { it.logDate == todayIsoDate() }.sumOf { it.durationMinutes }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 16.dp, bottom = 140.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            LedgerCard(containerColor = MaterialTheme.colorScheme.secondaryContainer) {
                Text("Total Durasi Hari Ini", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSecondaryContainer)
                Spacer(Modifier.height(4.dp))
                Text(
                    text = "$totalMinutes menit tercatat",
                    style = MaterialTheme.typography.headlineSmall,
                    color = MaterialTheme.colorScheme.onSecondaryContainer
                )
            }
        }
        item { SectionHeader(title = "Daftar Log Aktivitas") }
        if (state.life.activities.isEmpty()) {
            item {
                EmptyStateCard(
                    icon = Icons.Outlined.History,
                    title = "Belum ada aktivitas",
                    subtitle = "Tambahkan aktivitas harian lewat tombol + Quick Add."
                )
            }
        } else {
            items(state.life.activities, key = { "act_${it.id}" }) { item ->
                LedgerCard(contentPadding = PaddingValues(14.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(item.title, style = MaterialTheme.typography.titleSmall)
                            Spacer(Modifier.height(2.dp))
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                                StatusPill(
                                    text = item.category,
                                    textColor = MaterialTheme.colorScheme.primary,
                                    containerColor = MaterialTheme.colorScheme.primaryContainer
                                )
                                Text(
                                    text = "${item.durationMinutes} mnt",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            if (item.note.isNotBlank()) {
                                Spacer(Modifier.height(4.dp))
                                Text(
                                    text = item.note,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                        IconButton(
                            onClick = {
                                onShareCard(
                                    ShareableAppCard(
                                        category = SocialConstants.APP_CARD_ACTIVITY,
                                        title = item.title,
                                        subtitle = buildString {
                                            append(item.category)
                                            append(" • ")
                                            append(isoDateToShort(item.logDate))
                                            if (item.note.isNotBlank()) append("\n${item.note.take(100)}")
                                        },
                                        metricText = "${item.durationMinutes} menit"
                                    )
                                )
                            },
                            modifier = Modifier.testTag("activity_share_${item.id}")
                        ) {
                            Icon(Icons.Outlined.Share, contentDescription = "Bagikan aktivitas", modifier = Modifier.size(18.dp))
                        }
                        IconButton(onClick = { onDeleteActivity(item.id) }) {
                            Icon(Icons.Outlined.DeleteOutline, contentDescription = "Hapus aktivitas", modifier = Modifier.size(18.dp))
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ScheduleTabContent(
    state: MainUiState,
    onToggleSchedule: (Long, Boolean) -> Unit,
    onDeleteSchedule: (Long) -> Unit,
    onShareCard: (ShareableAppCard?) -> Unit
) {
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 16.dp, bottom = 140.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item { SectionHeader(title = "Semua Jadwal (${state.life.schedules.size})") }
        if (state.life.schedules.isEmpty()) {
            item {
                EmptyStateCard(
                    icon = Icons.Outlined.CalendarToday,
                    title = "Jadwal kosong",
                    subtitle = "Tambahkan pengingat atau agenda lewat tombol +."
                )
            }
        } else {
            items(state.life.schedules, key = { "sch_${it.id}" }) { sch ->
                LedgerCard(contentPadding = PaddingValues(horizontal = 8.dp, vertical = 10.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        IconButton(onClick = { onToggleSchedule(sch.id, !sch.isCompleted) }) {
                            Icon(
                                imageVector = if (sch.isCompleted) Icons.Outlined.CheckCircle else Icons.Outlined.RadioButtonUnchecked,
                                contentDescription = "Ubah status selesai",
                                tint = if (sch.isCompleted) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline
                            )
                        }
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = sch.title,
                                style = MaterialTheme.typography.titleSmall.copy(
                                    textDecoration = if (sch.isCompleted) TextDecoration.LineThrough else TextDecoration.None
                                ),
                                color = if (sch.isCompleted) MaterialTheme.colorScheme.onSurfaceVariant else MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = formatDateTime(sch.startTime),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            if (sch.description.isNotBlank()) {
                                Text(
                                    text = sch.description,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                        StatusPill(
                            text = sch.priority.label,
                            textColor = MaterialTheme.colorScheme.onSecondaryContainer,
                            containerColor = MaterialTheme.colorScheme.secondaryContainer
                        )
                        IconButton(
                            onClick = {
                                onShareCard(
                                    ShareableAppCard(
                                        category = SocialConstants.APP_CARD_ACTIVITY,
                                        title = sch.title,
                                        subtitle = buildString {
                                            append(formatDateTime(sch.startTime))
                                            if (sch.description.isNotBlank()) append("\n${sch.description.take(100)}")
                                        },
                                        metricText = if (sch.isCompleted) "Selesai" else "Terjadwal"
                                    )
                                )
                            },
                            modifier = Modifier.testTag("schedule_share_${sch.id}")
                        ) {
                            Icon(Icons.Outlined.Share, contentDescription = "Bagikan jadwal", modifier = Modifier.size(18.dp))
                        }
                        IconButton(onClick = { onDeleteSchedule(sch.id) }) {
                            Icon(Icons.Outlined.DeleteOutline, contentDescription = "Hapus jadwal", modifier = Modifier.size(18.dp))
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun HabitTabContent(
    state: MainUiState,
    completedTodayIds: Set<Long>,
    onToggleHabitForDate: (Long, String) -> Unit,
    onIncrementHabitProgress: (Long, String) -> Unit,
    onUpdateHabitTarget: (Long, String, String, String, Int) -> Unit,
    onToggleFreezeForDate: (Long, String) -> Unit,
    onOpenRewardShopDialog: () -> Unit,
    onSaveHabitAlarm: (HabitEntity, String, Boolean, String, Boolean, Boolean) -> Unit,
    onMarkVacationLeave: (String, String) -> Unit,
    onDeleteHabit: (Long) -> Unit,
    onShareCard: (ShareableAppCard?) -> Unit
) {
    val semantic = LocalSemanticColors.current
    var editingAlarmHabit by remember { mutableStateOf<HabitEntity?>(null) }
    var editingTargetHabit by remember { mutableStateOf<HabitEntity?>(null) }
    val today = todayIsoDate()
    val yesterday = shiftIsoDate(today, -1)
    val last7Dates = (6 downTo 0).map { shiftIsoDate(today, -it) }
    val currentMonthPrefix = today.take(7)
    val currentWeekDates = remember(today) {
        val cal = Calendar.getInstance()
        val dow = cal.get(Calendar.DAY_OF_WEEK)
        val offsetFromMonday = if (dow == Calendar.SUNDAY) 6 else dow - Calendar.MONDAY
        (0..6).map { shiftIsoDate(today, it - offsetFromMonday) }.toSet()
    }
    val activeHabitIds = remember(state.life.habits) { state.life.habits.map { it.id }.toSet() }
    val globalStreak = remember(state.life.habitLogs, activeHabitIds, today) {
        HabitStreakCalculator.computeGlobalStreak(
            logs = state.life.habitLogs,
            activeHabitIds = activeHabitIds,
            referenceDate = today
        ).currentStreak
    }
    val totalStreak = globalStreak
    val globalFreezes = state.gamification.profile.streakFreezes

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 16.dp, bottom = 140.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // Duolingo-style Streak & Global Freeze Summary Banner
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                LedgerCard(containerColor = semantic.businessContainer, modifier = Modifier.weight(1f)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            Icon(
                                Icons.Outlined.LocalFireDepartment,
                                contentDescription = null,
                                tint = semantic.business,
                                modifier = Modifier.size(22.dp)
                            )
                            Text("Total Streak", style = MaterialTheme.typography.labelMedium, color = semantic.business)
                        }
                        IconButton(
                            onClick = {
                                val doneCount = completedTodayIds.size
                                val totalHabits = state.life.habits.size
                                onShareCard(
                                    ShareableAppCard(
                                        category = SocialConstants.APP_CARD_HABIT,
                                        title = "Ringkasan Streak & Rutinitas",
                                        subtitle = "Selesai hari ini: $doneCount/$totalHabits rutinitas",
                                        metricText = "$totalStreak hari streak"
                                    )
                                )
                            },
                            modifier = Modifier.testTag("habit_share_streak_btn")
                        ) {
                            Icon(
                                Icons.Outlined.Share,
                                contentDescription = "Bagikan streak",
                                tint = semantic.business,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }
                    Spacer(Modifier.height(4.dp))
                    Text(
                        text = "$totalStreak hari",
                        style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.Bold),
                        color = MaterialTheme.colorScheme.onTertiaryContainer
                    )
                }
                LedgerCard(
                    onClick = { if (globalFreezes == 0) onOpenRewardShopDialog() },
                    containerColor = semantic.transferContainer,
                    modifier = Modifier.weight(1f).testTag("habit_global_freeze_card")
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        Icon(
                            Icons.Outlined.AcUnit,
                            contentDescription = null,
                            tint = semantic.transfer,
                            modifier = Modifier.size(20.dp)
                        )
                        Text("Streak Freeze", style = MaterialTheme.typography.labelMedium, color = semantic.transfer)
                    }
                    Spacer(Modifier.height(4.dp))
                    Text(
                        text = "$globalFreezes/${GamificationEngine.MAX_STREAK_FREEZES}",
                        style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.Bold),
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }
            }
        }

        // Bullet-journal monthly matrix grid
        item {
            RoutineMonthlyMatrixCard(
                habits = state.life.habits,
                logs = state.life.habitLogs
            )
        }

        item {
            HabitMoodInsightsCard(
                habits = state.life.habits,
                habitLogs = state.life.habitLogs,
                moods = state.life.moods,
                activities = state.life.activities,
                schedules = state.life.schedules,
                onShareCard = { card -> onShareCard(card) }
            )
        }

        // Monthly Calendar Heatmap
        item {
            HabitMonthlyHeatmapCard(
                habits = state.life.habits,
                logs = state.life.habitLogs,
                onToggleHabitForDate = onToggleHabitForDate,
                onToggleFreezeForDate = onToggleFreezeForDate,
                onMarkVacationLeave = onMarkVacationLeave,
                onOpenRewardShopDialog = onOpenRewardShopDialog
            )
        }

        item { SectionHeader(title = "Daftar Rutinitas (${state.life.habits.size})") }
        if (state.life.habits.isEmpty()) {
            item {
                EmptyStateCard(
                    icon = Icons.Outlined.Repeat,
                    title = "Belum ada rutinitas",
                    subtitle = "Mulai rutinitas kecil untuk membangun streak positif."
                )
            }
        } else {
            items(state.life.habits, key = { "hab_${it.id}" }) { habit ->
                val doneToday = habit.id in completedTodayIds
                val todayLog = state.life.habitLogs.firstOrNull { it.habitId == habit.id && it.logDate == today }
                val todayFrozen = todayLog?.isFrozen == true && !todayLog.completed
                val yesterdayLog = state.life.habitLogs.firstOrNull { it.habitId == habit.id && it.logDate == yesterday }
                val yesterdayMissed = yesterdayLog == null
                val yesterdayFrozen = yesterdayLog?.isFrozen == true && !yesterdayLog.completed
                val accent = IconColorCatalog.resolveColor(habit.colorHex)

                val period = HabitTargetPeriod.entries.firstOrNull { it.name == habit.targetPeriod }
                    ?: HabitTargetPeriod.DAILY
                val targetCount = habit.targetCount.coerceAtLeast(1)
                val habitLogs = state.life.habitLogs.filter { it.habitId == habit.id }
                val currentProgress = when (period) {
                    HabitTargetPeriod.DAILY -> habitLogs.firstOrNull { it.logDate == today }?.let(::effectiveHabitProgress) ?: 0
                    HabitTargetPeriod.WEEKLY -> habitLogs.filter { it.logDate in currentWeekDates }.sumOf(::effectiveHabitProgress)
                    HabitTargetPeriod.MONTHLY -> habitLogs.filter { it.logDate.startsWith(currentMonthPrefix) }.sumOf(::effectiveHabitProgress)
                }
                val targetReached = currentProgress >= targetCount

                LedgerCard(contentPadding = PaddingValues(14.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        IconCircleBadge(
                            icon = IconColorCatalog.resolveIcon(habit.iconName),
                            tint = accent,
                            containerColor = accent.copy(alpha = 0.14f)
                        )
                        Spacer(Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(habit.name, style = MaterialTheme.typography.titleSmall)
                            if (habit.description.isNotBlank()) {
                                Text(
                                    text = habit.description,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            Spacer(Modifier.height(4.dp))
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                StatusPill(
                                    text = "${period.label} • $currentProgress / $targetCount",
                                    textColor = if (targetReached) semantic.income else MaterialTheme.colorScheme.primary,
                                    containerColor = if (targetReached) semantic.incomeContainer else MaterialTheme.colorScheme.primaryContainer
                                )
                            }
                        }
                        IconButton(
                            onClick = { onIncrementHabitProgress(habit.id, today) },
                            enabled = !targetReached,
                            modifier = Modifier.testTag("habit_inc_${habit.id}")
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.Add,
                                contentDescription = if (targetReached) "Target tercapai" else "Tambah progres rutinitas",
                                tint = if (targetReached) MaterialTheme.colorScheme.outline.copy(alpha = 0.45f)
                                else MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(22.dp)
                            )
                        }
                        IconButton(
                            onClick = { onToggleHabitForDate(habit.id, today) },
                            modifier = Modifier.testTag("habit_toggle_${habit.id}")
                        ) {
                            Icon(
                                imageVector = if (doneToday) Icons.Outlined.CheckCircle else Icons.Outlined.RadioButtonUnchecked,
                                contentDescription = if (doneToday) "Batalkan selesai hari ini" else "Tandai selesai hari ini",
                                tint = if (doneToday) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline,
                                modifier = Modifier.size(28.dp)
                            )
                        }
                    }

                    if (targetCount > 1 || period != HabitTargetPeriod.DAILY) {
                        Spacer(Modifier.height(8.dp))
                        LinearProgressIndicator(
                            progress = { (currentProgress.toFloat() / targetCount.toFloat()).coerceIn(0f, 1f) },
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(6.dp)
                                .clip(RoundedCornerShape(3.dp)),
                            color = if (targetReached) semantic.income else MaterialTheme.colorScheme.primary,
                            trackColor = MaterialTheme.colorScheme.surfaceContainerHigh
                        )
                    }

                    Spacer(Modifier.height(10.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                            Surface(
                                shape = MaterialTheme.shapes.small,
                                color = if (habit.currentStreak > 0) semantic.businessContainer else MaterialTheme.colorScheme.surfaceContainerHigh
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    Icon(
                                        Icons.Outlined.LocalFireDepartment,
                                        contentDescription = null,
                                        tint = if (habit.currentStreak > 0) semantic.business else MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier.size(15.dp)
                                    )
                                    Text(
                                        text = "${habit.currentStreak} hari",
                                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                        color = if (habit.currentStreak > 0) semantic.business else MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                            StatusPill(
                                text = "Best ${habit.bestStreak}",
                                textColor = MaterialTheme.colorScheme.onSecondaryContainer,
                                containerColor = MaterialTheme.colorScheme.secondaryContainer
                            )
                        }
                        Row {
                            IconButton(
                                onClick = {
                                    onShareCard(
                                        ShareableAppCard(
                                            category = SocialConstants.APP_CARD_HABIT,
                                            title = habit.name,
                                            subtitle = "${period.label} • Best ${habit.bestStreak} hari",
                                            metricText = "${habit.currentStreak} hari streak"
                                        )
                                    )
                                },
                                modifier = Modifier.testTag("habit_share_${habit.id}")
                            ) {
                                Icon(Icons.Outlined.Share, contentDescription = "Bagikan rutinitas", modifier = Modifier.size(18.dp))
                            }
                            IconButton(
                                onClick = { editingTargetHabit = habit },
                                modifier = Modifier.testTag("habit_edit_${habit.id}")
                            ) {
                                Icon(Icons.Outlined.Edit, contentDescription = "Edit rutinitas", modifier = Modifier.size(18.dp))
                            }
                            IconButton(onClick = { onDeleteHabit(habit.id) }) {
                                Icon(Icons.Outlined.DeleteOutline, contentDescription = "Hapus rutinitas", modifier = Modifier.size(18.dp))
                            }
                        }
                    }

                    Spacer(Modifier.height(10.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        HabitWeekStrip(habitId = habit.id, logs = state.life.habitLogs, datesLast7 = last7Dates)
                        when {
                            todayFrozen -> {
                                OutlinedButton(
                                    onClick = { onToggleFreezeForDate(habit.id, today) },
                                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                                    modifier = Modifier.testTag("habit_unfreeze_today_${habit.id}")
                                ) {
                                    Icon(Icons.Outlined.AcUnit, contentDescription = null, tint = semantic.transfer, modifier = Modifier.size(14.dp))
                                    Spacer(Modifier.width(4.dp))
                                    Text("Batal Freeze", style = MaterialTheme.typography.labelSmall, color = semantic.transfer)
                                }
                            }
                            !doneToday && globalFreezes > 0 -> {
                                FilledTonalButton(
                                    onClick = { onToggleFreezeForDate(habit.id, today) },
                                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                                    modifier = Modifier.testTag("habit_use_freeze_${habit.id}")
                                ) {
                                    Icon(Icons.Outlined.AcUnit, contentDescription = null, tint = semantic.transfer, modifier = Modifier.size(14.dp))
                                    Spacer(Modifier.width(4.dp))
                                    Text("Gunakan Freeze", style = MaterialTheme.typography.labelSmall, color = semantic.transfer)
                                }
                            }
                            !doneToday && globalFreezes == 0 -> {
                                OutlinedButton(
                                    onClick = onOpenRewardShopDialog,
                                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                                    modifier = Modifier.testTag("habit_buy_freeze_${habit.id}")
                                ) {
                                    Icon(Icons.Outlined.AcUnit, contentDescription = null, tint = semantic.transfer, modifier = Modifier.size(14.dp))
                                    Spacer(Modifier.width(4.dp))
                                    Text("Beli Freeze", style = MaterialTheme.typography.labelSmall, color = semantic.transfer)
                                }
                            }
                        }
                    }

                    Spacer(Modifier.height(8.dp))
                    val repeatLabel = HabitAlarmScheduler.formatRepeatDaysLabel(habit.alarmRepeatDays)
                    Surface(
                        onClick = { editingAlarmHabit = habit },
                        shape = MaterialTheme.shapes.small,
                        color = if (habit.alarmEnabled) {
                            MaterialTheme.colorScheme.primaryContainer
                        } else {
                            MaterialTheme.colorScheme.surfaceContainerLow
                        },
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("habit_alarm_button_${habit.id}")
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 12.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                modifier = Modifier.weight(1f)
                            ) {
                                Icon(
                                    imageVector = if (habit.alarmEnabled) Icons.Outlined.NotificationsActive else Icons.Outlined.AlarmOff,
                                    contentDescription = "Pengaturan alarm rutinitas",
                                    tint = if (habit.alarmEnabled) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.size(18.dp)
                                )
                                Text(
                                    text = if (habit.alarmEnabled && !habit.reminderTime.isNullOrBlank()) {
                                        "Alarm ${habit.reminderTime} • $repeatLabel"
                                    } else {
                                        "Atur Alarm Rutinitas"
                                    },
                                    style = MaterialTheme.typography.labelLarge,
                                    color = if (habit.alarmEnabled) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            Text(
                                text = if (habit.alarmEnabled) "Aktif" else "Atur",
                                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                color = if (habit.alarmEnabled) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline
                            )
                        }
                    }

                    if (yesterdayMissed && globalFreezes > 0) {
                        Spacer(Modifier.height(6.dp))
                        FilledTonalButton(
                            onClick = { onToggleFreezeForDate(habit.id, yesterday) },
                            modifier = Modifier.fillMaxWidth().testTag("habit_protect_yesterday_${habit.id}")
                        ) {
                            Icon(Icons.Outlined.AcUnit, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Lindungi Kemarin dengan Streak Freeze (-1 stok)")
                        }
                    } else if (yesterdayFrozen) {
                        Spacer(Modifier.height(4.dp))
                        OutlinedButton(
                            onClick = { onToggleFreezeForDate(habit.id, yesterday) },
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Icon(Icons.Outlined.AcUnit, contentDescription = null, tint = semantic.transfer, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Kemarin Dilindungi Freeze (Ketuk untuk batal)")
                        }
                    }
                }
            }
        }
    }

    editingAlarmHabit?.let { habit ->
        HabitAlarmDialog(
            habit = habit,
            onSave = { timeHm, enabled, repeatDaysCsv, soundEnabled, vibrateEnabled ->
                onSaveHabitAlarm(habit, timeHm, enabled, repeatDaysCsv, soundEnabled, vibrateEnabled)
                editingAlarmHabit = null
            },
            onDismiss = { editingAlarmHabit = null }
        )
    }

    editingTargetHabit?.let { habit ->
        HabitEditDialog(
            habit = habit,
            onSave = { name, desc, period, count ->
                onUpdateHabitTarget(habit.id, name, desc, period, count)
                editingTargetHabit = null
            },
            onDismiss = { editingTargetHabit = null }
        )
    }
}

private fun effectiveHabitProgress(log: HabitLogEntity): Int = when {
    log.progressCount > 0 -> log.progressCount
    log.completed -> 1
    else -> 0
}
