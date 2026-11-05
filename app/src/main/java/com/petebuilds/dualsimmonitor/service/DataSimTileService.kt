package com.petebuilds.dualsimmonitor.service

import android.app.PendingIntent
import android.content.Intent
import android.graphics.drawable.Icon
import android.service.quicksettings.Tile
import android.service.quicksettings.TileService
import com.petebuilds.dualsimmonitor.R
import com.petebuilds.dualsimmonitor.model.Describe
import com.petebuilds.dualsimmonitor.model.Health
import com.petebuilds.dualsimmonitor.model.Indicator
import com.petebuilds.dualsimmonitor.telephony.SimMonitor
import com.petebuilds.dualsimmonitor.ui.MainActivity
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch

/** "Data SIM" tile. Listens only while the Quick Settings panel is visible (or the service pokes it). */
class DataSimTileService : TileService() {
    private var scope: CoroutineScope? = null
    private lateinit var monitor: SimMonitor

    override fun onStartListening() {
        monitor = SimMonitor.get(this)
        monitor.acquire()
        val s = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
        scope = s
        s.launch { monitor.state.collect { render(it) } }
    }

    override fun onStopListening() {
        scope?.cancel()
        scope = null
        monitor.release()
    }

    private fun render(state: com.petebuilds.dualsimmonitor.model.DataSimState) {
        val tile = qsTile ?: return
        tile.label = "Data SIM"
        tile.subtitle = Describe.tileLabel(state)
        tile.state = if (state.health == Health.OK) Tile.STATE_ACTIVE else Tile.STATE_INACTIVE
        tile.icon = when (val i = state.indicator) {
            is Indicator.Sim -> when (i.badge) {
                'F' -> Icon.createWithResource(this, R.drawable.ic_sim_f)
                'A' -> Icon.createWithResource(this, R.drawable.ic_sim_a)
                else -> Icon.createWithResource(this, R.drawable.ic_sim_generic)
            }
            Indicator.Unknown -> Icon.createWithResource(this, R.drawable.ic_sim_unknown)
        }
        tile.updateTile()
    }

    override fun onClick() {
        // Opens the dashboard. The dashboard has a button for the system SIM settings; this app cannot
        // switch the data SIM itself, since Android offers no unprivileged API for that.
        val intent = Intent(this, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        startActivityAndCollapse(
            PendingIntent.getActivity(this, 2, intent, PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT),
        )
    }
}
