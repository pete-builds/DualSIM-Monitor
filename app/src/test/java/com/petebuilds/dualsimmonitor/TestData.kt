package com.petebuilds.dualsimmonitor

import com.petebuilds.dualsimmonitor.model.Overrides
import com.petebuilds.dualsimmonitor.model.PermissionState
import com.petebuilds.dualsimmonitor.model.SubInfo

val fi = SubInfo(subId = 3, slotIndex = 0, displayName = "Google Fi", carrierName = "Google Fi Wireless", carrierId = 1989, mccMnc = "310260", isEmbedded = true)
val redPocket = SubInfo(subId = 5, slotIndex = 1, displayName = "Red Pocket", carrierName = "Red Pocket", carrierId = -1, mccMnc = "310410", isEmbedded = true)
val granted = PermissionState(phoneState = true, notifications = true)

object NoOverrides : Overrides {
    override fun nameFor(storageKey: String): String? = null
    override fun badgeFor(storageKey: String): Char? = null
}

class MapOverrides(private val names: Map<String, String> = emptyMap(), private val badges: Map<String, Char> = emptyMap()) : Overrides {
    override fun nameFor(storageKey: String) = names[storageKey]
    override fun badgeFor(storageKey: String) = badges[storageKey]
}
