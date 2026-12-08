package com.watershed.hydration.domain

import kotlinx.datetime.Clock
import kotlinx.datetime.DatePeriod
import kotlinx.datetime.LocalDate
import kotlinx.datetime.TimeZone
import kotlinx.datetime.minus
import kotlinx.datetime.plus
import kotlinx.datetime.toLocalDateTime
import kotlin.math.roundToInt

/**
 * Pure deterministic simulation engine that translates a user's 20-minute sip history
 * and ad-hoc drinks into NOAA Drought Monitor severity, Fire Danger rating, wildfire
 * intensity, prolonged-drought desertification, and flash-flood level.
 */
object WatershedEngine {

    const val REWARD_STREAK_TARGET = 5

    private const val BASELINE_HEALTH = 1.0f
    private const val RECOVERY_PER_SIP = 0.055f
    private const val STREAK_BONUS = 0.012f
    private const val BACKFILL_RECOVERY = 0.045f
    // Stretched across the full workday (~27 slots) so total devastation (D4) only occurs
    // near the end of the day (~19-20 consecutive missed sips / ~6.5-7 hours of neglect).
    private const val BASE_MISS_PENALTY = 0.036f
    private const val STREAK_MISS_STEP = 0.004f

    fun generateSlots(settings: HydrationSettings): List<ReminderSlot> {
        val count = settings.totalSlots.coerceAtLeast(1)
        return List(count) { index ->
            ReminderSlot(
                index = index,
                scheduledMinutesFromMidnight = settings.workdayStartMinutes + index * settings.intervalMinutes,
                status = SlotStatus.UPCOMING,
            )
        }
    }

    /**
     * Updates UPCOMING / DUE slots based on the current time of day.
     * Any slot whose 20-minute window has fully elapsed without action becomes MISSED.
     * The active slot right now becomes DUE.
     */
    fun synchronizeSlotsWithClock(
        slots: List<ReminderSlot>,
        currentMinutesFromMidnight: Int,
        intervalMinutes: Int,
    ): List<ReminderSlot> {
        return slots.map { slot ->
            when (slot.status) {
                SlotStatus.COMPLETED, SlotStatus.BACKFILLED, SlotStatus.MISSED -> slot
                SlotStatus.UPCOMING, SlotStatus.DUE -> {
                    val slotStart = slot.scheduledMinutesFromMidnight
                    val slotEnd = slotStart + intervalMinutes
                    when {
                        currentMinutesFromMidnight >= slotEnd -> slot.copy(status = SlotStatus.MISSED)
                        currentMinutesFromMidnight >= slotStart -> slot.copy(status = SlotStatus.DUE)
                        else -> slot.copy(status = SlotStatus.UPCOMING)
                    }
                }
            }
        }
    }

    /**
     * Calculates how much flash-flood surge an ad-hoc drink of [amountOz] produces.
     * Small drinks (<= 8 oz) are absorbed safely; 16 oz triggers a flood warning;
     * 24 oz+ in one sitting causes a severe flash flood.
     */
    fun calculateAdHocFloodImpact(
        amountOz: Int,
        floodThresholdOz: Int = 12,
    ): Float {
        if (amountOz <= 8) return 0f
        val safeCeiling = (floodThresholdOz - 4).coerceAtLeast(6).toFloat()
        val severeDelta = (24f - safeCeiling).coerceAtLeast(8f)
        val raw = (amountOz - safeCeiling) / severeDelta
        return raw.coerceIn(0f, 1f)
    }

    /**
     * Computes the full ecosystem state from today's slots and ad-hoc drinks at [nowEpochMillis].
     */
    fun evaluate(
        slots: List<ReminderSlot>,
        adHocDrinks: List<AdHocDrink>,
        settings: HydrationSettings,
        nowEpochMillis: Long,
    ): EcosystemState {
        var health = BASELINE_HEALTH
        var consecutiveMissed = 0
        var consecutiveCompleted = 0
        var extremeDroughtTicks = 0
        var totalMissed = 0
        var totalOnTime = 0
        var totalBackfilled = 0
        var slotOz = 0

        for (slot in slots) {
            when (slot.status) {
                SlotStatus.COMPLETED -> {
                    consecutiveMissed = 0
                    consecutiveCompleted += 1
                    totalOnTime += 1
                    slotOz += if (slot.loggedOz > 0) slot.loggedOz else settings.sipAmountOz
                    val bonus = ((consecutiveCompleted - 1).coerceAtMost(3)) * STREAK_BONUS
                    health = (health + RECOVERY_PER_SIP + bonus).coerceAtMost(1f)
                    if (health >= 0.34f) {
                        extremeDroughtTicks = (extremeDroughtTicks - 2).coerceAtLeast(0)
                    }
                }
                SlotStatus.BACKFILLED -> {
                    consecutiveMissed = 0
                    consecutiveCompleted += 1
                    totalBackfilled += 1
                    slotOz += if (slot.loggedOz > 0) slot.loggedOz else settings.sipAmountOz
                    health = (health + BACKFILL_RECOVERY).coerceAtMost(1f)
                    if (health >= 0.34f) {
                        extremeDroughtTicks = (extremeDroughtTicks - 2).coerceAtLeast(0)
                    }
                }
                SlotStatus.MISSED -> {
                    consecutiveCompleted = 0
                    consecutiveMissed += 1
                    totalMissed += 1
                    val penalty = BASE_MISS_PENALTY + ((consecutiveMissed - 1).coerceAtMost(5) * STREAK_MISS_STEP)
                    health = (health - penalty).coerceAtLeast(0f)
                    if (health < 0.34f) {
                        extremeDroughtTicks += 1
                    }
                }
                SlotStatus.DUE, SlotStatus.UPCOMING -> Unit
            }
        }

        // Process ad-hoc drinks: they partially replenish drought health (with diminishing
        // absorption efficiency for huge gulps) while spiking the flash-flood index.
        var adHocOz = 0
        var activeFlood = 0f
        var cumulativeFloodPenalty = 0f
        val twentyMinMillis = settings.intervalMinutes * 60_000L

        val sortedDrinks = adHocDrinks.sortedBy { it.timestampEpochMillis }
        for (i in sortedDrinks.indices) {
            val drink = sortedDrinks[i]
            adHocOz += drink.amountOz

            val effectiveAbsorbedOz = if (drink.amountOz <= 8) {
                drink.amountOz.toFloat()
            } else {
                8f + (drink.amountOz - 8f) * 0.35f
            }
            val droughtBoost = (effectiveAbsorbedOz / settings.sipAmountOz.coerceAtLeast(1)) * 0.045f
            health = (health + droughtBoost).coerceAtMost(1f)

            val burstOz = sortedDrinks
                .filter {
                    it.timestampEpochMillis <= drink.timestampEpochMillis &&
                        (drink.timestampEpochMillis - it.timestampEpochMillis) <= twentyMinMillis
                }
                .sumOf { it.amountOz }

            val burstFlood = calculateAdHocFloodImpact(burstOz, settings.floodThresholdOz)
            val impact = maxOf(drink.floodImpact, burstFlood)
            cumulativeFloodPenalty += impact

            val elapsedMillis = (nowEpochMillis - drink.timestampEpochMillis).coerceAtLeast(0L)
            val elapsedIntervals = elapsedMillis.toFloat() / twentyMinMillis.coerceAtLeast(1L)
            // Floodwaters & muddy sediment settle back to clear blue over ~60 simulated minutes
            val decayed = (impact - elapsedIntervals * 0.34f).coerceAtLeast(0f)
            activeFlood = (activeFlood + decayed).coerceAtMost(1f)
        }

        val drainFromSteadySips = (consecutiveCompleted * 0.04f).coerceAtMost(0.20f)
        val floodLevel = (activeFlood - drainFromSteadySips).coerceIn(0f, 1f)

        val droughtSeverity = classifyDrought(health)
        val floodSeverity = classifyFlood(floodLevel)

        // Fire Danger Rating rises once drought hits mild (D0/D1) and peaks at Extreme
        // when drought reaches D3/D4, unless suppressed by active flood rain.
        val fireDangerRating = classifyFireDanger(droughtSeverity, floodLevel)

        // Wildfires break out as fire danger rises unless doused by active severe flooding
        val fireIntensity = if (floodLevel >= 0.65f) {
            0f
        } else {
            when (fireDangerRating) {
                FireDangerRating.LOW, FireDangerRating.MODERATE -> 0f
                FireDangerRating.HIGH -> 0.22f
                FireDangerRating.VERY_HIGH -> 0.52f
                FireDangerRating.EXTREME -> if (droughtSeverity == DroughtSeverity.D4_EXCEPTIONAL) 1.0f else 0.82f
            }
        }

        // Prolonged extreme drought transitions the Hill Country into arid desert gradually
        // late in the workday (begins after 3+ ticks in Extreme/Exceptional drought).
        val desertification = if (health >= 0.34f || floodLevel >= 0.45f) {
            0f
        } else {
            ((extremeDroughtTicks - 2).coerceAtLeast(0) / 5f).coerceIn(0f, 1f)
        }

        // 24-hour Lake Level model:
        // Starts at 1.00 (100% full, zero exposed limestone) each day.
        // Scales across the full workday so Lake Travis recedes steadily instead of drying out early.
        val missedRainfallLoss = totalMissed * 0.042f
        val steadyRefill = (totalOnTime * 0.015f + totalBackfilled * 0.011f).coerceAtMost(missedRainfallLoss * 0.45f)
        val desertDryOut = desertification * 0.14f
        val floodSurge = floodLevel * (0.36f + (1f - health) * 0.25f)
        val baseWithSurge = 1.0f - missedRainfallLoss + steadyRefill - desertDryOut + floodSurge
        val severeFloodFloor = if (floodLevel >= 0.78f) 0.98f + (floodLevel - 0.78f) * 0.6f else 0f
        val lakeLevel = maxOf(baseWithSurge, severeFloodFloor).coerceIn(0.04f, 1.15f)

        val vegetationHealth = (health - floodLevel * 0.18f - desertification * 0.25f).coerceIn(0f, 1f)
        val wildlifeHealth = (health - floodLevel * 0.25f - fireIntensity * 0.15f - desertification * 0.30f).coerceIn(0f, 1f)

        val resolvedSlots = totalOnTime + totalBackfilled + totalMissed
        val consistencyScore = if (resolvedSlots == 0 && adHocDrinks.isEmpty()) {
            100
        } else {
            val baseRatio = if (resolvedSlots > 0) {
                (totalOnTime + totalBackfilled * 0.9f) / resolvedSlots.toFloat()
            } else {
                1f
            }
            val floodDeduction = (cumulativeFloodPenalty * 35f).coerceAtMost(60f)
            ((baseRatio * 100f) - floodDeduction).roundToInt().coerceIn(0, 100)
        }

        return EcosystemState(
            hydrationHealth = health,
            floodLevel = floodLevel,
            lakeLevel = lakeLevel,
            vegetationHealth = vegetationHealth,
            wildlifeHealth = wildlifeHealth,
            fireIntensity = fireIntensity,
            desertification = desertification,
            droughtSeverity = droughtSeverity,
            fireDangerRating = fireDangerRating,
            floodSeverity = floodSeverity,
            consecutiveMissed = consecutiveMissed,
            consecutiveCompleted = consecutiveCompleted,
            totalOzToday = slotOz + adHocOz,
            dailyGoalOz = settings.dailyGoalOz,
            consistencyScore = consistencyScore,
        )
    }

    fun classifyDrought(health: Float): DroughtSeverity = when {
        health >= 0.90f -> DroughtSeverity.OPTIMAL
        health >= 0.72f -> DroughtSeverity.D0_ABNORMALLY_DRY
        health >= 0.54f -> DroughtSeverity.D1_MODERATE
        health >= 0.36f -> DroughtSeverity.D2_SEVERE
        health >= 0.18f -> DroughtSeverity.D3_EXTREME
        else -> DroughtSeverity.D4_EXCEPTIONAL
    }

    fun classifyFireDanger(drought: DroughtSeverity, floodLevel: Float): FireDangerRating {
        // Only suppress fire danger during active severe flash flooding; otherwise stay
        // directly synchronized with the NOAA Drought Monitor rating.
        if (floodLevel >= 0.65f) return FireDangerRating.LOW
        return when (drought) {
            DroughtSeverity.OPTIMAL -> FireDangerRating.LOW
            DroughtSeverity.D0_ABNORMALLY_DRY -> FireDangerRating.MODERATE
            DroughtSeverity.D1_MODERATE -> FireDangerRating.HIGH
            DroughtSeverity.D2_SEVERE -> FireDangerRating.VERY_HIGH
            DroughtSeverity.D3_EXTREME, DroughtSeverity.D4_EXCEPTIONAL -> FireDangerRating.EXTREME
        }
    }

    fun classifyFlood(floodLevel: Float): FloodSeverity = when {
        floodLevel < 0.20f -> FloodSeverity.NONE
        floodLevel < 0.48f -> FloodSeverity.WATCH
        floodLevel < 0.78f -> FloodSeverity.WARNING
        else -> FloodSeverity.SEVERE
    }

    /**
     * Converts a day's raw slot + ad-hoc record into a compact, cloud-sync-ready DailyHistoryEntry.
     * A day counts as a "Hydrated Day" (goalMet = true) once the user reaches at least 80% of their
     * daily oz goal OR maintains >= 80% consistency across scheduled sips (with at least 1 sip logged).
     */
    fun summarizeDay(
        record: DailyHydrationRecord,
        settings: HydrationSettings,
        nowEpochMillis: Long = Clock.System.now().toEpochMilliseconds(),
    ): DailyHistoryEntry {
        val eco = evaluate(
            slots = record.slots,
            adHocDrinks = record.adHocDrinks,
            settings = settings,
            nowEpochMillis = nowEpochMillis,
        )
        val sipsCompleted = record.slots.count {
            it.status == SlotStatus.COMPLETED || it.status == SlotStatus.BACKFILLED
        }
        val goalOz = eco.dailyGoalOz.coerceAtLeast(1)
        val metByVolume = eco.totalOzToday >= (goalOz * 0.80f).roundToInt()
        val metByConsistency = sipsCompleted >= (record.slots.size * 0.5f).roundToInt().coerceAtLeast(1) &&
            eco.consistencyScore >= 80
        val goalMet = metByVolume || metByConsistency

        return DailyHistoryEntry(
            dateIso = record.dateIso,
            totalOz = eco.totalOzToday,
            dailyGoalOz = goalOz,
            sipsCompleted = sipsCompleted,
            sipsScheduled = record.slots.size,
            consistencyScore = eco.consistencyScore,
            endingDroughtCode = eco.droughtSeverity.code,
            goalMet = goalMet,
            updatedAtEpochMillis = nowEpochMillis,
        )
    }

    /**
     * Evaluates multi-day streaks, rolling 30-day averages, and 30/60/90-day accomplishments.
     */
    fun evaluateMultiDayProgress(
        history: List<DailyHistoryEntry>,
        todayIso: String = Clock.System.now().toLocalDateTime(TimeZone.currentSystemDefault()).date.toString(),
    ): MultiDaySummary {
        if (history.isEmpty()) return MultiDaySummary()

        val byDate = history.associateBy { it.dateIso }
        val sortedDesc = byDate.values.sortedByDescending { it.dateIso }
        val sortedAsc = sortedDesc.reversed()

        val totalHydratedDays = sortedAsc.count { it.goalMet }
        val totalOzAllTime = sortedAsc.sumOf { it.totalOz.toLong() }

        // Longest consecutive streak across all recorded history
        var longestStreak = 0
        var runningStreak = 0
        var prevDate: LocalDate? = null
        val oneDay = DatePeriod(days = 1)
        for (entry in sortedAsc) {
            val parsed = runCatching { LocalDate.parse(entry.dateIso) }.getOrNull() ?: continue
            if (entry.goalMet) {
                runningStreak = if (prevDate != null && prevDate.plus(oneDay) == parsed) {
                    runningStreak + 1
                } else {
                    1
                }
                if (runningStreak > longestStreak) longestStreak = runningStreak
                prevDate = parsed
            } else {
                runningStreak = 0
                prevDate = null
            }
        }

        // Current active streak (morning grace: if today isn't met yet, check starting from yesterday)
        val todayDate = runCatching { LocalDate.parse(todayIso) }
            .getOrElse { Clock.System.now().toLocalDateTime(TimeZone.currentSystemDefault()).date }
        var currentStreak = 0
        var cursor = if (byDate[todayIso]?.goalMet == true) todayDate else todayDate.minus(oneDay)
        while (true) {
            val entry = byDate[cursor.toString()]
            if (entry != null && entry.goalMet) {
                currentStreak++
                cursor = cursor.minus(oneDay)
            } else {
                break
            }
        }

        // Rolling 30-day window (today inclusive back 29 days)
        val cutoff30 = todayDate.minus(DatePeriod(days = 29))
        val last30Entries = sortedDesc.filter { entry ->
            val d = runCatching { LocalDate.parse(entry.dateIso) }.getOrNull()
            d != null && d >= cutoff30 && d <= todayDate
        }
        val rolling30Hydrated = last30Entries.count { it.goalMet }
        val rolling30AvgConsistency = if (last30Entries.isEmpty()) {
            0
        } else {
            last30Entries.map { it.consistencyScore }.average().roundToInt()
        }

        val accomplishments = AccomplishmentTier.entries.map { tier ->
            AccomplishmentProgress(
                tier = tier,
                currentDays = totalHydratedDays.coerceAtMost(tier.targetDays),
                targetDays = tier.targetDays,
                achieved = totalHydratedDays >= tier.targetDays,
            )
        }

        return MultiDaySummary(
            currentStreakDays = currentStreak,
            longestStreakDays = longestStreak,
            totalHydratedDays = totalHydratedDays,
            totalTrackedDays = sortedDesc.size,
            totalOzAllTime = totalOzAllTime,
            rolling30DayAvgConsistency = rolling30AvgConsistency,
            rolling30DayHydratedDays = rolling30Hydrated,
            accomplishments = accomplishments,
            recentHistory = sortedDesc,
        )
    }
}
