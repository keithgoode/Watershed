package com.watershed.hydration.notifications

import android.app.AlarmManager
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.media.AudioAttributes
import android.media.MediaPlayer
import android.net.Uri
import android.os.Build
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import androidx.core.app.NotificationManagerCompat
import com.watershed.hydration.R
import com.watershed.hydration.domain.DebugClock
import com.watershed.hydration.domain.HydrationSettings
import com.watershed.hydration.domain.NotificationSoundOption
import com.watershed.hydration.domain.WatershedEngine
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.ZoneId

object ReminderScheduler {

    const val NOTIFICATION_ID = 2001
    const val ACTION_SHOW_REMINDER = "com.watershed.hydration.ACTION_SHOW_REMINDER"
    const val ACTION_SIP_SUCCESS = "com.watershed.hydration.ACTION_SIP_SUCCESS"
    const val ACTION_SIP_MISSED = "com.watershed.hydration.ACTION_SIP_MISSED"
    const val EXTRA_SLOT_INDEX = "extra_slot_index"
    const val EXTRA_OPEN_POPUP = "extra_open_popup"

    fun rawSoundResFor(option: NotificationSoundOption): Int? = when (option) {
        NotificationSoundOption.WATER_DROP -> R.raw.sound_water_drop
        NotificationSoundOption.CRYSTAL_TING -> R.raw.sound_crystal_ting
        NotificationSoundOption.ICE_GLASS -> R.raw.sound_ice_glass
        NotificationSoundOption.SPLASH -> R.raw.sound_splash
        NotificationSoundOption.SINGLE_GULP -> R.raw.sound_single_gulp
        NotificationSoundOption.VIBRATE_ONLY,
        NotificationSoundOption.SILENT -> null
    }

    fun channelIdFor(option: NotificationSoundOption): String = option.channelId

    fun ensureNotificationChannel(context: Context) {
        val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        val audioAttrs = AudioAttributes.Builder()
            .setUsage(AudioAttributes.USAGE_NOTIFICATION)
            .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
            .build()

        for (option in NotificationSoundOption.entries) {
            val importance = when (option) {
                NotificationSoundOption.SILENT -> NotificationManager.IMPORTANCE_LOW
                else -> NotificationManager.IMPORTANCE_HIGH
            }
            val channel = NotificationChannel(
                option.channelId,
                "Sip Reminders — ${option.label}",
                importance,
            ).apply {
                description = "20-minute Watershed hydration reminders (${option.label})."
                val rawRes = rawSoundResFor(option)
                if (rawRes != null) {
                    val soundUri = Uri.parse("android.resource://${context.packageName}/$rawRes")
                    setSound(soundUri, audioAttrs)
                    enableVibration(true)
                    vibrationPattern = longArrayOf(0, 120)
                } else if (option == NotificationSoundOption.VIBRATE_ONLY) {
                    setSound(null, null)
                    enableVibration(true)
                    vibrationPattern = longArrayOf(0, 180, 90, 180)
                } else {
                    setSound(null, null)
                    enableVibration(false)
                }
            }
            manager.createNotificationChannel(channel)
        }
    }

    fun previewNotificationSound(context: Context, option: NotificationSoundOption) {
        val rawRes = rawSoundResFor(option)
        if (rawRes != null) {
            runCatching {
                val player = MediaPlayer.create(context, rawRes)
                player?.setOnCompletionListener { it.release() }
                player?.start()
            }
        } else if (option == NotificationSoundOption.VIBRATE_ONLY) {
            runCatching {
                val vibrator = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                    (context.getSystemService(Context.VIBRATOR_MANAGER_SERVICE) as? VibratorManager)?.defaultVibrator
                } else {
                    @Suppress("DEPRECATION")
                    context.getSystemService(Context.VIBRATOR_SERVICE) as? Vibrator
                }
                vibrator?.vibrate(VibrationEffect.createOneShot(140L, VibrationEffect.DEFAULT_AMPLITUDE))
            }
        }
    }

    fun isPaused(settings: HydrationSettings, nowRealMillis: Long = System.currentTimeMillis()): Boolean {
        val until = settings.notificationsPausedUntilRealMillis
        return until == Long.MAX_VALUE || until > nowRealMillis
    }

    fun scheduleNextReminder(context: Context, settings: HydrationSettings) {
        val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager
        val nowRealMillis = System.currentTimeMillis()
        if (settings.notificationsPausedUntilRealMillis == Long.MAX_VALUE) {
            cancelScheduledReminder(context)
            return
        }

        val nowMinutes = DebugClock.effectiveMinutesFromMidnight(settings, nowRealMillis)
        val slots = WatershedEngine.generateSlots(settings)

        val nextSlotToday = slots.firstOrNull { it.scheduledMinutesFromMidnight > nowMinutes }
        var triggerAtMillis: Long
        val targetSlotIndex: Int

        if (DebugClock.isFastMode(settings) && nextSlotToday != null) {
            targetSlotIndex = nextSlotToday.index
            val simMinutesRemaining = (nextSlotToday.scheduledMinutesFromMidnight - nowMinutes).coerceAtLeast(1)
            val realDelayMillis = (simMinutesRemaining * 60_000L) / settings.debugTimeScale.coerceAtLeast(1)
            triggerAtMillis = nowRealMillis + realDelayMillis
        } else if (nextSlotToday != null) {
            targetSlotIndex = nextSlotToday.index
            val targetDateTime = LocalDateTime.of(
                LocalDate.now(),
                LocalTime.of(
                    nextSlotToday.scheduledMinutesFromMidnight / 60,
                    nextSlotToday.scheduledMinutesFromMidnight % 60,
                ),
            )
            triggerAtMillis = targetDateTime
                .atZone(ZoneId.systemDefault())
                .toInstant()
                .toEpochMilli()
        } else if (!settings.workdayOnlyNotifications) {
            // Outside workday hours: continue reminding at the configured interval
            targetSlotIndex = slots.lastOrNull()?.index ?: 0
            val intervalMs = settings.intervalMinutes * 60_000L
            val scaledMs = if (DebugClock.isFastMode(settings)) {
                intervalMs / settings.debugTimeScale.coerceAtLeast(1)
            } else {
                intervalMs
            }
            triggerAtMillis = nowRealMillis + scaledMs
        } else {
            // Workday-only: schedule first slot tomorrow morning
            val firstSlot = slots.first()
            targetSlotIndex = firstSlot.index
            val targetDateTime = LocalDateTime.of(
                LocalDate.now().plusDays(1),
                LocalTime.of(
                    firstSlot.scheduledMinutesFromMidnight / 60,
                    firstSlot.scheduledMinutesFromMidnight % 60,
                ),
            )
            triggerAtMillis = targetDateTime
                .atZone(ZoneId.systemDefault())
                .toInstant()
                .toEpochMilli()
        }

        // Respect active timed pause (e.g., in a meeting)
        if (settings.notificationsPausedUntilRealMillis > triggerAtMillis) {
            triggerAtMillis = settings.notificationsPausedUntilRealMillis
        }

        val intent = Intent(context, ReminderReceiver::class.java).apply {
            action = ACTION_SHOW_REMINDER
            putExtra(EXTRA_SLOT_INDEX, targetSlotIndex)
        }

        val pendingIntent = PendingIntent.getBroadcast(
            context,
            100,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )

        alarmManager.setAndAllowWhileIdle(
            AlarmManager.RTC_WAKEUP,
            triggerAtMillis,
            pendingIntent,
        )
    }

    fun cancelActiveReminderNotification(context: Context) {
        NotificationManagerCompat.from(context).cancel(NOTIFICATION_ID)
    }

    fun cancelScheduledReminder(context: Context) {
        val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager
        val intent = Intent(context, ReminderReceiver::class.java).apply {
            action = ACTION_SHOW_REMINDER
        }
        val pendingIntent = PendingIntent.getBroadcast(
            context,
            100,
            intent,
            PendingIntent.FLAG_NO_CREATE or PendingIntent.FLAG_IMMUTABLE,
        )
        if (pendingIntent != null) {
            alarmManager.cancel(pendingIntent)
        }
    }
}
