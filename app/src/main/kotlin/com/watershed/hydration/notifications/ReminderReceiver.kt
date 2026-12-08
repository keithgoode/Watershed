package com.watershed.hydration.notifications

import android.Manifest
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import com.watershed.hydration.BuildConfig
import com.watershed.hydration.MainActivity
import com.watershed.hydration.R
import com.watershed.hydration.data.HydrationRepository
import com.watershed.hydration.domain.DebugClock

class ReminderReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent) {
        DebugClock.isDebugBuild = BuildConfig.DEBUG
        val repo = HydrationRepository(context)
        val settings = repo.loadSettings()

        when (intent.action) {
            Intent.ACTION_BOOT_COMPLETED -> {
                ReminderScheduler.ensureNotificationChannel(context)
                ReminderScheduler.scheduleNextReminder(context, settings)
            }
            ReminderScheduler.ACTION_SHOW_REMINDER -> {
                if (!ReminderScheduler.isPaused(settings)) {
                    val slotIndex = intent.getIntExtra(ReminderScheduler.EXTRA_SLOT_INDEX, 0)
                    showSipNotification(context, slotIndex, settings.sipAmountOz, settings.notificationSound)
                }
                ReminderScheduler.scheduleNextReminder(context, settings)
            }
            ReminderScheduler.ACTION_SIP_SUCCESS -> {
                val slotIndex = intent.getIntExtra(ReminderScheduler.EXTRA_SLOT_INDEX, -1)
                val updatedSettings = if (slotIndex >= 0) {
                    repo.recordTimelySipOutcome(slotIndex = slotIndex, success = true, settings = settings).settings
                } else {
                    settings
                }
                ReminderScheduler.cancelActiveReminderNotification(context)
                ReminderScheduler.scheduleNextReminder(context, updatedSettings)
            }
            ReminderScheduler.ACTION_SIP_MISSED -> {
                val slotIndex = intent.getIntExtra(ReminderScheduler.EXTRA_SLOT_INDEX, -1)
                val updatedSettings = if (slotIndex >= 0) {
                    repo.recordTimelySipOutcome(slotIndex = slotIndex, success = false, settings = settings).settings
                } else {
                    settings
                }
                ReminderScheduler.cancelActiveReminderNotification(context)
                ReminderScheduler.scheduleNextReminder(context, updatedSettings)
            }
        }
    }

    private fun showSipNotification(
        context: Context,
        slotIndex: Int,
        sipOz: Int,
        soundOption: com.watershed.hydration.domain.NotificationSoundOption,
    ) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            val granted = ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.POST_NOTIFICATIONS,
            ) == PackageManager.PERMISSION_GRANTED
            if (!granted) return
        }

        ReminderScheduler.ensureNotificationChannel(context)

        val openAppIntent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP
            putExtra(ReminderScheduler.EXTRA_OPEN_POPUP, true)
            putExtra(ReminderScheduler.EXTRA_SLOT_INDEX, slotIndex)
        }
        val openAppPendingIntent = PendingIntent.getActivity(
            context,
            200,
            openAppIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )

        val successIntent = Intent(context, ReminderReceiver::class.java).apply {
            action = ReminderScheduler.ACTION_SIP_SUCCESS
            putExtra(ReminderScheduler.EXTRA_SLOT_INDEX, slotIndex)
        }
        val successPendingIntent = PendingIntent.getBroadcast(
            context,
            201,
            successIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )

        val missedIntent = Intent(context, ReminderReceiver::class.java).apply {
            action = ReminderScheduler.ACTION_SIP_MISSED
            putExtra(ReminderScheduler.EXTRA_SLOT_INDEX, slotIndex)
        }
        val missedPendingIntent = PendingIntent.getBroadcast(
            context,
            202,
            missedIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )

        val channelId = ReminderScheduler.channelIdFor(soundOption)
        val priority = if (soundOption == com.watershed.hydration.domain.NotificationSoundOption.SILENT) {
            NotificationCompat.PRIORITY_LOW
        } else {
            NotificationCompat.PRIORITY_HIGH
        }
        val successAction = NotificationCompat.Action.Builder(
            0,
            "Success (+$sipOz oz)",
            successPendingIntent,
        ).build()
        val missedAction = NotificationCompat.Action.Builder(
            0,
            "Missed",
            missedPendingIntent,
        ).build()

        val wearableExtender = NotificationCompat.WearableExtender()
            .addAction(successAction)
            .addAction(missedAction)

        val notification = NotificationCompat.Builder(context, channelId)
            .setSmallIcon(R.drawable.ic_stat_water_drop)
            .setColor(0xFF1B7FA8.toInt())
            .setContentTitle("Time for your $sipOz oz sip")
            .setContentText("Keep Lake Travis & Central Texas hydrated — tap Success or Missed.")
            .setCategory(NotificationCompat.CATEGORY_REMINDER)
            .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
            .setLocalOnly(false)
            .setPriority(priority)
            .setSilent(soundOption == com.watershed.hydration.domain.NotificationSoundOption.SILENT)
            .setAutoCancel(true)
            .setContentIntent(openAppPendingIntent)
            .addAction(successAction)
            .addAction(missedAction)
            .extend(wearableExtender)
            .build()

        NotificationManagerCompat.from(context).notify(ReminderScheduler.NOTIFICATION_ID, notification)
    }
}
