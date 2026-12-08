package com.watershed.hydration.domain

import kotlinx.datetime.Clock
import kotlinx.datetime.LocalDate
import kotlinx.datetime.TimeZone
import kotlinx.datetime.toLocalDateTime
import kotlin.math.PI
import kotlin.math.acos
import kotlin.math.cos
import kotlin.math.sin
import kotlin.math.tan

enum class TexasSeason {
    WINTER,           // Dec - Feb (late Nov): natural dormant winter-brown grass, evergreen Live Oaks
    SPRING,           // Mar - May: vibrant green + Texas Bluebonnets & Indian Paintbrush
    EARLY_SUMMER,     // Jun: warm lush Hill Country green
    DEEP_SUMMER,      // Jul - mid Aug: hot-summer sepia/golden shift in grass
    LATE_SUMMER_FALL, // mid Aug - mid Nov: Texas Lantana blooms (yellow/orange/magenta)
}

data class SolarInfo(
    val sunriseMinutes: Int,
    val sunsetMinutes: Int,
    val sunProgress: Float,      // 0f = sunrise (east/left), 0.5f = solar noon, 1f = sunset (west/right)
    val nightFactor: Float,      // 0f = full day, 1f = full dark starry night
    val duskBlueWeight: Float,   // peaks during post-sunset blue twilight transition
    val dawnBlueWeight: Float,   // peaks during pre-sunrise brightening blue transition
    val isDaylight: Boolean,
    val lunarPhase: Float,       // 0f = New, 0.25f = First Qtr, 0.5f = Full, 0.75f = Last Qtr
    val moonIllumination: Float, // 0f = New Moon (dark), 1f = Full Moon (bright)
    val moonProgress: Float,     // 0f = moonrise (east/left) -> 1f = moonset (west/right)
    val isMoonUp: Boolean,
    val season: TexasSeason,
)

/**
 * Lightweight NOAA-style astronomical sunrise/sunset, twilight, lunar cycle (phase +
 * moonrise/moonset), and Central Texas seasonal calculator for Lake Travis (30.39°N, -97.91°W).
 */
object SolarCalculator {

    private const val LAKE_TRAVIS_LAT = 30.39
    private const val LAKE_TRAVIS_LON = -97.91
    private const val TWILIGHT_MINUTES = 55f
    private const val SYNODIC_MONTH_DAYS = 29.53058867
    // Reference New Moon: 2000-01-06 18:14 UTC (epoch day 10962.76)
    private const val REF_NEW_MOON_EPOCH_DAY = 10962.76

    fun calculate(
        date: LocalDate = Clock.System.now().toLocalDateTime(TimeZone.currentSystemDefault()).date,
        currentMinutesFromMidnight: Int,
        latitudeDeg: Double = LAKE_TRAVIS_LAT,
        longitudeDeg: Double = LAKE_TRAVIS_LON,
    ): SolarInfo {
        val dayOfYear = date.dayOfYear
        val utcOffsetHours = if (dayOfYear in 70..308) -5.0 else -6.0

        val gamma = 2.0 * PI / 365.0 * (dayOfYear - 1)
        val eqTime = 229.18 * (
            0.000075 +
                0.001868 * cos(gamma) -
                0.032077 * sin(gamma) -
                0.014615 * cos(2 * gamma) -
                0.040849 * sin(2 * gamma)
            )
        val decl = 0.006918 -
            0.399912 * cos(gamma) +
            0.070257 * sin(gamma) -
            0.006758 * cos(2 * gamma) +
            0.000907 * sin(2 * gamma) -
            0.002697 * cos(3 * gamma) +
            0.00148 * sin(3 * gamma)

        val latRad = latitudeDeg * PI / 180.0
        val zenithRad = 90.833 * PI / 180.0
        val cosHa = ((cos(zenithRad) / (cos(latRad) * cos(decl))) - tan(latRad) * tan(decl))
            .coerceIn(-1.0, 1.0)
        val haDeg = acos(cosHa) * 180.0 / PI

        val solarNoonMinutes = 720.0 - 4.0 * longitudeDeg - eqTime + utcOffsetHours * 60.0
        val sunriseMinutes = (solarNoonMinutes - haDeg * 4.0).toInt().coerceIn(240, 540)
        val sunsetMinutes = (solarNoonMinutes + haDeg * 4.0).toInt().coerceIn(960, 1320)

        val daylightSpan = (sunsetMinutes - sunriseMinutes).coerceAtLeast(1).toFloat()
        val sunProgress = ((currentMinutesFromMidnight - sunriseMinutes) / daylightSpan).coerceIn(0f, 1f)
        val isDaylight = currentMinutesFromMidnight in sunriseMinutes..sunsetMinutes

        val minutesAfterSunset = (currentMinutesFromMidnight - sunsetMinutes).toFloat()
        val minutesBeforeSunrise = (sunriseMinutes - currentMinutesFromMidnight).toFloat()

        val nightFactor = when {
            minutesAfterSunset > 0f -> (minutesAfterSunset / TWILIGHT_MINUTES).coerceIn(0f, 1f)
            minutesBeforeSunrise > 0f -> (minutesBeforeSunrise / TWILIGHT_MINUTES).coerceIn(0f, 1f)
            else -> 0f
        }

        val duskBlueWeight = if (minutesAfterSunset in 0f..TWILIGHT_MINUTES) {
            sin((minutesAfterSunset / TWILIGHT_MINUTES) * PI).toFloat().coerceIn(0f, 1f)
        } else {
            0f
        }

        val dawnBlueWeight = if (minutesBeforeSunrise in 0f..TWILIGHT_MINUTES) {
            sin((minutesBeforeSunrise / TWILIGHT_MINUTES) * PI).toFloat().coerceIn(0f, 1f)
        } else {
            0f
        }

        // Lunar phase & moonrise/moonset timing
        val fractionalDay = date.toEpochDays().toDouble() + (currentMinutesFromMidnight / 1440.0) - (utcOffsetHours / 24.0)
        val daysSinceNew = fractionalDay - REF_NEW_MOON_EPOCH_DAY
        val rawPhase = ((daysSinceNew % SYNODIC_MONTH_DAYS) + SYNODIC_MONTH_DAYS) % SYNODIC_MONTH_DAYS
        val lunarPhase = (rawPhase / SYNODIC_MONTH_DAYS).toFloat().coerceIn(0f, 1f)
        val moonIllumination = ((1.0 - cos(lunarPhase * 2.0 * PI)) / 2.0).toFloat().coerceIn(0f, 1f)

        // Moonrise shifts ~50 minutes later per lunar day relative to sunrise
        val moonriseMinutes = ((sunriseMinutes + lunarPhase * 1440f) % 1440f)
        val minutesSinceMoonrise = ((currentMinutesFromMidnight - moonriseMinutes) + 1440f) % 1440f
        val moonUpSpan = 720f // ~12 hours above horizon
        val isMoonUp = minutesSinceMoonrise <= moonUpSpan
        val moonProgress = (minutesSinceMoonrise / moonUpSpan).coerceIn(0f, 1f)

        val season = classifyTexasSeason(dayOfYear)

        return SolarInfo(
            sunriseMinutes = sunriseMinutes,
            sunsetMinutes = sunsetMinutes,
            sunProgress = sunProgress,
            nightFactor = nightFactor,
            duskBlueWeight = duskBlueWeight,
            dawnBlueWeight = dawnBlueWeight,
            isDaylight = isDaylight,
            lunarPhase = lunarPhase,
            moonIllumination = moonIllumination,
            moonProgress = moonProgress,
            isMoonUp = isMoonUp,
            season = season,
        )
    }

    fun classifyTexasSeason(dayOfYear: Int): TexasSeason = when {
        dayOfYear in 60..151 -> TexasSeason.SPRING            // Mar 1 - May 31 (Bluebonnets!)
        dayOfYear in 152..181 -> TexasSeason.EARLY_SUMMER     // Jun 1 - Jun 30
        dayOfYear in 182..226 -> TexasSeason.DEEP_SUMMER      // Jul 1 - Aug 14 (Peak summer sepia)
        dayOfYear in 227..324 -> TexasSeason.LATE_SUMMER_FALL // Aug 15 - Nov 20 (Lantana!)
        else -> TexasSeason.WINTER                            // Nov 21 - Feb 28 (Dormant winter brown)
    }
}
