package com.carebridge.app.notifications

import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.graphics.Color
import android.media.RingtoneManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import com.carebridge.app.MainActivity
import com.carebridge.app.R

object CareBridgeNotificationHelper {

    const val CHANNEL_MEDICATIONS = "carebridge_channel_medications"
    const val CHANNEL_TRIAGE_ESCALATION = "carebridge_channel_triage_escalation"
    const val CHANNEL_CAREGIVER = "carebridge_channel_caregiver"

    fun createNotificationChannels(context: Context) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val notificationManager = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
            val soundUri = RingtoneManager.getDefaultUri(RingtoneManager.TYPE_NOTIFICATION)

            // 1. Medication Channel
            val medsChannel = NotificationChannel(
                CHANNEL_MEDICATIONS,
                context.getString(R.string.channel_medications_name),
                NotificationManager.IMPORTANCE_HIGH
            ).apply {
                description = context.getString(R.string.channel_medications_desc)
                enableLights(true)
                lightColor = Color.parseColor("#0284C7")
                enableVibration(true)
                vibrationPattern = longArrayOf(0, 400, 200, 400)
                setSound(soundUri, null)
                setShowBadge(true)
                lockscreenVisibility = NotificationCompat.VISIBILITY_PUBLIC
            }

            // 2. Urgent Triage Escalation Channel
            val triageChannel = NotificationChannel(
                CHANNEL_TRIAGE_ESCALATION,
                context.getString(R.string.channel_triage_name),
                NotificationManager.IMPORTANCE_HIGH
            ).apply {
                description = context.getString(R.string.channel_triage_desc)
                enableLights(true)
                lightColor = Color.parseColor("#DC2626")
                enableVibration(true)
                vibrationPattern = longArrayOf(0, 600, 200, 600, 200, 800)
                setSound(soundUri, null)
                setShowBadge(true)
                lockscreenVisibility = NotificationCompat.VISIBILITY_PUBLIC
            }

            // 3. Caregiver Sync Channel
            val caregiverChannel = NotificationChannel(
                CHANNEL_CAREGIVER,
                context.getString(R.string.channel_caregiver_name),
                NotificationManager.IMPORTANCE_DEFAULT
            ).apply {
                description = context.getString(R.string.channel_caregiver_desc)
                enableLights(true)
                lightColor = Color.parseColor("#059669")
                enableVibration(false)
                setShowBadge(false)
            }

            notificationManager.createNotificationChannels(listOf(medsChannel, triageChannel, caregiverChannel))
        }
    }

    fun showMedNotification(context: Context, medName: String, dosage: String, instructions: String) {
        val soundUri = RingtoneManager.getDefaultUri(RingtoneManager.TYPE_NOTIFICATION)
        val notifId = (System.currentTimeMillis() % 10000).toInt() + 100

        val builder = NotificationCompat.Builder(context, CHANNEL_MEDICATIONS)
            .setSmallIcon(R.drawable.ic_notification)
            .setContentTitle("Medication Due: $medName $dosage")
            .setContentText(instructions)
            .setStyle(
                NotificationCompat.BigTextStyle().bigText(
                    "Scheduled Time: Now\nMedication: $medName ($dosage)\nInstructions: $instructions\n\nPlease take your prescribed dose with a glass of water."
                )
            )
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setCategory(NotificationCompat.CATEGORY_REMINDER)
            .setSound(soundUri)
            .setVibrate(longArrayOf(0, 400, 200, 400))
            .setContentIntent(buildMainPendingIntent(context, notifId))
            .setAutoCancel(true)

        notifySafely(context, notifId, builder)
    }

    fun showTriageNotification(context: Context, patientName: String, symptom: String, isUrgent: Boolean) {
        val soundUri = RingtoneManager.getDefaultUri(RingtoneManager.TYPE_NOTIFICATION)
        val notifId = (System.currentTimeMillis() % 10000).toInt() + 200

        val title = if (isUrgent) "CRITICAL: Urgent Surgical Escalation ($patientName)" else "Notice: Recovery Symptoms Logged"
        val body = if (isUrgent) {
            "Symptom '$symptom' reached Tier 3. Immediate surgeon contact required."
        } else {
            "Symptom '$symptom' logged at Tier 2. Continue home observation."
        }

        val builder = NotificationCompat.Builder(context, CHANNEL_TRIAGE_ESCALATION)
            .setSmallIcon(R.drawable.ic_notification)
            .setContentTitle(title)
            .setContentText(body)
            .setStyle(NotificationCompat.BigTextStyle().bigText(body))
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setCategory(NotificationCompat.CATEGORY_ALARM)
            .setSound(soundUri)
            .setContentIntent(buildMainPendingIntent(context, notifId))
            .setAutoCancel(true)

        notifySafely(context, notifId, builder)
    }

    fun showCaregiverNotification(context: Context, caregiverName: String, details: String) {
        val notifId = (System.currentTimeMillis() % 10000).toInt() + 300
        val builder = NotificationCompat.Builder(context, CHANNEL_CAREGIVER)
            .setSmallIcon(R.drawable.ic_notification)
            .setContentTitle("Caregiver Notified: $caregiverName")
            .setContentText(details)
            .setStyle(NotificationCompat.BigTextStyle().bigText(details))
            .setPriority(NotificationCompat.PRIORITY_DEFAULT)
            .setAutoCancel(true)

        notifySafely(context, notifId, builder)
    }

    private fun buildMainPendingIntent(context: Context, requestCode: Int): PendingIntent {
        val intent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        return PendingIntent.getActivity(
            context,
            requestCode,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
    }

    private fun notifySafely(context: Context, notificationId: Int, builder: NotificationCompat.Builder) {
        try {
            val manager = NotificationManagerCompat.from(context)
            if (manager.areNotificationsEnabled()) {
                manager.notify(notificationId, builder.build())
            }
        } catch (_: SecurityException) {
            // Android 13+ permission not yet granted
        }
    }
}
