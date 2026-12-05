package com.watershed.hydration.ui.main

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.watershed.hydration.data.HydrationRepository
import com.watershed.hydration.domain.AdHocDrink
import com.watershed.hydration.domain.DailyHydrationRecord
import com.watershed.hydration.domain.DebugClock
import com.watershed.hydration.domain.EcosystemState
import com.watershed.hydration.domain.HydrationSettings
import com.watershed.hydration.domain.MultiDaySummary
import com.watershed.hydration.domain.ReminderSlot
import com.watershed.hydration.domain.SlotStatus
import com.watershed.hydration.domain.SolarCalculator
import com.watershed.hydration.domain.UnlockableCreature
import com.watershed.hydration.domain.WatershedEngine
import com.watershed.hydration.domain.WeatherEventType
import com.watershed.hydration.notifications.ReminderScheduler
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

data class WatershedUiState(
    val settings: HydrationSettings = HydrationSettings(),
    val slots: List<ReminderSlot> = emptyList(),
    val adHocDrinks: List<AdHocDrink> = emptyList(),
    val ecosystem: EcosystemState = WatershedEngine.evaluate(
        slots = emptyList(),
        adHocDrinks = emptyList(),
        settings = HydrationSettings(),
        nowEpochMillis = System.currentTimeMillis(),
    ),
    val activeReminderSlot: ReminderSlot? = null,
    val showReminderPopup: Boolean = false,
    val showLogMoreSheet: Boolean = false,
    val showSettingsSheet: Boolean = false,
    val showHistorySheet: Boolean = false,
    val showPauseDialog: Boolean = false,
    val showCreatureUnlockDialog: Boolean = false,
    val multiDaySummary: MultiDaySummary = MultiDaySummary(),
    val isNotificationsPaused: Boolean = false,
    val pausedStatusLabel: String? = null,
    val nextReminderLabel: String = "8:00 AM",
    val simulatedClockLabel: String? = null,
    val statusMessage: String? = null,
)

class WatershedViewModel(application: Application) : AndroidViewModel(application) {

    private val repository = HydrationRepository(application)
    private val _uiState = MutableStateFlow(WatershedUiState())
    val uiState: StateFlow<WatershedUiState> = _uiState.asStateFlow()

    private var lastAutoPromptedSlotIndex: Int = -1
    private var activeWeatherEvent: WeatherEventType = WeatherEventType.SUNNY
    private var weatherClearJob: Job? = null
    private var forcedCreature: UnlockableCreature? = null
    private var forcedCreatureTriggerId: Int = 0

    init {
        ReminderScheduler.ensureNotificationChannel(application)
        refreshState(autoPromptIfDue = true)
        ReminderScheduler.scheduleNextReminder(application, _uiState.value.settings)

        // Check clock frequently when debug fast mode is active (1s at 20x/40x, 2s at 10x), otherwise once per minute
        viewModelScope.launch {
            while (isActive) {
                val cur = _uiState.value.settings
                val intervalMs = when {
                    DebugClock.isFastMode(cur) && cur.debugTimeScale >= 20 -> 1_000L
                    DebugClock.isFastMode(cur) -> 2_000L
                    else -> 60_000L
                }
                delay(intervalMs)
                refreshState(autoPromptIfDue = true)
            }
        }
    }

    fun refreshState(autoPromptIfDue: Boolean = false, forcePopupSlotIndex: Int? = null) {
        val settings = repository.loadSettings()
        val record = repository.loadTodayRecord(settings)
        applyRecord(
            record = record,
            settings = settings,
            autoPromptIfDue = autoPromptIfDue,
            forcePopupSlotIndex = forcePopupSlotIndex,
        )
    }

    private fun applyRecord(
        record: DailyHydrationRecord,
        settings: HydrationSettings,
        autoPromptIfDue: Boolean = false,
        forcePopupSlotIndex: Int? = null,
        statusMessage: String? = _uiState.value.statusMessage,
    ) {
        val nowRealMillis = System.currentTimeMillis()
        val effectiveNowMillis = DebugClock.effectiveEpochMillis(settings, nowRealMillis)
        val effectiveMinutes = DebugClock.effectiveMinutesFromMidnight(settings, nowRealMillis)
        val solar = SolarCalculator.calculate(currentMinutesFromMidnight = effectiveMinutes)
        val ecosystem = WatershedEngine.evaluate(
            slots = record.slots,
            adHocDrinks = record.adHocDrinks,
            settings = settings,
            nowEpochMillis = effectiveNowMillis,
        ).copy(
            weatherEvent = activeWeatherEvent,
            sunProgress = solar.sunProgress,
            nightFactor = solar.nightFactor,
            duskBlueWeight = solar.duskBlueWeight,
            dawnBlueWeight = solar.dawnBlueWeight,
            lunarPhase = solar.lunarPhase,
            moonIllumination = solar.moonIllumination,
            moonProgress = solar.moonProgress,
            isMoonUp = solar.isMoonUp,
            season = solar.season,
            unlockedCreatures = settings.unlockedCreatures,
            forcedEasterEggCreature = forcedCreature,
            forcedEasterEggTriggerId = forcedCreatureTriggerId,
        )

        val dueSlot = record.slots.firstOrNull { it.status == SlotStatus.DUE }
        val nextUpcoming = record.slots.firstOrNull { it.status == SlotStatus.UPCOMING }
        val nextLabel = when {
            dueSlot != null -> "Due now (${dueSlot.formattedTime()})"
            nextUpcoming != null -> "Next sip at ${nextUpcoming.formattedTime()}"
            else -> "Workday complete"
        }

        val forcedSlot = forcePopupSlotIndex?.let { idx ->
            record.slots.firstOrNull { it.index == idx }
        }
        val isPaused = ReminderScheduler.isPaused(settings, nowRealMillis)
        val pausedLabel = if (!isPaused) {
            null
        } else if (settings.notificationsPausedUntilRealMillis == Long.MAX_VALUE) {
            "Paused"
        } else {
            val minsLeft = (((settings.notificationsPausedUntilRealMillis - nowRealMillis) + 59_999L) / 60_000L).coerceAtLeast(1L)
            "Paused (${minsLeft}m)"
        }

        val shouldAutoPrompt = autoPromptIfDue &&
            !isPaused &&
            dueSlot != null &&
            dueSlot.index != lastAutoPromptedSlotIndex

        val popupSlot = forcedSlot ?: dueSlot ?: _uiState.value.activeReminderSlot
        val showPopup = when {
            forcedSlot != null -> true
            shouldAutoPrompt -> {
                lastAutoPromptedSlotIndex = dueSlot.index
                true
            }
            else -> _uiState.value.showReminderPopup
        }

        val multiDaySummary = WatershedEngine.evaluateMultiDayProgress(
            history = repository.loadHistory(),
            todayIso = record.dateIso,
        )

        _uiState.update {
            it.copy(
                settings = settings,
                slots = record.slots,
                adHocDrinks = record.adHocDrinks,
                ecosystem = ecosystem,
                multiDaySummary = multiDaySummary,
                activeReminderSlot = popupSlot,
                showReminderPopup = showPopup,
                isNotificationsPaused = isPaused,
                pausedStatusLabel = pausedLabel,
                nextReminderLabel = nextLabel,
                simulatedClockLabel = DebugClock.formatSimulatedClockBadge(settings, nowRealMillis),
                statusMessage = statusMessage,
            )
        }
    }

    /**
     * Opens the 20-minute reminder pop-up for the currently due slot (or next unresolved slot
     * if checked outside the active 20-minute window).
     */
    fun openReminderPopup() {
        val slots = _uiState.value.slots
        val target = slots.firstOrNull { it.status == SlotStatus.DUE }
            ?: slots.firstOrNull { it.status == SlotStatus.UPCOMING }
            ?: slots.lastOrNull { it.status == SlotStatus.MISSED }
            ?: slots.lastOrNull()

        if (target != null) {
            _uiState.update {
                it.copy(
                    activeReminderSlot = target,
                    showReminderPopup = true,
                )
            }
        }
    }

    fun dismissReminderPopup() {
        _uiState.update { it.copy(showReminderPopup = false) }
    }

    private fun triggerWeatherForIntake(amountOz: Int) {
        weatherClearJob?.cancel()
        val (eventType, durationMs) = if (amountOz >= 10) {
            WeatherEventType.SEVERE_THUNDERSTORM to 24_000L
        } else {
            WeatherEventType.BRIEF_SHOWER to 9_000L
        }
        activeWeatherEvent = eventType
        _uiState.update { state ->
            state.copy(ecosystem = state.ecosystem.copy(weatherEvent = eventType))
        }
        weatherClearJob = viewModelScope.launch {
            delay(durationMs)
            activeWeatherEvent = WeatherEventType.SUNNY
            _uiState.update { state ->
                state.copy(ecosystem = state.ecosystem.copy(weatherEvent = WeatherEventType.SUNNY))
            }
        }
    }

    fun onReminderSuccess() {
        val slot = _uiState.value.activeReminderSlot ?: return
        val settings = _uiState.value.settings
        val updated = repository.recordSlotSuccess(slot.index, settings = settings)

        // Increment consecutive timely-sip streak (3 timely 20-min sips = 1 full hour!)
        val hasLockedRewards = settings.unlockedCreatures.size < UnlockableCreature.entries.size
        val nextStreak = settings.timelySipStreak + 1
        val shouldOfferReward = hasLockedRewards && nextStreak >= 3
        val partyBargeCelebration = !shouldOfferReward &&
            nextStreak >= 3 &&
            UnlockableCreature.PARTY_BARGE in settings.unlockedCreatures

        val persistedStreak = if (nextStreak >= 3 && !shouldOfferReward) 0 else nextStreak
        val updatedSettings = settings.copy(timelySipStreak = persistedStreak)
        repository.saveSettings(updatedSettings)

        var celebrationNote: String? = null
        if (partyBargeCelebration) {
            // 1-hour streak celebration: launch the Lake Travis Party Barge!
            forcedCreature = UnlockableCreature.PARTY_BARGE
            forcedCreatureTriggerId += 1
            celebrationNote = "1-hour streak! The Lake Travis Party Barge is cruising by to celebrate!"
        } else if (!shouldOfferReward && updatedSettings.unlockedCreatures.isNotEmpty()) {
            // Every timely sip triggers one of the user's unlocked rewards (avoiding immediate repeats)
            val nonBarge = updatedSettings.unlockedCreatures.filter { it != UnlockableCreature.PARTY_BARGE }
            val pool = if (nonBarge.isNotEmpty()) nonBarge else updatedSettings.unlockedCreatures.toList()
            val filtered = if (pool.size > 1) pool.filter { it != forcedCreature } else pool
            val chosen = filtered.random()
            forcedCreature = chosen
            forcedCreatureTriggerId += 1
        }

        _uiState.update {
            it.copy(
                showReminderPopup = false,
                showCreatureUnlockDialog = if (shouldOfferReward) true else it.showCreatureUnlockDialog,
            )
        }
        triggerWeatherForIntake(updatedSettings.sipAmountOz)
        applyRecord(
            record = updated,
            settings = updatedSettings,
            statusMessage = when {
                shouldOfferReward -> "1 full hour of timely sips! Choose a Central Texas reward to unlock."
                celebrationNote != null -> celebrationNote
                else -> "Logged ${updatedSettings.sipAmountOz} oz sip for ${slot.formattedTime()} — brief shower passing over Lake Travis."
            },
        )
        ReminderScheduler.scheduleNextReminder(getApplication(), updatedSettings)
    }

    fun onReminderMissed() {
        val slot = _uiState.value.activeReminderSlot ?: return
        val settings = _uiState.value.settings
        val updated = repository.recordSlotMissed(slot.index, settings = settings)
        // Missing a sip resets the 1-hour timely-sip reward streak
        val updatedSettings = settings.copy(timelySipStreak = 0)
        repository.saveSettings(updatedSettings)
        _uiState.update { it.copy(showReminderPopup = false) }
        applyRecord(
            record = updated,
            settings = updatedSettings,
            statusMessage = "Marked ${slot.formattedTime()} missed — drought monitor updated.",
        )
        ReminderScheduler.scheduleNextReminder(getApplication(), updatedSettings)
    }

    fun onClaimCreatureReward(creature: UnlockableCreature) {
        val settings = _uiState.value.settings
        val updatedSettings = settings.copy(
            unlockedCreatures = settings.unlockedCreatures + creature,
            timelySipStreak = 0,
        )
        repository.saveSettings(updatedSettings)
        forcedCreature = creature
        forcedCreatureTriggerId += 1
        _uiState.update { it.copy(showCreatureUnlockDialog = false) }
        val record = repository.loadTodayRecord(updatedSettings)
        applyRecord(
            record = record,
            settings = updatedSettings,
            statusMessage = "Unlocked ${creature.displayName}! Watch the Hill Country cove...",
        )
    }

    fun dismissCreatureUnlockDialog() {
        _uiState.update { it.copy(showCreatureUnlockDialog = false) }
    }

    fun openLogMoreSheet() {
        _uiState.update { it.copy(showLogMoreSheet = true) }
    }

    fun dismissLogMoreSheet() {
        _uiState.update { it.copy(showLogMoreSheet = false) }
    }

    fun onUpdatePriorSlots(toLog: Set<Int>, toRemove: Set<Int>) {
        if (toLog.isEmpty() && toRemove.isEmpty()) return
        val settings = _uiState.value.settings
        val updated = repository.updateSlotSelections(
            toLog = toLog,
            toMarkMissed = toRemove,
            settings = settings,
        )
        _uiState.update { it.copy(showLogMoreSheet = false) }
        if (toLog.isNotEmpty()) {
            triggerWeatherForIntake(settings.sipAmountOz) // Brief gentle shower when adding prior sips
        }
        val msg = when {
            toLog.isNotEmpty() && toRemove.isNotEmpty() ->
                "Updated sip log (+${toLog.size} logged, -${toRemove.size} marked missed)."
            toLog.isNotEmpty() ->
                "Backfilled ${toLog.size} prior sip(s) (+${toLog.size * settings.sipAmountOz} oz) with zero flood risk."
            else ->
                "Removed ${toRemove.size} logged sip(s) and marked missed."
        }
        applyRecord(
            record = updated,
            settings = settings,
            statusMessage = msg,
        )
    }

    fun onLogAdHocDrink(amountOz: Int) {
        if (amountOz <= 0) return
        val settings = _uiState.value.settings
        val effectiveNow = DebugClock.effectiveEpochMillis(settings)
        val updated = repository.logAdHocDrink(amountOz, nowEpochMillis = effectiveNow, settings = settings)
        _uiState.update { it.copy(showLogMoreSheet = false) }
        triggerWeatherForIntake(amountOz)
        val impact = WatershedEngine.calculateAdHocFloodImpact(amountOz, settings.floodThresholdOz)
        val message = when {
            amountOz >= 10 && impact >= 0.78f -> "Logged $amountOz oz at once — Severe Thunderstorm & Flash Flood!"
            amountOz >= 10 -> "Logged $amountOz oz — Severe Thunderstorm rolling across the Hill Country!"
            else -> "Logged $amountOz oz drink — brief shower passing over Lake Travis."
        }
        applyRecord(
            record = updated,
            settings = settings,
            statusMessage = message,
        )
    }

    fun onUpdateAdHocDrink(drinkId: String, newAmountOz: Int) {
        if (newAmountOz <= 0) return
        val settings = _uiState.value.settings
        val updated = repository.updateAdHocDrink(drinkId, newAmountOz, settings = settings)
        applyRecord(
            record = updated,
            settings = settings,
            statusMessage = "Updated ad-hoc drink to $newAmountOz oz.",
        )
    }

    fun onDeleteAdHocDrink(drinkId: String) {
        val settings = _uiState.value.settings
        val updated = repository.deleteAdHocDrink(drinkId, settings = settings)
        applyRecord(
            record = updated,
            settings = settings,
            statusMessage = "Removed ad-hoc drink from today's log.",
        )
    }

    fun openPauseDialog() {
        _uiState.update { it.copy(showPauseDialog = true) }
    }

    fun dismissPauseDialog() {
        _uiState.update { it.copy(showPauseDialog = false) }
    }

    fun onPauseNotifications(durationMinutes: Int?) {
        val current = _uiState.value.settings
        val until = if (durationMinutes == null) {
            Long.MAX_VALUE
        } else {
            System.currentTimeMillis() + durationMinutes * 60_000L
        }
        val updatedSettings = current.copy(notificationsPausedUntilRealMillis = until)
        repository.saveSettings(updatedSettings)
        _uiState.update { it.copy(showPauseDialog = false, showReminderPopup = false) }
        val record = repository.loadTodayRecord(updatedSettings)
        val label = if (durationMinutes == null) "until you resume" else "for $durationMinutes min"
        applyRecord(
            record = record,
            settings = updatedSettings,
            statusMessage = "Notifications paused $label. You can backfill missed sips anytime.",
        )
        ReminderScheduler.scheduleNextReminder(getApplication(), updatedSettings)
    }

    fun onResumeNotifications() {
        val current = _uiState.value.settings
        val updatedSettings = current.copy(notificationsPausedUntilRealMillis = 0L)
        repository.saveSettings(updatedSettings)
        _uiState.update { it.copy(showPauseDialog = false) }
        val record = repository.loadTodayRecord(updatedSettings)
        applyRecord(
            record = record,
            settings = updatedSettings,
            statusMessage = "Notifications resumed.",
        )
        ReminderScheduler.scheduleNextReminder(getApplication(), updatedSettings)
    }

    fun openSettingsSheet() {
        _uiState.update { it.copy(showSettingsSheet = true) }
    }

    fun dismissSettingsSheet() {
        _uiState.update { it.copy(showSettingsSheet = false) }
    }

    fun onUpdateSettings(newSettings: HydrationSettings) {
        val previousScale = _uiState.value.settings.debugTimeScale
        val timeScaleChanged = newSettings.debugTimeScale != previousScale
        repository.saveSettings(newSettings)
        val updated = if (timeScaleChanged) {
            lastAutoPromptedSlotIndex = -1
            repository.resetToday(newSettings)
            repository.loadTodayRecord(newSettings)
        } else {
            repository.loadTodayRecord(newSettings)
        }
        _uiState.update { it.copy(showSettingsSheet = false) }
        val modeNote = if (DebugClock.isFastMode(newSettings)) {
            "${newSettings.debugTimeScale}x Debug Speed active."
        } else {
            "Settings updated (${newSettings.dailyGoalOz} oz daily goal)."
        }
        applyRecord(
            record = updated,
            settings = newSettings,
            autoPromptIfDue = timeScaleChanged,
            statusMessage = modeNote,
        )
        ReminderScheduler.scheduleNextReminder(getApplication(), newSettings)
    }

    fun onResetDay() {
        val settings = _uiState.value.settings
        lastAutoPromptedSlotIndex = -1
        val fresh = repository.resetToday(settings)
        _uiState.update { it.copy(showSettingsSheet = false, showReminderPopup = false) }
        applyRecord(
            record = fresh,
            settings = settings,
            statusMessage = "Reset today's watershed log.",
        )
    }

    fun onResetDebugClockToStart() {
        if (!com.watershed.hydration.BuildConfig.DEBUG) return
        val current = _uiState.value.settings
        val scale = if (current.debugTimeScale > 1) current.debugTimeScale else 10
        val updatedSettings = current.copy(
            debugTimeScale = scale,
            debugSimAnchorRealMillis = System.currentTimeMillis(),
            debugSimStartMinutes = current.workdayStartMinutes,
        )
        repository.saveSettings(updatedSettings)
        lastAutoPromptedSlotIndex = -1
        val fresh = repository.resetToday(updatedSettings)
        _uiState.update { it.copy(showSettingsSheet = false, showReminderPopup = false) }
        applyRecord(
            record = fresh,
            settings = updatedSettings,
            autoPromptIfDue = true,
            statusMessage = "Reset simulated clock to 8:00 AM (${scale}x Debug Speed).",
        )
        ReminderScheduler.scheduleNextReminder(getApplication(), updatedSettings)
    }

    fun onDebugToggleReward(creature: UnlockableCreature) {
        if (!com.watershed.hydration.BuildConfig.DEBUG) return
        val current = _uiState.value.settings
        val isCurrentlyUnlocked = creature in current.unlockedCreatures
        val nextSet = if (isCurrentlyUnlocked) {
            current.unlockedCreatures - creature
        } else {
            current.unlockedCreatures + creature
        }
        val updatedSettings = current.copy(unlockedCreatures = nextSet)
        repository.saveSettings(updatedSettings)
        if (!isCurrentlyUnlocked) {
            forcedCreature = creature
            forcedCreatureTriggerId += 1
        }
        val record = repository.loadTodayRecord(updatedSettings)
        applyRecord(
            record = record,
            settings = updatedSettings,
            statusMessage = if (isCurrentlyUnlocked) {
                "Deactivated ${creature.displayName}."
            } else {
                "Activated ${creature.displayName} — cameo queued!"
            },
        )
    }

    fun onDebugUnlockAllRewards() {
        if (!com.watershed.hydration.BuildConfig.DEBUG) return
        val current = _uiState.value.settings
        val updatedSettings = current.copy(
            unlockedCreatures = UnlockableCreature.entries.toSet(),
            timelySipStreak = 0,
        )
        repository.saveSettings(updatedSettings)
        val record = repository.loadTodayRecord(updatedSettings)
        applyRecord(
            record = record,
            settings = updatedSettings,
            statusMessage = "All ${UnlockableCreature.entries.size} Central Texas rewards activated!",
        )
    }

    fun onDebugResetRewards() {
        if (!com.watershed.hydration.BuildConfig.DEBUG) return
        val current = _uiState.value.settings
        val updatedSettings = current.copy(
            unlockedCreatures = emptySet(),
            timelySipStreak = 0,
        )
        repository.saveSettings(updatedSettings)
        forcedCreature = null
        val record = repository.loadTodayRecord(updatedSettings)
        applyRecord(
            record = record,
            settings = updatedSettings,
            statusMessage = "All rewards reset to locked.",
        )
    }

    fun onDebugOpenUnlockDialog() {
        if (!com.watershed.hydration.BuildConfig.DEBUG) return
        _uiState.update { it.copy(showSettingsSheet = false, showCreatureUnlockDialog = true) }
    }

    fun openHistorySheet() {
        refreshState(autoPromptIfDue = false)
        _uiState.update { it.copy(showHistorySheet = true) }
    }

    fun dismissHistorySheet() {
        _uiState.update { it.copy(showHistorySheet = false) }
    }

    fun onDebugSeedHistory(daysBack: Int) {
        if (!com.watershed.hydration.BuildConfig.DEBUG) return
        val settings = repository.loadSettings()
        repository.seedDemoHistory(daysBack = daysBack, settings = settings)
        val record = repository.loadTodayRecord(settings)
        _uiState.update { it.copy(showSettingsSheet = false, showHistorySheet = true) }
        applyRecord(
            record = record,
            settings = settings,
            statusMessage = "Seeded $daysBack days of demo history.",
        )
    }

    fun onDebugClearHistory() {
        if (!com.watershed.hydration.BuildConfig.DEBUG) return
        val settings = repository.loadSettings()
        repository.clearHistory()
        val record = repository.loadTodayRecord(settings)
        applyRecord(
            record = record,
            settings = settings,
            statusMessage = "Cleared multi-day history.",
        )
    }

    fun clearStatusMessage() {
        _uiState.update { it.copy(statusMessage = null) }
    }
}
