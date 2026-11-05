package com.petebuilds.dualsimmonitor.service

import android.app.ForegroundServiceStartNotAllowedException
import android.app.NotificationManager
import android.app.Service
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.IBinder
import android.service.quicksettings.TileService
import com.petebuilds.dualsimmonitor.data.Settings
import com.petebuilds.dualsimmonitor.notify.NotificationPresenter
import com.petebuilds.dualsimmonitor.telephony.SimMonitor
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.collect
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch

/**
 * Hosts the persistent notification. A foreground service of type specialUse is the only way to keep
 * telephony callbacks alive when the app is not on screen; it is started by the user (dashboard
 * switch), by BOOT_COMPLETED / app update (both permitted for specialUse), and never from the
 * background otherwise.
 */
class DataSimService : Service() {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private lateinit var monitor: SimMonitor

    override fun onCreate() {
        super.onCreate()
        NotificationPresenter.ensureChannel(this)
        monitor = SimMonitor.get(this)
        startForeground(
            NotificationPresenter.NOTIFICATION_ID,
            NotificationPresenter.build(this, monitor.state.value),
            ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE,
        )
        monitor.acquire()
        val nm = getSystemService(NotificationManager::class.java)
        scope.launch {
            // Only re-post when what the user would see actually changes. StateFlow already
            // dedupes equal states; the extra map avoids re-posting for unrelated field churn.
            monitor.state.map { NotificationPresenter.build(this@DataSimService, it) to it.indicator }
                .distinctUntilChanged { a, b -> a.first.extras.toString() == b.first.extras.toString() && a.second == b.second }
                .collect { (notification, _) ->
                    nm.notify(NotificationPresenter.NOTIFICATION_ID, notification)
                    // Ask the system to refresh the Quick Settings tile even if the panel is closed.
                    runCatching {
                        TileService.requestListeningState(this@DataSimService, ComponentName(this@DataSimService, DataSimTileService::class.java))
                    }
                }
        }
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (intent?.action == ACTION_STOP) {
            stopSelf()
            return START_NOT_STICKY
        }
        return START_STICKY
    }

    override fun onDestroy() {
        scope.cancel()
        monitor.release()
        super.onDestroy()
    }

    override fun onBind(intent: Intent?): IBinder? = null

    companion object {
        const val ACTION_STOP = "com.petebuilds.dualsimmonitor.STOP"

        /** Starts the service if the user wants it. Returns false if Android refused. */
        fun start(context: Context): Boolean {
            if (!Settings(context).monitoringEnabled) return false
            return try {
                context.startForegroundService(Intent(context, DataSimService::class.java))
                true
            } catch (_: ForegroundServiceStartNotAllowedException) {
                false
            } catch (_: SecurityException) {
                false
            }
        }

        fun stop(context: Context) {
            context.stopService(Intent(context, DataSimService::class.java))
        }
    }
}
