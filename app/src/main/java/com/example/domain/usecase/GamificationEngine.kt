package com.example.domain.usecase

import com.example.core.model.AccentPalette
import com.example.core.model.TransactionType
import com.example.core.util.shiftIsoDate
import com.example.core.util.toIsoDate
import com.example.core.util.todayIsoDate
import com.example.data.local.entity.CategoryBudgetEntity
import com.example.data.local.entity.GamificationEventEntity
import com.example.data.local.entity.GamificationProfileEntity
import com.example.data.local.entity.HabitEntity
import com.example.data.local.entity.HabitLogEntity
import com.example.data.local.entity.JournalEntryEntity
import com.example.data.local.entity.MoodLogEntity
import com.example.data.local.entity.PulsaTransactionEntity
import com.example.data.local.entity.TransactionEntity
import java.util.Calendar

data class LevelProgress(
    val level: Int,
    val title: String,
    val xpInCurrentLevel: Long,
    val xpRequiredForNextLevel: Long,
    val progressFraction: Float
)

data class MissionItem(
    val id: String,
    val title: String,
    val subtitle: String,
    val current: Int,
    val target: Int,
    val xpReward: Int,
    val coinReward: Int,
    val isWeekly: Boolean = false
) {
    val isCompleted: Boolean get() = current >= target
    val progressFraction: Float get() = if (target <= 0) 1f else (current.toFloat() / target).coerceIn(0f, 1f)
}

enum class BadgeTier(val label: String, val colorHex: Long) {
    LOCKED("Terkunci", 0xFF7D827E),
    BRONZE("Perunggu", 0xFF9C6644),
    SILVER("Perak", 0xFF7C8A96),
    GOLD("Emas", 0xFFB07D2B),
    DIAMOND("Berlian", 0xFF2882A4)
}

data class BadgeProgress(
    val id: String,
    val title: String,
    val description: String,
    val currentValue: Int,
    val thresholds: List<Int>, // [bronze, silver, gold, diamond]
    val unitLabel: String
) {
    val tier: BadgeTier
        get() = when {
            thresholds.size >= 4 && currentValue >= thresholds[3] -> BadgeTier.DIAMOND
            thresholds.size >= 3 && currentValue >= thresholds[2] -> BadgeTier.GOLD
            thresholds.size >= 2 && currentValue >= thresholds[1] -> BadgeTier.SILVER
            thresholds.isNotEmpty() && currentValue >= thresholds[0] -> BadgeTier.BRONZE
            else -> BadgeTier.LOCKED
        }

    val nextTarget: Int?
        get() = thresholds.firstOrNull { currentValue < it }

    val progressFraction: Float
        get() {
            val target = nextTarget ?: return 1f
            return if (target <= 0) 1f else (currentValue.toFloat() / target).coerceIn(0f, 1f)
        }
}

data class PersonalBestSummary(
    val xpThisWeek: Long,
    val xpLastWeek: Long,
    val xpThisMonth: Long,
    val bestMonthlyXp: Long,
    val bestMonthlyKey: String
) {
    val weeklyDelta: Long get() = xpThisWeek - xpLastWeek
}

data class RewardShopItem(
    val id: String,
    val title: String,
    val description: String,
    val costCoins: Long,
    val category: String, // "CONSUMABLE", "THEME", "FRAME"
    val accentPalette: AccentPalette? = null
)

object GamificationEngine {
    const val MAX_STREAK_FREEZES = 3
    const val FREEZE_COST_COINS = 100L
    const val CHESTS_FOR_FREE_FREEZE = 5

    // Anti-spam daily limits
    const val EVENT_TX_CREATE = "TX_CREATE"
    const val EVENT_HABIT_DONE = "HABIT_DONE"
    const val EVENT_JOURNAL_MOOD = "JOURNAL_MOOD"
    const val EVENT_DEBT_PAID = "DEBT_PAID"
    const val EVENT_PULSA_SALE = "PULSA_SALE"
    const val EVENT_DAILY_CHEST = "DAILY_CHEST"

    const val MAX_TX_REWARDS_PER_DAY = 5
    const val MAX_HABIT_REWARDS_PER_DAY = 10
    const val MAX_DEBT_REWARDS_PER_DAY = 5
    const val MAX_PULSA_REWARDS_PER_DAY = 5

    val shopItems: List<RewardShopItem> = listOf(
        RewardShopItem(
            id = "streak_freeze",
            title = "Streak Freeze",
            description = "Menyelamatkan streak secara otomatis saat lupa mencatat 1 hari (maks. stok 3).",
            costCoins = FREEZE_COST_COINS,
            category = "CONSUMABLE"
        ),
        RewardShopItem(
            id = "theme_amethyst",
            title = "Tema Aksen Ametis",
            description = "Ubah warna aksen aplikasi menjadi ungu Ametis yang elegan (offline).",
            costCoins = 120L,
            category = "THEME",
            accentPalette = AccentPalette.AMETHYST
        ),
        RewardShopItem(
            id = "theme_gold",
            title = "Tema Aksen Emas",
            description = "Ubah warna aksen aplikasi menjadi emas hangat yang eksklusif.",
            costCoins = 180L,
            category = "THEME",
            accentPalette = AccentPalette.GOLD
        ),
        RewardShopItem(
            id = "frame_emerald",
            title = "Bingkai Zamrud",
            description = "Bingkai profil bernuansa hijau zamrud di kartu Gamifikasi.",
            costCoins = 80L,
            category = "FRAME"
        ),
        RewardShopItem(
            id = "frame_amethyst",
            title = "Bingkai Ametis",
            description = "Bingkai profil berkilau ungu Ametis untuk pejuang konsisten.",
            costCoins = 110L,
            category = "FRAME"
        ),
        RewardShopItem(
            id = "frame_gold",
            title = "Bingkai Mahkota Emas",
            description = "Bingkai prestisius berlapis emas khusus pencatat legendaris.",
            costCoins = 200L,
            category = "FRAME"
        )
    )

    fun computeLevelProgress(totalXp: Long): LevelProgress {
        val safeXp = totalXp.coerceAtLeast(0L)
        var level = 1
        var remaining = safeXp
        while (true) {
            val needed = 100L + (level - 1) * 50L
            if (remaining < needed) {
                val title = when {
                    level >= 20 -> "Legenda Konsistensi"
                    level >= 15 -> "Master LifeLedger"
                    level >= 10 -> "Ahli Finansial & Habit"
                    level >= 6 -> "Pencatat Disiplin"
                    level >= 3 -> "Penjelajah Rutin"
                    else -> "Pemula Semangat"
                }
                return LevelProgress(
                    level = level,
                    title = title,
                    xpInCurrentLevel = remaining,
                    xpRequiredForNextLevel = needed,
                    progressFraction = (remaining.toFloat() / needed.toFloat()).coerceIn(0f, 1f)
                )
            }
            remaining -= needed
            level++
        }
    }

    fun parseUnlockedCosmetics(csv: String): Set<String> =
        csv.split(",").map { it.trim() }.filter { it.isNotEmpty() }.toSet() + "frame_default"

    fun computeDailyMissions(
        today: String = todayIsoDate(),
        transactions: List<TransactionEntity>,
        habits: List<HabitEntity>,
        habitLogs: List<HabitLogEntity>,
        journals: List<JournalEntryEntity>,
        moods: List<MoodLogEntity>,
        pulsaTransactions: List<PulsaTransactionEntity>,
        modulePulsaEnabled: Boolean,
        journalLocked: Boolean
    ): List<MissionItem> {
        val txToday = transactions.count { toIsoDate(it.occurredAt) == today }
        val habitsDoneToday = habitLogs.count { it.logDate == today && it.completed }
        val hasJournalToday = journals.any { it.entryDate == today }
        val hasMoodToday = moods.any { it.logDate == today }
        val pulsaToday = pulsaTransactions.count {
            toIsoDate(it.transactionDate) == today && it.status.equals("Sukses", ignoreCase = true)
        }

        val mission1 = MissionItem(
            id = "daily_tx",
            title = "Catat minimal 1 transaksi",
            subtitle = "Pemasukan, pengeluaran, atau transfer hari ini",
            current = txToday.coerceAtMost(1),
            target = 1,
            xpReward = 10,
            coinReward = 5
        )

        val habitTarget = when {
            habits.size >= 2 -> 2
            habits.size == 1 -> 1
            else -> 1
        }
        val mission2 = if (habits.isNotEmpty()) {
            MissionItem(
                id = "daily_habit",
                title = "Selesaikan $habitTarget kebiasaan",
                subtitle = "Centang kebiasaan harianmu hari ini",
                current = habitsDoneToday.coerceAtMost(habitTarget),
                target = habitTarget,
                xpReward = 15,
                coinReward = 5
            )
        } else if (modulePulsaEnabled) {
            MissionItem(
                id = "daily_pulsa",
                title = "Catat 1 transaksi pulsa sukses",
                subtitle = "Bisnis pulsa aktif hari ini",
                current = pulsaToday.coerceAtMost(1),
                target = 1,
                xpReward = 15,
                coinReward = 10
            )
        } else {
            MissionItem(
                id = "daily_tx_extra",
                title = "Catat 2 transaksi hari ini",
                subtitle = "Jaga kerapian catatan keuanganmu",
                current = txToday.coerceAtMost(2),
                target = 2,
                xpReward = 15,
                coinReward = 8
            )
        }

        val mission3 = if (!journalLocked) {
            val done = (if (hasJournalToday) 1 else 0) + (if (hasMoodToday) 1 else 0)
            MissionItem(
                id = "daily_journal_mood",
                title = "Isi jurnal & mood hari ini",
                subtitle = "Refleksi singkat + pilih suasana hati",
                current = done,
                target = 2,
                xpReward = 20,
                coinReward = 10
            )
        } else {
            MissionItem(
                id = "daily_mood_only",
                title = "Catat mood hari ini",
                subtitle = "Pantau perasaan harianmu",
                current = if (hasMoodToday) 1 else 0,
                target = 1,
                xpReward = 15,
                coinReward = 8
            )
        }

        return listOf(mission1, mission2, mission3)
    }

    fun computeWeeklyMissions(
        today: String = todayIsoDate(),
        profile: GamificationProfileEntity,
        events: List<GamificationEventEntity>,
        pulsaTransactions: List<PulsaTransactionEntity>,
        modulePulsaEnabled: Boolean
    ): List<MissionItem> {
        val last7Dates = (0..6).map { shiftIsoDate(today, -it) }.toSet()
        val activeDays = events.filter { it.eventDate in last7Dates }.map { it.eventDate }.toSet().size

        val list = mutableListOf(
            MissionItem(
                id = "weekly_streak_7",
                title = "Pertahankan streak 7 hari",
                subtitle = "Tetap konsisten membuka & mencatat tiap hari",
                current = profile.currentAppStreak.coerceAtMost(7),
                target = 7,
                xpReward = 50,
                coinReward = 25,
                isWeekly = true
            ),
            MissionItem(
                id = "weekly_active_5",
                title = "Aktif mencatat 5 hari minggu ini",
                subtitle = "Ada aktivitas XP tercatat pada 5 hari berbeda",
                current = activeDays.coerceAtMost(5),
                target = 5,
                xpReward = 40,
                coinReward = 20,
                isWeekly = true
            )
        )

        if (modulePulsaEnabled) {
            val pulsaWeek = pulsaTransactions.count {
                toIsoDate(it.transactionDate) in last7Dates && it.status.equals("Sukses", ignoreCase = true)
            }
            list.add(
                MissionItem(
                    id = "weekly_pulsa_3",
                    title = "Catat 3 penjualan pulsa sukses",
                    subtitle = "Khusus modul Bisnis Pulsa yang aktif",
                    current = pulsaWeek.coerceAtMost(3),
                    target = 3,
                    xpReward = 35,
                    coinReward = 20,
                    isWeekly = true
                )
            )
        }
        return list
    }

    fun computeBadges(
        profile: GamificationProfileEntity,
        transactions: List<TransactionEntity>,
        habits: List<HabitEntity>,
        journals: List<JournalEntryEntity>,
        budgets: List<CategoryBudgetEntity>,
        today: String = todayIsoDate()
    ): List<BadgeProgress> {
        val txCount = transactions.size
        val longestStreak = maxOf(
            profile.bestAppStreak,
            habits.maxOfOrNull { it.bestStreak } ?: 0
        )
        val journalCount = journals.size
        val frugalDays = computeFrugalDays(transactions, budgets, today)

        return listOf(
            BadgeProgress(
                id = "badge_recorder",
                title = "Juru Catat",
                description = "Total transaksi keuangan yang tercatat rapi.",
                currentValue = txCount,
                thresholds = listOf(10, 50, 200, 1000),
                unitLabel = "transaksi"
            ),
            BadgeProgress(
                id = "badge_habit",
                title = "Pejuang Kebiasaan",
                description = "Streak terpanjang dari kebiasaan atau aktivitas harian.",
                currentValue = longestStreak,
                thresholds = listOf(7, 30, 100, 365),
                unitLabel = "hari"
            ),
            BadgeProgress(
                id = "badge_writer",
                title = "Penulis Rutin",
                description = "Total entri jurnal refleksi harian.",
                currentValue = journalCount,
                thresholds = listOf(5, 20, 60, 150),
                unitLabel = "entri"
            ),
            BadgeProgress(
                id = "badge_frugal",
                title = "Si Paling Hemat",
                description = "Hari dengan pengeluaran harian di bawah batas anggaran.",
                currentValue = frugalDays,
                thresholds = listOf(7, 14, 30, 90),
                unitLabel = "hari"
            )
        )
    }

    private fun computeFrugalDays(
        transactions: List<TransactionEntity>,
        budgets: List<CategoryBudgetEntity>,
        today: String
    ): Int {
        val expensesByDate = transactions
            .filter { it.type == TransactionType.PENGELUARAN }
            .groupBy { toIsoDate(it.occurredAt) }
            .mapValues { (_, list) -> list.sumOf { it.amount } }
        if (expensesByDate.isEmpty()) return 0

        val currentMonthKey = today.take(7)
        val monthlyBudget = budgets
            .filter { it.monthKey == currentMonthKey }
            .sumOf { it.limitAmount }
        val dailyLimit = if (monthlyBudget > 0L) {
            (monthlyBudget / 30L).coerceAtLeast(1L)
        } else {
            // Sensible default daily target when user hasn't configured category budgets yet
            150_000L
        }
        return expensesByDate.count { (_, spent) -> spent in 1L..dailyLimit }
    }

    fun computePersonalBest(
        profile: GamificationProfileEntity,
        events: List<GamificationEventEntity>,
        today: String = todayIsoDate()
    ): PersonalBestSummary {
        val cal = Calendar.getInstance()
        val dayOfWeek = cal.get(Calendar.DAY_OF_WEEK) // 1=Sun, 2=Mon...
        val daysSinceMonday = if (dayOfWeek == Calendar.SUNDAY) 6 else dayOfWeek - Calendar.MONDAY
        val thisWeekDates = (0..daysSinceMonday).map { shiftIsoDate(today, -it) }.toSet()
        val lastWeekStartOffset = daysSinceMonday + 7
        val lastWeekDates = (daysSinceMonday + 1..lastWeekStartOffset).map { shiftIsoDate(today, -it) }.toSet()

        val xpThisWeek = events.filter { it.eventDate in thisWeekDates }.sumOf { it.xpAwarded.toLong() }
        val xpLastWeek = events.filter { it.eventDate in lastWeekDates }.sumOf { it.xpAwarded.toLong() }
        val monthPrefix = today.take(7)
        val xpThisMonth = events.filter { it.eventDate.startsWith(monthPrefix) }.sumOf { it.xpAwarded.toLong() }

        val bestMonthly = maxOf(profile.bestMonthlyXp, xpThisMonth)
        val bestKey = if (xpThisMonth >= profile.bestMonthlyXp && xpThisMonth > 0L) monthPrefix else profile.bestMonthlyKey.ifBlank { monthPrefix }

        return PersonalBestSummary(
            xpThisWeek = xpThisWeek,
            xpLastWeek = xpLastWeek,
            xpThisMonth = xpThisMonth,
            bestMonthlyXp = bestMonthly,
            bestMonthlyKey = bestKey
        )
    }
}
