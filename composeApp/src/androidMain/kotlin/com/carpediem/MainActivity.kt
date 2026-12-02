package com.carpediem

import android.Manifest
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import com.carpediem.reminders.AndroidNotificationPermissionBridge
import com.carpediem.voice.AndroidAudioPermissionBridge

class MainActivity : ComponentActivity() {

    private var pendingNotificationCallback: ((Boolean) -> Unit)? = null
    private var pendingAudioCallback: ((Boolean) -> Unit)? = null

    private val notificationPermissionLauncher =
        registerForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
            pendingNotificationCallback?.invoke(granted)
            pendingNotificationCallback = null
        }

    private val audioPermissionLauncher =
        registerForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
            pendingAudioCallback?.invoke(granted)
            pendingAudioCallback = null
        }

    override fun onCreate(savedInstanceState: Bundle?) {
        AndroidPlatformContext.init(this)
        AndroidNotificationPermissionBridge.attach { onResult ->
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                pendingNotificationCallback = onResult
                notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
            } else {
                onResult(true)
            }
        }
        AndroidAudioPermissionBridge.attach { onResult ->
            pendingAudioCallback = onResult
            audioPermissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
        }
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)
        setContent {
            CarpeDiemApp()
        }
    }

    override fun onDestroy() {
        AndroidNotificationPermissionBridge.detach()
        AndroidAudioPermissionBridge.detach()
        pendingNotificationCallback = null
        pendingAudioCallback = null
        super.onDestroy()
    }
}
