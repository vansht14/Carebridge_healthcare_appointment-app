package com.carebridge.app

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.core.content.ContextCompat
import com.carebridge.app.notifications.CareBridgeNotificationHelper

class MainActivity : ComponentActivity() {

    private val viewModel: SingleCareBridgeViewModel by viewModels()

    // Android 13+ (API 33+) Runtime Notification Permission Launcher
    private val requestNotificationPermissionLauncher =
        registerForActivityResult(ActivityResultContracts.RequestPermission()) { isGranted ->
            // Notification permission granted or denied
        }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        // Initialize all notification channels (Medications, Urgent Triage, Caregiver)
        CareBridgeNotificationHelper.createNotificationChannels(this)

        // Request POST_NOTIFICATIONS permission
        checkAndRequestNotificationPermission()

        setContent {
            CareBridgeSingleAppRoot(vm = viewModel)
        }
    }

    private fun checkAndRequestNotificationPermission() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            val permissionStatus = ContextCompat.checkSelfPermission(
                this,
                Manifest.permission.POST_NOTIFICATIONS
            )
            if (permissionStatus != PackageManager.PERMISSION_GRANTED) {
                requestNotificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
            }
        }
    }
}
