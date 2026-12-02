package com.carebridge.app.notifications

import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.graphics.Color
import android.media.RingtoneManager
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import com.carebridge.app.MainActivity
import com.carebridge.app.R

class MedicationReminderReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent) {
        val medId = intent.getStringExtra("med_id") ?: return
        val medName = intent.getStringExtra("med_name") ?: "Medication"
        val dosage = intent.getStringExtra("dosage") ?: ""
        val instructions = intent.getStringExtra("instructions") ?: "Take as prescribed"
        val timeStr = intent.getStringExtra("time_str") ?: ""
        val requestCode = intent.getIntExtra("request_code", 1001)
        val isSnooze = intent.getBooleanExtra("is_snooze", false)

        val notifId = (medId.hashCode() and 0x7FFFFFFF) % 10000 + 1000

        // If not a snooze, reschedule the daily alarm for tomorrow
        if (!isSnooze && timeStr.isNotBlank()) {
            CareBridgeAlarmScheduler.scheduleNextDayReminder(
                context = context,
                medId = medId,
                medName = medName,
                dosage = dosage,
                instructions = instructions,
                timeStr = timeStr,
                requestCode = requestCode
            )
        }

        // Tap content intent -> opens MainActivity
        val contentIntent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
            putExtra("navigate_to", "today")
            putExtra("med_id", medId)
        }
        val contentPendingIntent = PendingIntent.getActivity(
            context,
            requestCode,
            contentIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        // "Taken" Action Button
        val takenIntent = Intent(context, MedicationActionReceiver::class.java).apply {
            action = CareBridgeAlarmScheduler.ACTION_MED_TAKEN
            putExtra("med_id", medId)
            putExtra("med_name", medName)
            putExtra("dosage", dosage)
            putExtra("notification_id", notifId)
        }
        val takenPendingIntent = PendingIntent.getBroadcast(
            context,
            requestCode + 1,
            takenIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        // "Snooze 10 min" Action Button
        val snoozeIntent = Intent(context, MedicationActionReceiver::class.java).apply {
            action = CareBridgeAlarmScheduler.ACTION_MED_SNOOZE
            putExtra("med_id", medId)
            putExtra("med_name", medName)
            putExtra("dosage", dosage)
            putExtra("instructions", instructions)
            putExtra("notification_id", notifId)
        }
        val snoozePendingIntent = PendingIntent.getBroadcast(
            context,
            requestCode + 2,
            snoozeIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        // Notification builder with heads-up display, sound, and action buttons
        val soundUri = RingtoneManager.getDefaultUri(RingtoneManager.TYPE_NOTIFICATION)

        // Ensure channels are created
        CareBridgeNotificationHelper.createNotificationChannels(context)

        val builder = NotificationCompat.Builder(context, CareBridgeNotificationHelper.CHANNEL_MEDICATIONS)
            .setSmallIcon(R.drawable.ic_notification)
            .setContentTitle("💊 Medication Due: $medName $dosage")
            .setContentText(instructions)
            .setStyle(
                NotificationCompat.BigTextStyle().bigText(
                    "Scheduled Time: $timeStr\n$medName ($dosage)\nInstructions: $instructions\nTap 'Taken' to log dose directly from notification."
                )
            )
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setCategory(NotificationCompat.CATEGORY_REMINDER)
            .setColor(Color.parseColor("#0284C7"))
            .setSound(soundUri)
            .setVibrate(longArrayOf(0, 300, 200, 300))
            .setContentIntent(contentPendingIntent)
            .setAutoCancel(true)
            .addAction(android.R.drawable.checkbox_on_background, "✓ Taken", takenPendingIntent)
            .addAction(android.R.drawable.ic_lock_idle_alarm, "⏰ Snooze 10m", snoozePendingIntent)

        try {
            val nm = NotificationManagerCompat.from(context)
            if (nm.areNotificationsEnabled()) {
                nm.notify(notifId, builder.build())
            }
        } catch (_: SecurityException) {}
    }
}
