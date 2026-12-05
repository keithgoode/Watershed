package com.watershed.hydration.domain

import com.watershed.hydration.BuildConfig
import java.time.LocalTime

/**
 * Debug-only time acceleration helper.
 * In release builds (BuildConfig.DEBUG == false), this always delegates directly to real wall time.
 */
object DebugClock {

    fun isFastMode(settings: HydrationSettings): Boolean =
        BuildConfig.DEBUG && settings.debugTimeScale > 1 && settings.debugSimAnchorRealMillis > 0L

    fun effectiveMinutesFromMidnight(
        settings: HydrationSettings,
        nowRealMillis: Long = System.currentTimeMillis(),
    ): Int {
        if (!isFastMode(settings)) {
            val now = LocalTime.now()
            return now.hour * 60 + now.minute
        }
        val elapsedRealMillis = (nowRealMillis - settings.debugSimAnchorRealMillis).coerceAtLeast(0L)
        val elapsedSimMinutes = ((elapsedRealMillis * settings.debugTimeScale) / 60_000L).toInt()
        return (settings.debugSimStartMinutes + elapsedSimMinutes).coerceAtMost(23 * 60 + 59)
    }

    fun effectiveEpochMillis(
        settings: HydrationSettings,
        nowRealMillis: Long = System.currentTimeMillis(),
    ): Long {
        if (!isFastMode(settings)) return nowRealMillis
        val elapsedRealMillis = (nowRealMillis - settings.debugSimAnchorRealMillis).coerceAtLeast(0L)
        return settings.debugSimAnchorRealMillis + elapsedRealMillis * settings.debugTimeScale
    }

    fun formatSimulatedClockBadge(
        settings: HydrationSettings,
        nowRealMillis: Long = System.currentTimeMillis(),
    ): String? {
        if (!isFastMode(settings)) return null
        val mins = effectiveMinutesFromMidnight(settings, nowRealMillis)
        val hour24 = (mins / 60) % 24
        val minute = mins % 60
        val amPm = if (hour24 < 12) "AM" else "PM"
        val hour12 = when {
            hour24 == 0 -> 12
            hour24 > 12 -> hour24 - 12
            else -> hour24
        }
        return "${settings.debugTimeScale}x Debug • %d:%02d %s".format(hour12, minute, amPm)
    }
}
