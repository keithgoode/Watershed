package com.watershed.hydration.domain

import kotlinx.datetime.DatePeriod
import kotlinx.datetime.LocalDate
import kotlinx.datetime.minus
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class MultiDayHistoryTest {

    private fun entry(date: LocalDate, oz: Int, goal: Int = 108, consistency: Int = 90, met: Boolean = true) =
        DailyHistoryEntry(
            dateIso = date.toString(),
            totalOz = oz,
            dailyGoalOz = goal,
            sipsCompleted = 24,
            sipsScheduled = 27,
            consistencyScore = consistency,
            endingDroughtCode = if (met) "None" else "D2",
            goalMet = met,
        )

    @Test
    fun morningGracePreservesActiveStreakFromYesterdayWhenTodayNotYetMet() {
        val today = LocalDate(2026, 12, 3)
        val history = listOf(
            entry(today, oz = 8, consistency = 10, met = false),
            entry(today.minus(DatePeriod(days = 1)), oz = 104, met = true),
            entry(today.minus(DatePeriod(days = 2)), oz = 108, met = true),
            entry(today.minus(DatePeriod(days = 3)), oz = 96, met = true),
        )

        val summary = WatershedEngine.evaluateMultiDayProgress(history, today.toString())
        assertEquals(3, summary.currentStreakDays)
        assertEquals(3, summary.longestStreakDays)
        assertEquals(3, summary.totalHydratedDays)
    }

    @Test
    fun tracks30_60_and90DayAccomplishmentsAccurately() {
        val today = LocalDate(2026, 12, 3)
        val history = (0..64).map { offset ->
            val date = today.minus(DatePeriod(days = offset))
            val met = offset !in setOf(10, 25, 45)
            entry(date, oz = if (met) 100 else 32, consistency = if (met) 92 else 30, met = met)
        }

        val summary = WatershedEngine.evaluateMultiDayProgress(history, today.toString())
        assertEquals(62, summary.totalHydratedDays)
        assertEquals(10, summary.currentStreakDays)
        assertEquals(19, summary.longestStreakDays)
        val byTier = summary.accomplishments.associateBy { it.tier }
        assertTrue(byTier.getValue(AccomplishmentTier.DAY_30).achieved)
        assertTrue(byTier.getValue(AccomplishmentTier.DAY_60).achieved)
        assertFalse(byTier.getValue(AccomplishmentTier.DAY_90).achieved)
        assertEquals(62, byTier.getValue(AccomplishmentTier.DAY_90).currentDays)
    }
}
