package com.watershed.hydration.domain

import kotlinx.serialization.Serializable

@Serializable
enum class BiomeRegion(
    val displayName: String,
    val landmarkName: String,
    val subtitle: String,
) {
    CENTRAL_TEXAS(
        displayName = "Central Texas",
        landmarkName = "Lake Travis & Hill Country",
        subtitle = "Limestone cove, sprawling live oaks, Lake Travis, and white-tailed deer",
    ),
}

@Serializable
enum class SlotStatus {
    UPCOMING,
    DUE,
    COMPLETED,
    MISSED,
    BACKFILLED,
}

@Serializable
data class ReminderSlot(
    val index: Int,
    val scheduledMinutesFromMidnight: Int,
    val status: SlotStatus = SlotStatus.UPCOMING,
    val loggedOz: Int = 0,
    val loggedAtEpochMillis: Long? = null,
) {
    fun formattedTime(): String {
        val hour24 = (scheduledMinutesFromMidnight / 60) % 24
        val minute = scheduledMinutesFromMidnight % 60
        val amPm = if (hour24 < 12) "AM" else "PM"
        val hour12 = when {
            hour24 == 0 -> 12
            hour24 > 12 -> hour24 - 12
            else -> hour24
        }
        val minutePadded = minute.toString().padStart(2, '0')
        return "$hour12:$minutePadded $amPm"
    }
}

@Serializable
data class AdHocDrink(
    val id: String,
    val amountOz: Int,
    val timestampEpochMillis: Long,
    val floodImpact: Float,
)

/**
 * NOAA / U.S. Drought Monitor classification scale from None to D4 Exceptional Drought.
 */
enum class DroughtSeverity(
    val code: String,
    val label: String,
    val description: String,
) {
    OPTIMAL(
        code = "None",
        label = "No Drought",
        description = "Steady sips keep Lake Travis full and the Hill Country cove thriving.",
    ),
    D0_ABNORMALLY_DRY(
        code = "D0",
        label = "Abnormally Dry",
        description = "Grass tips are yellowing and fire danger is ticking up. A 4 oz sip restores balance.",
    ),
    D1_MODERATE(
        code = "D1",
        label = "Moderate Drought",
        description = "Shoreline limestone is showing, grass is parching, and fire danger is High.",
    ),
    D2_SEVERE(
        code = "D2",
        label = "Severe Drought",
        description = "Lake Travis is dropping, deer forage is thinning, and small brush fires are breaking out.",
    ),
    D3_EXTREME(
        code = "D3",
        label = "Extreme Drought",
        description = "Extreme fire danger! Larger wildfires are burning across the parched cove.",
    ),
    D4_EXCEPTIONAL(
        code = "D4",
        label = "Exceptional Drought",
        description = "Prolonged extreme drought is turning the Hill Country into arid desert. Steady sips will heal it.",
    ),
}

/**
 * USFS / NFDRS-style Fire Danger Rating from Low to Extreme.
 */
enum class FireDangerRating(
    val shortLabel: String,
    val label: String,
) {
    LOW("Low", "Low"),
    MODERATE("Mod", "Moderate"),
    HIGH("High", "High"),
    VERY_HIGH("V.High", "Very High"),
    EXTREME("Ext", "Extreme"),
}

enum class FloodSeverity(
    val label: String,
    val description: String,
) {
    NONE(
        label = "Calm Banks",
        description = "Water is being absorbed steadily by the watershed.",
    ),
    WATCH(
        label = "Runoff Rising",
        description = "Heavy intake is pooling faster than the soil can absorb.",
    ),
    WARNING(
        label = "Flash Flood Warning",
        description = "Too much water at once! Runoff is surging over the cove banks.",
    ),
    SEVERE(
        label = "Severe Flash Flood",
        description = "Great flooding has turned Lake Travis muddy and spilled over the banks. Return to steady 4 oz sips.",
    ),
}

enum class WeatherEventType {
    SUNNY,
    BRIEF_SHOWER,
    SEVERE_THUNDERSTORM,
}

@Serializable
enum class UnlockableCreature(
    val displayName: String,
    val habitatTag: String,
    val folkloreBlurb: String,
) {
    CHUPACABRA(
        displayName = "Chupacabra",
        habitatTag = "Foreground Cryptid",
        folkloreBlurb = "Spiney Texas legend scurrying across the Hill Country trail.",
    ),
    JACKALOPE(
        displayName = "Jackalope",
        habitatTag = "Foreground Cryptid",
        folkloreBlurb = "Antlered desert-meadow hare bounding past the live oaks.",
    ),
    THUNDERBIRD(
        displayName = "Thunderbird",
        habitatTag = "Sky Legend",
        folkloreBlurb = "Plumed mythical giant soaring majestically across the sky.",
    ),
    BAT_COLONY(
        displayName = "Bat Colony",
        habitatTag = "Texas Twilight Swarm",
        folkloreBlurb = "Mexican free-tailed bat ribbon streaming over Lake Travis.",
    ),
    RATTLESNAKE(
        displayName = "Rattlesnake",
        habitatTag = "Foreground Wildlife",
        folkloreBlurb = "Western diamondback slithering across the sunlit trail below the deer.",
    ),
    MOUNTAIN_LION(
        displayName = "Mountain Lion",
        habitatTag = "Hill Country Predator",
        folkloreBlurb = "Stealthy Puma concolor prowling past the live oaks behind the deer.",
    ),
    PARTY_BARGE(
        displayName = "Party Barge",
        habitatTag = "Lake Travis Classic",
        folkloreBlurb = "Iconic two-story pontoon party boat — lights up neon after dark!",
    ),
}

data class ActiveWeatherEvent(
    val type: WeatherEventType = WeatherEventType.SUNNY,
    val startedAtRealMillis: Long = 0L,
    val durationMillis: Long = 0L,
)

data class EcosystemState(
    val hydrationHealth: Float,
    val floodLevel: Float,
    val lakeLevel: Float,
    val vegetationHealth: Float,
    val wildlifeHealth: Float,
    val fireIntensity: Float,        // 0f = no fire, 0.25..0.55 = small brush fires, 0.7..1.0 = large wildfires
    val desertification: Float,      // 0f = Hill Country, 1f = full arid desert after prolonged extreme drought
    val droughtSeverity: DroughtSeverity,
    val fireDangerRating: FireDangerRating,
    val floodSeverity: FloodSeverity,
    val consecutiveMissed: Int,
    val consecutiveCompleted: Int,
    val totalOzToday: Int,
    val dailyGoalOz: Int,
    val consistencyScore: Int,
    val weatherEvent: WeatherEventType = WeatherEventType.SUNNY,
    val sunProgress: Float = 0.5f,      // 0f = sunrise (east), 0.5f = solar noon, 1f = sunset (west)
    val nightFactor: Float = 0f,        // 0f = daylight, 1f = starry night
    val duskBlueWeight: Float = 0f,     // post-sunset fading blue twilight
    val dawnBlueWeight: Float = 0f,     // pre-sunrise lightening blue sky
    val lunarPhase: Float = 0.15f,      // 0f = New, 0.25f = First Qtr, 0.5f = Full, 0.75f = Last Qtr
    val moonIllumination: Float = 0.25f,
    val moonProgress: Float = 0.3f,     // 0f = moonrise (east) -> 1f = moonset (west)
    val isMoonUp: Boolean = true,
    val season: TexasSeason = TexasSeason.SPRING,
    val unlockedCreatures: Set<UnlockableCreature> = emptySet(),
    val forcedEasterEggCreature: UnlockableCreature? = null,
    val forcedEasterEggTriggerId: Int = 0,
)

@Serializable
enum class NotificationSoundOption(
    val label: String,
    val channelId: String,
) {
    WATER_DROP("Water Drop", "watershed_sip_water_drop"),
    CRYSTAL_TING("Crystal Ting", "watershed_sip_crystal_ting"),
    ICE_GLASS("Ice in Glass", "watershed_sip_ice_glass"),
    SPLASH("Splash", "watershed_sip_splash"),
    SINGLE_GULP("Single Gulp", "watershed_sip_single_gulp"),
    VIBRATE_ONLY("Vibrate Only", "watershed_sip_vibrate"),
    SILENT("Silent", "watershed_sip_silent"),
}

@Serializable
data class HydrationSettings(
    val workdayStartMinutes: Int = 8 * 60, // 8:00 AM
    val workdayEndMinutes: Int = 17 * 60,  // 5:00 PM
    val intervalMinutes: Int = 20,
    val sipAmountOz: Int = 4,
    val floodThresholdOz: Int = 12,
    val selectedRegion: BiomeRegion = BiomeRegion.CENTRAL_TEXAS,
    val workdayOnlyNotifications: Boolean = true,
    val notificationsPausedUntilRealMillis: Long = 0L, // Long.MAX_VALUE = paused until manually resumed
    val soundEnabled: Boolean = true,
    val notificationSound: NotificationSoundOption = NotificationSoundOption.WATER_DROP,
    // Persistent consecutive timely-sip streak & unlocked Texas cryptid/wildlife Easter eggs
    val timelySipStreak: Int = 0,
    val pendingCreatureUnlock: Boolean = false,
    val unlockedCreatures: Set<UnlockableCreature> = emptySet(),
    // Debug-only simulation clock (ignored & hidden in release builds)
    val debugTimeScale: Int = 1,
    val debugSimAnchorRealMillis: Long = 0L,
    val debugSimStartMinutes: Int = 8 * 60,
) {
    val totalSlots: Int
        get() = ((workdayEndMinutes - workdayStartMinutes).coerceAtLeast(intervalMinutes)) / intervalMinutes

    val dailyGoalOz: Int
        get() = totalSlots * sipAmountOz
}

@Serializable
data class DailyHydrationRecord(
    val dateIso: String,
    val slots: List<ReminderSlot>,
    val adHocDrinks: List<AdHocDrink> = emptyList(),
)

/**
 * Archived single-day summary persisted across days (and ready 1-to-1 for future cloud sync).
 */
@Serializable
data class DailyHistoryEntry(
    val dateIso: String,
    val totalOz: Int,
    val dailyGoalOz: Int,
    val sipsCompleted: Int,
    val sipsScheduled: Int,
    val consistencyScore: Int,
    val endingDroughtCode: String,
    val goalMet: Boolean,
    val updatedAtEpochMillis: Long = 0L,
)

enum class AccomplishmentTier(
    val targetDays: Int,
    val title: String,
    val subtitle: String,
) {
    DAY_30(
        targetDays = 30,
        title = "30-Day Hill Country Regular",
        subtitle = "Log 30 hydrated days to keep the cove lush all month.",
    ),
    DAY_60(
        targetDays = 60,
        title = "60-Day Lake Travis Steward",
        subtitle = "Log 60 hydrated days — steady as the Colorado River.",
    ),
    DAY_90(
        targetDays = 90,
        title = "90-Day Watershed Legend",
        subtitle = "Log 90 hydrated days — master of Central Texas hydration.",
    ),
}

data class AccomplishmentProgress(
    val tier: AccomplishmentTier,
    val currentDays: Int,
    val targetDays: Int,
    val achieved: Boolean,
) {
    val fraction: Float
        get() = if (targetDays <= 0) 0f else (currentDays.toFloat() / targetDays.toFloat()).coerceIn(0f, 1f)
}

data class MultiDaySummary(
    val currentStreakDays: Int = 0,
    val longestStreakDays: Int = 0,
    val totalHydratedDays: Int = 0,
    val totalTrackedDays: Int = 0,
    val totalOzAllTime: Long = 0L,
    val rolling30DayAvgConsistency: Int = 0,
    val rolling30DayHydratedDays: Int = 0,
    val accomplishments: List<AccomplishmentProgress> = AccomplishmentTier.entries.map {
        AccomplishmentProgress(it, 0, it.targetDays, false)
    },
    val recentHistory: List<DailyHistoryEntry> = emptyList(),
) {
    val totalGallonsAllTime: Float
        get() = totalOzAllTime / 128f
}
