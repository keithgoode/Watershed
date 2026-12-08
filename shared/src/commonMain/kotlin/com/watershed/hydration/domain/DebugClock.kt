package com.watershed.hydration.domain

import kotlinx.datetime.Clock
import kotlinx.datetime.TimeZone
import kotlinx.datetime.toLocalDateTime
import kotlin.concurrent.Volatile

/**
 * Debug-only time acceleration helper (platform-independent KMP).
 * Host platforms set [isDebugBuild] at startup (defaults to false for release safety).
 */
object DebugClock {

    @Volatile
    var isDebugBuild: Boolean = false

    fun isFastMode(settings: HydrationSettings): Boolean =
        isDebugBuild && settings.debugTimeScale > 1 && settings.debugSimAnchorRealMillis > 0L

    fun currentEpochMillis(): Long = Clock.System.now().toEpochMilliseconds()

    fun effectiveMinutesFromMidnight(
        settings: HydrationSettings,
        nowRealMillis: Long = currentEpochMillis(),
    ): Int {
        if (!isFastMode(settings)) {
            val now = Clock.System.now().toLocalDateTime(TimeZone.currentSystemDefault()).time
            return now.hour * 60 + now.minute
        }
        val elapsedRealMillis = (nowRealMillis - settings.debugSimAnchorRealMillis).coerceAtLeast(0L)
        val elapsedSimMinutes = ((elapsedRealMillis * settings.debugTimeScale) / 60_000L).toInt()
        return (settings.debugSimStartMinutes + elapsedSimMinutes).coerceAtMost(23 * 60 + 59)
    }

    fun effectiveEpochMillis(
        settings: HydrationSettings,
        nowRealMillis: Long = currentEpochMillis(),
    ): Long {
        if (!isFastMode(settings)) return nowRealMillis
        val elapsedRealMillis = (nowRealMillis - settings.debugSimAnchorRealMillis).coerceAtLeast(0L)
        return settings.debugSimAnchorRealMillis + elapsedRealMillis * settings.debugTimeScale
    }

    fun formatSimulatedClockBadge(
        settings: HydrationSettings,
        nowRealMillis: Long = currentEpochMillis(),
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
        val minutePadded = minute.toString().padStart(2, '0')
        return "${settings.debugTimeScale}x Debug • $hour12:$minutePadded $amPm"
    }
}
