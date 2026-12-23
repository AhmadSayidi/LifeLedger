package com.example.core.util

import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

data class BillingCycleRange(
    val monthKey: String, // yyyy-MM label key for the cycle
    val startIso: String, // inclusive yyyy-MM-dd
    val endIso: String,   // inclusive yyyy-MM-dd
    val startDay: Int,
    val displayRange: String,
    val remainingDaysFromToday: Int
) {
    fun contains(isoDate: String): Boolean = isoDate in startIso..endIso
}

object BillingCycleHelper {
    private val isoFmt get() = SimpleDateFormat("yyyy-MM-dd", Locale.US)
    private val monthFmt get() = SimpleDateFormat("yyyy-MM", Locale.US)
    private val shortFmt get() = SimpleDateFormat("d MMM", Locale("in", "ID"))

    /**
     * Computes the billing cycle that contains [todayIso] given [startDay] (1..28).
     * When [startDay] == 1, matches standard calendar month 01..end-of-month.
     * When [startDay] > 1 (e.g. 25), cycle runs from day 25 to day 24 of next month.
     */
    fun currentCycle(
        todayIso: String = todayIsoDate(),
        startDay: Int = 1
    ): BillingCycleRange {
        val safeStart = startDay.coerceIn(1, 28)
        val todayDate = isoFmt.parse(todayIso) ?: Date()
        val cal = Calendar.getInstance().apply { time = todayDate }
        val dayOfMonth = cal.get(Calendar.DAY_OF_MONTH)

        val startCal = Calendar.getInstance().apply {
            time = todayDate
            set(Calendar.DAY_OF_MONTH, safeStart)
            if (safeStart > 1 && dayOfMonth < safeStart) {
                add(Calendar.MONTH, -1)
            }
        }
        val endCal = (startCal.clone() as Calendar).apply {
            if (safeStart == 1) {
                set(Calendar.DAY_OF_MONTH, getActualMaximum(Calendar.DAY_OF_MONTH))
            } else {
                add(Calendar.MONTH, 1)
                add(Calendar.DAY_OF_MONTH, -1)
            }
        }

        val startIso = isoFmt.format(startCal.time)
        val endIso = isoFmt.format(endCal.time)
        val labelMonthKey = if (safeStart == 1) monthFmt.format(startCal.time) else monthFmt.format(endCal.time)
        val display = if (safeStart == 1) {
            SimpleDateFormat("MMMM yyyy", Locale("in", "ID")).format(startCal.time)
        } else {
            "${shortFmt.format(startCal.time)} – ${shortFmt.format(endCal.time)}"
        }

        val diffMillis = zeroOutTime(endCal).timeInMillis - zeroOutTime(cal).timeInMillis
        val remaining = ((diffMillis / 86_400_000L).toInt() + 1).coerceAtLeast(1)

        return BillingCycleRange(
            monthKey = labelMonthKey,
            startIso = startIso,
            endIso = endIso,
            startDay = safeStart,
            displayRange = display,
            remainingDaysFromToday = remaining
        )
    }

    /**
     * Computes the billing cycle associated with [monthKey] (yyyy-MM).
     * When [startDay] == 1, runs 01..end-of-month of [monthKey].
     * When [startDay] > 1, runs from [startDay] of previous month to ([startDay]-1) of [monthKey].
     */
    fun cycleForMonthKey(monthKey: String, startDay: Int = 1): BillingCycleRange {
        val safeStart = startDay.coerceIn(1, 28)
        val baseDate = monthFmt.parse(monthKey) ?: Date()
        val startCal = Calendar.getInstance().apply {
            time = baseDate
            if (safeStart == 1) {
                set(Calendar.DAY_OF_MONTH, 1)
            } else {
                add(Calendar.MONTH, -1)
                set(Calendar.DAY_OF_MONTH, safeStart)
            }
        }
        val endCal = (startCal.clone() as Calendar).apply {
            if (safeStart == 1) {
                set(Calendar.DAY_OF_MONTH, getActualMaximum(Calendar.DAY_OF_MONTH))
            } else {
                add(Calendar.MONTH, 1)
                add(Calendar.DAY_OF_MONTH, -1)
            }
        }
        val startIso = isoFmt.format(startCal.time)
        val endIso = isoFmt.format(endCal.time)
        val display = if (safeStart == 1) {
            SimpleDateFormat("MMMM yyyy", Locale("in", "ID")).format(startCal.time)
        } else {
            "${shortFmt.format(startCal.time)} – ${shortFmt.format(endCal.time)}"
        }

        val todayCal = zeroOutTime(Calendar.getInstance())
        val diffMillis = zeroOutTime(endCal).timeInMillis - todayCal.timeInMillis
        val remaining = ((diffMillis / 86_400_000L).toInt() + 1).coerceAtLeast(1)

        return BillingCycleRange(
            monthKey = monthKey,
            startIso = startIso,
            endIso = endIso,
            startDay = safeStart,
            displayRange = display,
            remainingDaysFromToday = remaining
        )
    }

    private fun zeroOutTime(cal: Calendar): Calendar = (cal.clone() as Calendar).apply {
        set(Calendar.HOUR_OF_DAY, 0)
        set(Calendar.MINUTE, 0)
        set(Calendar.SECOND, 0)
        set(Calendar.MILLISECOND, 0)
    }
}
