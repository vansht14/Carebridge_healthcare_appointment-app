package com.carebridge.app.notifications

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.os.Handler
import android.os.Looper
import android.widget.Toast
import androidx.core.app.NotificationManagerCompat
import com.carebridge.app.SingleMedicationStatus
import com.carebridge.app.data.CareBridgeDatabase
import java.text.SimpleDateFormat
import java.util.*

class MedicationActionReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent) {
        val medId = intent.getStringExtra("med_id") ?: return
        val medName = intent.getStringExtra("med_name") ?: "Medication"
        val dosage = intent.getStringExtra("dosage") ?: ""
        val notifId = intent.getIntExtra("notification_id", 1001)

        val nm = NotificationManagerCompat.from(context)
        nm.cancel(notifId)

        when (intent.action) {
            CareBridgeAlarmScheduler.ACTION_MED_TAKEN -> {
                val db = CareBridgeDatabase.getInstance(context)
                val now = "Today, " + SimpleDateFormat("h:mm a", Locale.getDefault()).format(Date())

                db.updateMedicationStatus(medId, SingleMedicationStatus.TAKEN, now)
                db.insertDoseLog(
                    medId = medId,
                    medName = medName,
                    dosage = dosage,
                    action = "DOSE_LOGGED",
                    timestamp = now
                )

                Handler(Looper.getMainLooper()).post {
                    Toast.makeText(context, "✓ $medName marked as taken!", Toast.LENGTH_SHORT).show()
                }
            }
            CareBridgeAlarmScheduler.ACTION_MED_SNOOZE -> {
                val instructions = intent.getStringExtra("instructions") ?: "Take as prescribed"
                CareBridgeAlarmScheduler.scheduleSnooze(
                    context = context,
                    medId = medId,
                    medName = medName,
                    dosage = dosage,
                    instructions = instructions,
                    minutes = 10
                )
                Handler(Looper.getMainLooper()).post {
                    Toast.makeText(context, "⏰ Snoozed $medName for 10 minutes", Toast.LENGTH_SHORT).show()
                }
            }
        }
    }
}
