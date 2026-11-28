package com.carpediem

import android.Manifest
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import com.carpediem.reminders.AndroidNotificationPermissionBridge

class MainActivity : ComponentActivity() {

    private var pendingPermissionCallback: ((Boolean) -> Unit)? = null

    private val notificationPermissionLauncher =
        registerForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
            pendingPermissionCallback?.invoke(granted)
            pendingPermissionCallback = null
        }

    override fun onCreate(savedInstanceState: Bundle?) {
        AndroidPlatformContext.init(this)
        AndroidNotificationPermissionBridge.attach { onResult ->
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                pendingPermissionCallback = onResult
                notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
            } else {
                onResult(true)
            }
        }
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)
        setContent {
            CarpeDiemApp()
        }
    }

    override fun onDestroy() {
        AndroidNotificationPermissionBridge.detach()
        pendingPermissionCallback = null
        super.onDestroy()
    }
}
