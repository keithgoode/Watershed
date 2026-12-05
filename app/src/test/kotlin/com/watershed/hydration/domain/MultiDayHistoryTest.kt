package com.watershed.hydration.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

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
    fun `morning grace preserves active streak from yesterday when today is not yet met`() {
        val today = LocalDate.of(2026, 12, 3)
        val history = listOf(
            entry(today, oz = 8, consistency = 10, met = false),
            entry(today.minusDays(1), oz = 104, met = true),
            entry(today.minusDays(2), oz = 108, met = true),
            entry(today.minusDays(3), oz = 96, met = true),
        )

        val summary = WatershedEngine.evaluateMultiDayProgress(history, today.toString())
        assertEquals(3, summary.currentStreakDays)
        assertEquals(3, summary.longestStreakDays)
        assertEquals(3, summary.totalHydratedDays)
    }

    @Test
    fun `tracks 30, 60, and 90 day accomplishments accurately`() {
        val today = LocalDate.of(2026, 12, 3)
        val history = (0..64).map { offset ->
            val date = today.minusDays(offset.toLong())
            // 62 hydrated days total, with 3 missed days scattered in the middle
            val met = offset !in setOf(10, 25, 45)
            entry(date, oz = if (met) 100 else 32, consistency = if (met) 92 else 30, met = met)
        }

        val summary = WatershedEngine.evaluateMultiDayProgress(history, today.toString())
        assertEquals(62, summary.totalHydratedDays)
        assertEquals(10, summary.currentStreakDays) // offsets 0..9
        assertEquals(19, summary.longestStreakDays) // offsets 26..44 = 19 days, 46..64 = 19 days
        val byTier = summary.accomplishments.associateBy { it.tier }
        assertTrue(byTier.getValue(AccomplishmentTier.DAY_30).achieved)
        assertTrue(byTier.getValue(AccomplishmentTier.DAY_60).achieved)
        assertFalse(byTier.getValue(AccomplishmentTier.DAY_90).achieved)
        assertEquals(62, byTier.getValue(AccomplishmentTier.DAY_90).currentDays)
    }
}
