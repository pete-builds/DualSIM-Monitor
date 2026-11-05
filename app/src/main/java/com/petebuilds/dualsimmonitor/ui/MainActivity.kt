package com.petebuilds.dualsimmonitor.ui

import android.Manifest
import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.provider.Settings as AndroidSettings
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.petebuilds.dualsimmonitor.data.Settings
import com.petebuilds.dualsimmonitor.service.DataSimService
import com.petebuilds.dualsimmonitor.telephony.SimMonitor

class MainActivity : ComponentActivity() {
    private lateinit var monitor: SimMonitor
    private lateinit var settings: Settings

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        monitor = SimMonitor.get(this)
        settings = Settings(this)

        setContent {
            DualSimTheme {
                val state by monitor.state.collectAsStateWithLifecycle()
                var enabled by remember { mutableStateOf(settings.monitoringEnabled) }
                var asked by remember { mutableStateOf(false) }

                val launcher = rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) {
                    asked = true
                    monitor.refresh()
                    if (enabled) DataSimService.start(this)
                }

                DashboardScreen(
                    state = state,
                    monitoringEnabled = enabled,
                    permissionAsked = asked,
                    onRequestPermissions = {
                        launcher.launch(arrayOf(Manifest.permission.READ_PHONE_STATE, Manifest.permission.POST_NOTIFICATIONS))
                    },
                    onOpenAppSettings = {
                        startActivity(
                            Intent(AndroidSettings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.fromParts("package", packageName, null)),
                        )
                    },
                    onToggleMonitoring = { on ->
                        enabled = on
                        settings.monitoringEnabled = on
                        if (on) DataSimService.start(this) else DataSimService.stop(this)
                    },
                    onOpenMobileSettings = {
                        runCatching { startActivity(Intent(AndroidSettings.ACTION_NETWORK_OPERATOR_SETTINGS)) }
                            .onFailure { startActivity(Intent(AndroidSettings.ACTION_WIRELESS_SETTINGS)) }
                    },
                    onRename = { key, name, badge ->
                        settings.setOverrides(key, name, badge)
                        monitor.settingsChanged()
                    },
                )
            }
        }
    }

    override fun onStart() {
        super.onStart()
        monitor.acquire()
    }

    override fun onResume() {
        super.onResume()
        monitor.refresh()
        // Foreground, so starting the service is always permitted. Covers first run and post-grant.
        if (settings.monitoringEnabled) DataSimService.start(this)
    }

    override fun onStop() {
        monitor.release()
        super.onStop()
    }
}
