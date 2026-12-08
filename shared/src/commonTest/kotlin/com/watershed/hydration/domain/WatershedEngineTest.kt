package com.watershed.hydration.domain

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class WatershedEngineTest {

    private val defaultSettings = HydrationSettings()

    @Test
    fun defaultWorkdayGenerates27SlotsFor108Oz() {
        val slots = WatershedEngine.generateSlots(defaultSettings)
        assertEquals(27, slots.size)
        assertEquals(108, defaultSettings.dailyGoalOz)
        assertEquals("8:00 AM", slots.first().formattedTime())
        assertEquals("4:40 PM", slots.last().formattedTime())
    }

    @Test
    fun consecutiveMissedSipsEscalateAcrossFullWorkday() {
        val slots = WatershedEngine.generateSlots(defaultSettings).mapIndexed { idx, slot ->
            if (idx < 22) slot.copy(status = SlotStatus.MISSED) else slot
        }

        val state = WatershedEngine.evaluate(
            slots = slots,
            adHocDrinks = emptyList(),
            settings = defaultSettings,
            nowEpochMillis = 1_000_000L,
        )

        assertEquals(22, state.consecutiveMissed)
        assertEquals(DroughtSeverity.D4_EXCEPTIONAL, state.droughtSeverity)
        assertEquals(FireDangerRating.EXTREME, state.fireDangerRating)
        assertTrue(state.fireIntensity >= 0.8f, "Large wildfires should be active late in the day")
        assertTrue(state.desertification >= 0.75f, "Prolonged extreme drought should transition terrain toward desert")
        assertTrue(state.lakeLevel < 0.20f, "Lake should be severely depleted by end of day")
        assertEquals(FloodSeverity.NONE, state.floodSeverity)
    }

    @Test
    fun missingOneHourOnlyNudgesToD0AndMiddayHitsSevereDrought() {
        val oneHourSlots = WatershedEngine.generateSlots(defaultSettings).mapIndexed { idx, slot ->
            if (idx < 3) slot.copy(status = SlotStatus.MISSED) else slot
        }
        val oneHourState = WatershedEngine.evaluate(oneHourSlots, emptyList(), defaultSettings, 1_000_000L)
        assertEquals(DroughtSeverity.D0_ABNORMALLY_DRY, oneHourState.droughtSeverity)
        assertEquals(FireDangerRating.MODERATE, oneHourState.fireDangerRating)
        assertEquals(0f, oneHourState.fireIntensity, 0.01f)

        val severeSlots = WatershedEngine.generateSlots(defaultSettings).mapIndexed { idx, slot ->
            if (idx < 10) slot.copy(status = SlotStatus.MISSED) else slot
        }
        val severeState = WatershedEngine.evaluate(severeSlots, emptyList(), defaultSettings, 1_000_000L)
        assertEquals(DroughtSeverity.D2_SEVERE, severeState.droughtSeverity)
        assertEquals(FireDangerRating.VERY_HIGH, severeState.fireDangerRating)
        assertTrue(severeState.fireIntensity in 0.4f..0.7f, "Small fires should break out at severe drought")
    }

    @Test
    fun steadySipsAfterDroughtGraduallyReplenishLandscape() {
        val droughtSlots = WatershedEngine.generateSlots(defaultSettings).mapIndexed { idx, slot ->
            if (idx < 5) slot.copy(status = SlotStatus.MISSED) else slot
        }
        val droughtState = WatershedEngine.evaluate(droughtSlots, emptyList(), defaultSettings, 1_000_000L)

        val recoveringSlots = droughtSlots.mapIndexed { idx, slot ->
            if (idx in 5..9) slot.copy(status = SlotStatus.COMPLETED, loggedOz = 4) else slot
        }
        val recoveringState = WatershedEngine.evaluate(recoveringSlots, emptyList(), defaultSettings, 1_000_000L)

        assertTrue(recoveringState.hydrationHealth > droughtState.hydrationHealth, "Health should improve with consistent sips")
        assertTrue(recoveringState.lakeLevel > droughtState.lakeLevel, "Lake should refill")
        assertEquals(FloodSeverity.NONE, recoveringState.floodSeverity)
    }

    @Test
    fun consuming24OzAtOnceTriggersSevereFlashFloodAndDousesFires() {
        val now = 10_000_000L
        val slots = WatershedEngine.generateSlots(defaultSettings).mapIndexed { idx, slot ->
            if (idx < 9) slot.copy(status = SlotStatus.MISSED) else slot
        }
        val drinks = listOf(
            AdHocDrink("1", 24, now - 4 * 3_600_000L, WatershedEngine.calculateAdHocFloodImpact(24)),
            AdHocDrink("2", 24, now - 3 * 3_600_000L, WatershedEngine.calculateAdHocFloodImpact(24)),
            AdHocDrink("3", 24, now - 2 * 3_600_000L, WatershedEngine.calculateAdHocFloodImpact(24)),
            AdHocDrink("4", 12, now - 1 * 3_600_000L, WatershedEngine.calculateAdHocFloodImpact(12)),
            AdHocDrink("5", 24, now, WatershedEngine.calculateAdHocFloodImpact(24)),
        )

        val state = WatershedEngine.evaluate(slots, drinks, defaultSettings, now)

        assertEquals(108, state.totalOzToday)
        assertEquals(FloodSeverity.SEVERE, state.floodSeverity)
        assertEquals(FireDangerRating.LOW, state.fireDangerRating)
        assertEquals(0f, state.fireIntensity, 0.01f)
        assertTrue(state.lakeLevel > 0.95f, "Flood should overflow Lake Travis banks")
        assertTrue(state.consistencyScore < 50, "Consistency score should be penalized despite 108 oz total")
    }

    @Test
    fun backfillingPriorSipsRestoresHealthWithoutFlooding() {
        val slots = WatershedEngine.generateSlots(defaultSettings).mapIndexed { idx, slot ->
            if (idx < 4) slot.copy(status = SlotStatus.BACKFILLED, loggedOz = 4) else slot
        }

        val state = WatershedEngine.evaluate(slots, emptyList(), defaultSettings, 1_000_000L)

        assertEquals(16, state.totalOzToday)
        assertEquals(FloodSeverity.NONE, state.floodSeverity)
        assertEquals(DroughtSeverity.OPTIMAL, state.droughtSeverity)
        assertEquals(FireDangerRating.LOW, state.fireDangerRating)
    }
}
