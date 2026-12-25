package com.example.domain.usecase

import com.example.core.util.shiftIsoDate
import com.example.core.util.todayIsoDate
import com.example.data.local.entity.HabitLogEntity

data class StreakResult(
    val currentStreak: Int,
    val bestStreak: Int
)

/**
 * Computes Duolingo-style daily streaks with Streak Freeze & Leave support.
 * - Completed days increment the streak by +1 (max +1 per unique calendar day).
 * - Frozen/Leave days (Libur, Sakit, Cuti, Freeze) preserve (bridge) the streak so it never resets.
 */
object HabitStreakCalculator {
    const val MAX_MONTHLY_LEAVE_DAYS = 4

    fun compute(
        completedDates: Set<String>,
        frozenDates: Set<String> = emptySet(),
        referenceDate: String = todayIsoDate()
    ): StreakResult {
        val protectedDates = completedDates + frozenDates
        if (protectedDates.isEmpty()) return StreakResult(0, 0)

        var cursor = if (protectedDates.contains(referenceDate)) {
            referenceDate
        } else {
            val yesterday = shiftIsoDate(referenceDate, -1)
            if (protectedDates.contains(yesterday)) yesterday else ""
        }

        var current = 0
        while (cursor.isNotEmpty() && protectedDates.contains(cursor)) {
            if (completedDates.contains(cursor)) {
                current++
            }
            cursor = shiftIsoDate(cursor, -1)
        }

        val sorted = protectedDates.sorted()
        var best = 0
        var run = 0
        var prev: String? = null
        for (date in sorted) {
            if (prev != null && shiftIsoDate(prev, 1) == date) {
                if (completedDates.contains(date)) run++
            } else {
                run = if (completedDates.contains(date)) 1 else 0
            }
            if (run > best) best = run
            prev = date
        }

        return StreakResult(currentStreak = current, bestStreak = best.coerceAtLeast(current))
    }

    /**
     * Global Total Streak across all active habits:
     * Counts unique consecutive qualifying days (max +1 per day, NOT per completed habit).
     * Days where at least one active habit is completed add +1; days with active Freeze/Libur/Sakit/Cuti preserve the streak.
     */
    fun computeGlobalStreak(
        logs: List<HabitLogEntity>,
        activeHabitIds: Set<Long>,
        referenceDate: String = todayIsoDate()
    ): StreakResult {
        if (activeHabitIds.isEmpty() || logs.isEmpty()) return StreakResult(0, 0)
        val activeLogs = logs.filter { it.habitId in activeHabitIds }
        val completedDates = activeLogs
            .filter { it.completed }
            .map { it.logDate }
            .toSet()
        val frozenOnlyDates = activeLogs
            .filter { it.isFrozen && !it.completed }
            .map { it.logDate }
            .toSet() - completedDates
        return compute(
            completedDates = completedDates,
            frozenDates = frozenOnlyDates,
            referenceDate = referenceDate
        )
    }

    /**
     * Counts unique calendar days in the given month (YYYY-MM) marked with Libur / Sakit / Cuti.
     */
    fun countMonthlyLeaveDates(
        logs: List<HabitLogEntity>,
        monthPrefix: String
    ): Int {
        if (monthPrefix.length < 7) return 0
        val prefix = monthPrefix.take(7)
        return logs
            .asSequence()
            .filter {
                it.logDate.startsWith(prefix) &&
                    it.isFrozen &&
                    !it.completed &&
                    it.freezeReason.isNotBlank()
            }
            .map { it.logDate }
            .distinct()
            .count()
    }
}
