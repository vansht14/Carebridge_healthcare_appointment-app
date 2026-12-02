package com.carebridge.app

import android.app.Application
import com.carebridge.app.notifications.CareBridgeNotificationHelper

class CareBridgeApplication : Application() {
    override fun onCreate() {
        super.onCreate()
        // Register all notification channels on app startup
        CareBridgeNotificationHelper.createNotificationChannels(this)
    }
}
