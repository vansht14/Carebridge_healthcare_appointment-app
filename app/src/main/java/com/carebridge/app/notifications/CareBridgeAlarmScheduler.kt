package com.carebridge.app.notifications

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Build
import android.util.Log
import com.carebridge.app.SingleMedication
import java.text.SimpleDateFormat
import java.util.*

object CareBridgeAlarmScheduler {

    private const val TAG = "CareBridgeAlarm"
    const val ACTION_MED_REMINDER = "com.carebridge.app.ACTION_MEDICATION_REMINDER"
    const val ACTION_MED_TAKEN = "com.carebridge.app.ACTION_MEDICATION_TAKEN"
    const val ACTION_MED_SNOOZE = "com.carebridge.app.ACTION_MEDICATION_SNOOZE"

    fun scheduleMedicationReminders(context: Context, medication: SingleMedication) {
        if (medication.isAsNeeded || medication.scheduledTimes.isEmpty()) {
            return
        }

        medication.scheduledTimes.forEachIndexed { index, timeStr ->
            scheduleSingleReminder(
                context = context,
                medId = medication.id,
                medName = medication.name,
                dosage = medication.dosage,
                instructions = medication.instructions,
                timeStr = timeStr,
                timeIndex = index
            )
        }
    }

    fun scheduleSingleReminder(
        context: Context,
        medId: String,
        medName: String,
        dosage: String,
        instructions: String,
        timeStr: String,
        timeIndex: Int
    ) {
        val (hour, minute) = parseTimeString(timeStr) ?: return
        val triggerMillis = calculateNextTriggerMillis(hour, minute)
        val requestCode = generateRequestCode(medId, timeIndex)

        scheduleReminderAt(
            context = context,
            triggerMillis = triggerMillis,
            requestCode = requestCode,
            medId = medId,
            medName = medName,
            dosage = dosage,
            instructions = instructions,
            timeStr = timeStr
        )
        Log.d(TAG, "Scheduled alarm for $medName at $timeStr (code: $requestCode)")
    }

    fun scheduleNextDayReminder(
        context: Context,
        medId: String,
        medName: String,
        dosage: String,
        instructions: String,
        timeStr: String,
        requestCode: Int
    ) {
        val (hour, minute) = parseTimeString(timeStr) ?: return
        val cal = Calendar.getInstance().apply {
            add(Calendar.DAY_OF_YEAR, 1)
            set(Calendar.HOUR_OF_DAY, hour)
            set(Calendar.MINUTE, minute)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }

        scheduleReminderAt(
            context = context,
            triggerMillis = cal.timeInMillis,
            requestCode = requestCode,
            medId = medId,
            medName = medName,
            dosage = dosage,
            instructions = instructions,
            timeStr = timeStr
        )
        Log.d(TAG, "Scheduled next-day recurring alarm for $medName at $timeStr")
    }

    fun scheduleSnooze(
        context: Context,
        medId: String,
        medName: String,
        dosage: String,
        instructions: String,
        minutes: Int = 10
    ) {
        val triggerMillis = System.currentTimeMillis() + (minutes * 60 * 1000L)
        val requestCode = (medId.hashCode() + 9999) and 0x7FFFFFFF

        scheduleReminderAt(
            context = context,
            triggerMillis = triggerMillis,
            requestCode = requestCode,
            medId = medId,
            medName = medName,
            dosage = dosage,
            instructions = instructions,
            timeStr = "Snoozed ($minutes min)",
            isSnooze = true
        )
        Log.d(TAG, "Scheduled snooze for $medName for $minutes minutes")
    }

    private fun scheduleReminderAt(
        context: Context,
        triggerMillis: Long,
        requestCode: Int,
        medId: String,
        medName: String,
        dosage: String,
        instructions: String,
        timeStr: String,
        isSnooze: Boolean = false
    ) {
        val intent = Intent(context, MedicationReminderReceiver::class.java).apply {
            action = ACTION_MED_REMINDER
            putExtra("med_id", medId)
            putExtra("med_name", medName)
            putExtra("dosage", dosage)
            putExtra("instructions", instructions)
            putExtra("time_str", timeStr)
            putExtra("request_code", requestCode)
            if (isSnooze) putExtra("is_snooze", true)
        }

        val pendingIntent = PendingIntent.getBroadcast(
            context,
            requestCode,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager
        setExactAlarm(alarmManager, triggerMillis, pendingIntent)
    }

    fun cancelMedicationReminders(context: Context, medId: String, count: Int = 10) {
        val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager
        for (i in 0 until count) {
            val requestCode = generateRequestCode(medId, i)
            val intent = Intent(context, MedicationReminderReceiver::class.java).apply {
                action = ACTION_MED_REMINDER
            }
            val pendingIntent = PendingIntent.getBroadcast(
                context,
                requestCode,
                intent,
                PendingIntent.FLAG_NO_CREATE or PendingIntent.FLAG_IMMUTABLE
            )
            if (pendingIntent != null) {
                alarmManager.cancel(pendingIntent)
                pendingIntent.cancel()
            }
        }
    }

    private fun setExactAlarm(alarmManager: AlarmManager, triggerMillis: Long, pendingIntent: PendingIntent) {
        try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                if (alarmManager.canScheduleExactAlarms()) {
                    alarmManager.setExactAndAllowWhileIdle(
                        AlarmManager.RTC_WAKEUP,
                        triggerMillis,
                        pendingIntent
                    )
                } else {
                    alarmManager.setAndAllowWhileIdle(
                        AlarmManager.RTC_WAKEUP,
                        triggerMillis,
                        pendingIntent
                    )
                }
            } else if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
                alarmManager.setExactAndAllowWhileIdle(
                    AlarmManager.RTC_WAKEUP,
                    triggerMillis,
                    pendingIntent
                )
            } else {
                alarmManager.setExact(
                    AlarmManager.RTC_WAKEUP,
                    triggerMillis,
                    pendingIntent
                )
            }
        } catch (e: SecurityException) {
            Log.e(TAG, "SecurityException setting exact alarm: ${e.message}")
            try {
                alarmManager.set(AlarmManager.RTC_WAKEUP, triggerMillis, pendingIntent)
            } catch (_: Exception) {}
        }
    }

    fun parseTimeString(timeStr: String): Pair<Int, Int>? {
        val trimmed = timeStr.trim().uppercase()
        val formats = listOf("h:mm a", "hh:mm a", "h:mma", "hh:mma", "H:mm", "HH:mm")
        for (fmt in formats) {
            try {
                val sdf = SimpleDateFormat(fmt, Locale.US)
                sdf.isLenient = false
                val date = sdf.parse(trimmed)
                if (date != null) {
                    val cal = Calendar.getInstance().apply { time = date }
                    return Pair(cal.get(Calendar.HOUR_OF_DAY), cal.get(Calendar.MINUTE))
                }
            } catch (_: Exception) {}
        }
        return null
    }

    fun calculateNextTriggerMillis(hour: Int, minute: Int): Long {
        val cal = Calendar.getInstance().apply {
            set(Calendar.HOUR_OF_DAY, hour)
            set(Calendar.MINUTE, minute)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }
        if (cal.timeInMillis <= System.currentTimeMillis()) {
            cal.add(Calendar.DAY_OF_YEAR, 1)
        }
        return cal.timeInMillis
    }

    fun generateRequestCode(medId: String, index: Int): Int {
        return (medId.hashCode() * 31 + index) and 0x7FFFFFFF
    }
}
