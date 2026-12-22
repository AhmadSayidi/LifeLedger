package com.example.domain.usecase

import com.example.core.util.shiftIsoDate
import com.example.core.util.todayIsoDate

data class StreakResult(
    val currentStreak: Int,
    val bestStreak: Int
)

/**
 * Computes Duolingo-style daily streaks with Streak Freeze support.
 * - Completed days increment the streak by +1.
 * - Frozen days preserve (bridge) the streak so it never resets to 0 when a day is missed.
 */
object HabitStreakCalculator {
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
}
