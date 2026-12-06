package com.watershed.hydration.data

import android.content.Context
import android.content.SharedPreferences
import com.watershed.hydration.domain.AdHocDrink
import com.watershed.hydration.domain.DailyHistoryEntry
import com.watershed.hydration.domain.DailyHydrationRecord
import com.watershed.hydration.domain.DebugClock
import com.watershed.hydration.domain.HydrationSettings
import com.watershed.hydration.domain.ReminderSlot
import com.watershed.hydration.domain.SlotStatus
import com.watershed.hydration.domain.UnlockableCreature
import com.watershed.hydration.domain.WatershedEngine
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import java.time.LocalDate
import java.time.LocalTime
import java.util.UUID
import kotlin.math.roundToInt

data class TimelySipOutcome(
    val record: DailyHydrationRecord,
    val settings: HydrationSettings,
    val shouldOfferReward: Boolean,
    val partyBargeCelebration: Boolean,
)

class HydrationRepository(context: Context) {

    private val prefs: SharedPreferences =
        context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    private val json = Json {
        ignoreUnknownKeys = true
        encodeDefaults = true
    }

    fun loadSettings(): HydrationSettings {
        val raw = prefs.getString(KEY_SETTINGS, null) ?: return HydrationSettings()
        return runCatching { json.decodeFromString<HydrationSettings>(raw) }
            .getOrDefault(HydrationSettings())
    }

    fun saveSettings(settings: HydrationSettings) {
        prefs.edit().putString(KEY_SETTINGS, json.encodeToString(settings)).apply()
    }

    fun loadTodayRecord(
        settings: HydrationSettings = loadSettings(),
        todayIso: String = LocalDate.now().toString(),
        currentMinutesFromMidnight: Int = DebugClock.effectiveMinutesFromMidnight(settings),
    ): DailyHydrationRecord {
        val raw = prefs.getString(KEY_TODAY_RECORD, null)
        val stored = raw?.let {
            runCatching { json.decodeFromString<DailyHydrationRecord>(it) }.getOrNull()
        }

        val baseRecord = if (stored != null && stored.dateIso == todayIso && stored.slots.size == settings.totalSlots) {
            stored
        } else {
            // Archive the previous day's completed summary before rolling over to a new day
            if (stored != null && stored.dateIso != todayIso) {
                val finalizedPrev = WatershedEngine.summarizeDay(
                    record = stored,
                    settings = settings,
                )
                upsertHistoryEntry(finalizedPrev)
            }
            DailyHydrationRecord(
                dateIso = todayIso,
                slots = WatershedEngine.generateSlots(settings),
                adHocDrinks = emptyList(),
            )
        }

        val syncedSlots = WatershedEngine.synchronizeSlotsWithClock(
            slots = baseRecord.slots,
            currentMinutesFromMidnight = currentMinutesFromMidnight,
            intervalMinutes = settings.intervalMinutes,
        )

        val updated = baseRecord.copy(slots = syncedSlots)
        saveTodayRecord(updated, settings)
        return updated
    }

    fun saveTodayRecord(
        record: DailyHydrationRecord,
        settings: HydrationSettings = loadSettings(),
    ) {
        prefs.edit().putString(KEY_TODAY_RECORD, json.encodeToString(record)).apply()
        val summary = WatershedEngine.summarizeDay(record = record, settings = settings)
        upsertHistoryEntry(summary)
    }

    fun loadHistory(): List<DailyHistoryEntry> {
        val raw = prefs.getString(KEY_DAILY_HISTORY, null) ?: return emptyList()
        return runCatching { json.decodeFromString<List<DailyHistoryEntry>>(raw) }
            .getOrDefault(emptyList())
            .sortedByDescending { it.dateIso }
    }

    fun upsertHistoryEntry(entry: DailyHistoryEntry) {
        val existing = loadHistory().associateBy { it.dateIso }.toMutableMap()
        existing[entry.dateIso] = entry
        val trimmed = existing.values
            .sortedByDescending { it.dateIso }
            .take(MAX_HISTORY_DAYS)
        prefs.edit().putString(KEY_DAILY_HISTORY, json.encodeToString(trimmed)).apply()
    }

    /**
     * Debug-only helper to seed realistic multi-day history (e.g., 35 or 90 days) for testing
     * 30/60/90-day accomplishments and the activity heatmap.
     */
    fun seedDemoHistory(
        daysBack: Int,
        settings: HydrationSettings = loadSettings(),
        today: LocalDate = LocalDate.now(),
    ) {
        val existing = loadHistory().associateBy { it.dateIso }.toMutableMap()
        val goalOz = settings.dailyGoalOz.coerceAtLeast(64)
        val totalSlots = settings.totalSlots.coerceAtLeast(1)
        val nowMillis = System.currentTimeMillis()

        for (offset in 1..daysBack) {
            val date = today.minusDays(offset.toLong())
            // Keep a realistic pattern: mostly hydrated days with an occasional partial day early on
            val isPartial = offset > 32 && offset % 11 == 0
            val consistency = if (isPartial) 58 else (82 + ((offset * 7) % 19)).coerceAtMost(100)
            val sipsCompleted = ((totalSlots * consistency) / 100f).roundToInt().coerceIn(1, totalSlots)
            val totalOz = if (isPartial) {
                (goalOz * 0.55f).roundToInt()
            } else {
                (goalOz * (0.85f + ((offset * 3) % 20) / 100f)).roundToInt()
            }
            val droughtCode = when {
                consistency >= 90 -> "None"
                consistency >= 80 -> "D0"
                consistency >= 65 -> "D1"
                else -> "D2"
            }
            existing[date.toString()] = DailyHistoryEntry(
                dateIso = date.toString(),
                totalOz = totalOz,
                dailyGoalOz = goalOz,
                sipsCompleted = sipsCompleted,
                sipsScheduled = totalSlots,
                consistencyScore = consistency,
                endingDroughtCode = droughtCode,
                goalMet = !isPartial,
                updatedAtEpochMillis = nowMillis - offset * 86_400_000L,
            )
        }

        val trimmed = existing.values
            .sortedByDescending { it.dateIso }
            .take(MAX_HISTORY_DAYS)
        prefs.edit().putString(KEY_DAILY_HISTORY, json.encodeToString(trimmed)).apply()
    }

    fun clearHistory() {
        prefs.edit().remove(KEY_DAILY_HISTORY).apply()
    }

    /**
     * Shared handler used by both the in-app reminder pop-up AND Android notification actions
     * so timely-sip streaks (5 consecutive sips -> reward unlock) stay 100% synchronized.
     */
    fun recordTimelySipOutcome(
        slotIndex: Int,
        success: Boolean,
        nowEpochMillis: Long = System.currentTimeMillis(),
        settings: HydrationSettings = loadSettings(),
    ): TimelySipOutcome {
        return if (success) {
            val currentRecord = loadTodayRecord(settings)
            val alreadyCompleted = currentRecord.slots.firstOrNull { it.index == slotIndex }?.status == SlotStatus.COMPLETED
            val updatedRecord = recordSlotSuccess(slotIndex, nowEpochMillis = nowEpochMillis, settings = settings)

            if (alreadyCompleted) {
                return TimelySipOutcome(
                    record = updatedRecord,
                    settings = settings,
                    shouldOfferReward = settings.pendingCreatureUnlock &&
                        settings.unlockedCreatures.size < UnlockableCreature.entries.size,
                    partyBargeCelebration = false,
                )
            }

            val target = WatershedEngine.REWARD_STREAK_TARGET
            val hasLockedRewards = settings.unlockedCreatures.size < UnlockableCreature.entries.size
            val nextStreak = settings.timelySipStreak + 1
            val shouldOfferReward = hasLockedRewards && nextStreak >= target
            val partyBargeCelebration = !shouldOfferReward &&
                nextStreak >= target &&
                UnlockableCreature.PARTY_BARGE in settings.unlockedCreatures

            val persistedStreak = if (nextStreak >= target && !shouldOfferReward) 0 else nextStreak
            val updatedSettings = settings.copy(
                timelySipStreak = persistedStreak,
                pendingCreatureUnlock = settings.pendingCreatureUnlock || shouldOfferReward,
            )
            saveSettings(updatedSettings)
            TimelySipOutcome(
                record = updatedRecord,
                settings = updatedSettings,
                shouldOfferReward = shouldOfferReward,
                partyBargeCelebration = partyBargeCelebration,
            )
        } else {
            val updatedRecord = recordSlotMissed(slotIndex, settings = settings)
            val updatedSettings = settings.copy(timelySipStreak = 0)
            saveSettings(updatedSettings)
            TimelySipOutcome(
                record = updatedRecord,
                settings = updatedSettings,
                shouldOfferReward = false,
                partyBargeCelebration = false,
            )
        }
    }

    fun recordSlotSuccess(
        slotIndex: Int,
        nowEpochMillis: Long = System.currentTimeMillis(),
        settings: HydrationSettings = loadSettings(),
    ): DailyHydrationRecord {
        val record = loadTodayRecord(settings)
        val updatedSlots = record.slots.map { slot ->
            if (slot.index == slotIndex) {
                slot.copy(
                    status = SlotStatus.COMPLETED,
                    loggedOz = settings.sipAmountOz,
                    loggedAtEpochMillis = nowEpochMillis,
                )
            } else {
                slot
            }
        }
        val updated = record.copy(slots = updatedSlots)
        saveTodayRecord(updated)
        return updated
    }

    fun recordSlotMissed(
        slotIndex: Int,
        settings: HydrationSettings = loadSettings(),
    ): DailyHydrationRecord {
        val record = loadTodayRecord(settings)
        val updatedSlots = record.slots.map { slot ->
            if (slot.index == slotIndex) {
                slot.copy(
                    status = SlotStatus.MISSED,
                    loggedOz = 0,
                    loggedAtEpochMillis = null,
                )
            } else {
                slot
            }
        }
        val updated = record.copy(slots = updatedSlots)
        saveTodayRecord(updated)
        return updated
    }

    fun backfillPriorSlots(
        slotIndices: Set<Int>,
        nowEpochMillis: Long = System.currentTimeMillis(),
        settings: HydrationSettings = loadSettings(),
    ): DailyHydrationRecord = updateSlotSelections(
        toLog = slotIndices,
        toMarkMissed = emptySet(),
        nowEpochMillis = nowEpochMillis,
        settings = settings,
    )

    fun updateSlotSelections(
        toLog: Set<Int>,
        toMarkMissed: Set<Int>,
        nowEpochMillis: Long = System.currentTimeMillis(),
        settings: HydrationSettings = loadSettings(),
    ): DailyHydrationRecord {
        val record = loadTodayRecord(settings)
        val updatedSlots = record.slots.map { slot ->
            when {
                slot.index in toMarkMissed -> slot.copy(
                    status = SlotStatus.MISSED,
                    loggedOz = 0,
                    loggedAtEpochMillis = null,
                )
                slot.index in toLog && slot.status != SlotStatus.COMPLETED -> slot.copy(
                    status = SlotStatus.BACKFILLED,
                    loggedOz = settings.sipAmountOz,
                    loggedAtEpochMillis = nowEpochMillis,
                )
                else -> slot
            }
        }
        val updated = record.copy(slots = updatedSlots)
        saveTodayRecord(updated)
        return updated
    }

    fun logAdHocDrink(
        amountOz: Int,
        nowEpochMillis: Long = System.currentTimeMillis(),
        settings: HydrationSettings = loadSettings(),
    ): DailyHydrationRecord {
        val record = loadTodayRecord(settings)
        val floodImpact = WatershedEngine.calculateAdHocFloodImpact(amountOz, settings.floodThresholdOz)
        val drink = AdHocDrink(
            id = UUID.randomUUID().toString(),
            amountOz = amountOz,
            timestampEpochMillis = nowEpochMillis,
            floodImpact = floodImpact,
        )
        val updated = record.copy(adHocDrinks = record.adHocDrinks + drink)
        saveTodayRecord(updated)
        return updated
    }

    fun updateAdHocDrink(
        drinkId: String,
        newAmountOz: Int,
        settings: HydrationSettings = loadSettings(),
    ): DailyHydrationRecord {
        val record = loadTodayRecord(settings)
        val newImpact = WatershedEngine.calculateAdHocFloodImpact(newAmountOz, settings.floodThresholdOz)
        val updatedDrinks = record.adHocDrinks.map { drink ->
            if (drink.id == drinkId) {
                drink.copy(amountOz = newAmountOz, floodImpact = newImpact)
            } else {
                drink
            }
        }
        val updated = record.copy(adHocDrinks = updatedDrinks)
        saveTodayRecord(updated)
        return updated
    }

    fun deleteAdHocDrink(
        drinkId: String,
        settings: HydrationSettings = loadSettings(),
    ): DailyHydrationRecord {
        val record = loadTodayRecord(settings)
        val updated = record.copy(adHocDrinks = record.adHocDrinks.filterNot { it.id == drinkId })
        saveTodayRecord(updated)
        return updated
    }

    fun resetToday(settings: HydrationSettings = loadSettings()): DailyHydrationRecord {
        val fresh = DailyHydrationRecord(
            dateIso = LocalDate.now().toString(),
            slots = WatershedEngine.generateSlots(settings),
            adHocDrinks = emptyList(),
        )
        saveTodayRecord(fresh)
        return fresh
    }

    companion object {
        private const val PREFS_NAME = "watershed_hydration_prefs"
        private const val KEY_SETTINGS = "settings_json"
        private const val KEY_TODAY_RECORD = "today_record_json"
        private const val KEY_DAILY_HISTORY = "daily_history_json"
        private const val MAX_HISTORY_DAYS = 400

        fun currentMinutesNow(): Int {
            val now = LocalTime.now()
            return now.hour * 60 + now.minute
        }
    }
}
