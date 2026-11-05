package com.petebuilds.dualsimmonitor.model

/** Plain-text wording shared by the notification, tile and dashboard. Pure, so it is unit-tested. */
object Describe {
    fun title(s: DataSimState): String = when (s.health) {
        Health.NEEDS_PHONE_PERMISSION -> "Allow phone state to identify SIMs"
        Health.NO_SIMS -> "No active SIM found"
        Health.WAITING -> "Checking data SIM…"
        Health.NO_ACTIVE_DATA -> "No SIM is carrying mobile data"
        Health.OK -> {
            val a = s.activeData!!
            "Data SIM: ${a.friendlyName}" + (a.runtime.networkTech?.let { " · $it" } ?: "")
        }
    }

    /** Short label for the tile subtitle. */
    fun tileLabel(s: DataSimState): String = when (s.health) {
        Health.NEEDS_PHONE_PERMISSION -> "Permission needed"
        Health.NO_SIMS -> "No SIM"
        Health.WAITING -> "Checking…"
        Health.NO_ACTIVE_DATA -> "None active"
        Health.OK -> s.activeData!!.friendlyName
    }

    fun internetLine(s: DataSimState): String {
        val i = s.internet
        val base = when (i.transport) {
            Transport.WIFI -> "Internet: Wi-Fi"
            Transport.CELLULAR -> "Internet: cellular" + (s.activeData?.let { " (${it.friendlyName})" } ?: "")
            Transport.ETHERNET -> "Internet: Ethernet"
            Transport.VPN -> "Internet: VPN"
            Transport.NONE -> "Internet: not connected"
            Transport.UNKNOWN -> "Internet: unknown"
        }
        return if (i.validated == false && i.transport != Transport.NONE) "$base, no internet access" else base
    }

    fun regLabel(r: RegState): String = when (r) {
        RegState.IN_SERVICE -> "Registered"
        RegState.OUT_OF_SERVICE -> "No service"
        RegState.EMERGENCY_ONLY -> "Emergency calls only"
        RegState.POWER_OFF -> "Radio off"
        RegState.UNKNOWN -> "Unknown"
    }

    fun signalLabel(level: Int?): String = level?.let { "$it/4" } ?: "n/a"

    /** Role of this SIM for mobile data, keeping "in use" and "preferred" distinct. */
    fun dataRole(sim: SimState): String = when {
        sim.isActiveData && sim.isDefaultData -> "Carrying data (preferred)"
        sim.isActiveData -> "Carrying data (not the preferred SIM)"
        sim.isDefaultData -> "Preferred for data, not in use now"
        else -> "Not used for data"
    }

    fun simLine(sim: SimState): String {
        val parts = buildList {
            add(regLabel(sim.runtime.regState).lowercase().replaceFirstChar { it.uppercase() })
            add("signal ${signalLabel(sim.runtime.signalLevel)}")
            sim.runtime.networkTech?.let { add(it) }
        }
        val marker = when {
            sim.isActiveData -> " ●"
            else -> ""
        }
        return "${sim.friendlyName}$marker: ${parts.joinToString(", ")}"
    }

    fun expanded(s: DataSimState): String = buildString {
        append(internetLine(s))
        s.sims.forEach { append('\n').append(simLine(it)) }
        if (s.defaultDiffersFromActive) {
            append("\nPreferred data SIM: ${s.defaultData!!.friendlyName}")
        }
    }
}
