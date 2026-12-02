package com.carebridge.app.notifications

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.util.Log
import com.carebridge.app.data.CareBridgeDatabase

class BootReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent) {
        val action = intent.action
        if (action == Intent.ACTION_BOOT_COMPLETED ||
            action == Intent.ACTION_MY_PACKAGE_REPLACED ||
            action == "android.intent.action.QUICKBOOT_POWERON"
        ) {
            Log.d("CareBridgeBoot", "Device reboot detected: restoring all scheduled medication alarms")
            try {
                val db = CareBridgeDatabase.getInstance(context)
                val meds = db.getAllMedications()
                meds.filter { !it.isAsNeeded && it.scheduledTimes.isNotEmpty() }.forEach { med ->
                    CareBridgeAlarmScheduler.scheduleMedicationReminders(context, med)
                }
            } catch (e: Exception) {
                Log.e("CareBridgeBoot", "Failed to restore alarms after boot: ${e.message}")
            }
        }
    }
}
