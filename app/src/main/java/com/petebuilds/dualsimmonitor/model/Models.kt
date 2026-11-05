package com.petebuilds.dualsimmonitor.model

/** Android's SubscriptionManager.INVALID_SUBSCRIPTION_ID, duplicated so this package stays JVM-testable. */
const val INVALID_SUB_ID = -1

/** A subscription as reported by SubscriptionManager. Only the fields we use. */
data class SubInfo(
    val subId: Int,
    val slotIndex: Int,
    val displayName: String,
    val carrierName: String,
    val carrierId: Int,
    val mccMnc: String,
    val isEmbedded: Boolean,
) {
    /**
     * Key for locally stored friendly names. Built from network-provided fields, not the user-editable
     * display name and not the subscription id (which changes if an eSIM is removed and re-added).
     */
    val storageKey: String get() = "$mccMnc|$carrierId|$carrierName"
}

enum class RegState { IN_SERVICE, OUT_OF_SERVICE, EMERGENCY_ONLY, POWER_OFF, UNKNOWN }

/** Live per-subscription telephony state. Null fields mean Android did not report the value. */
data class SubRuntime(
    val regState: RegState = RegState.UNKNOWN,
    /** 0..4 as from SignalStrength.getLevel(), or null if unavailable. */
    val signalLevel: Int? = null,
    /** Display label such as "5G", "5G+", "LTE", or null. */
    val networkTech: String? = null,
    /** DataConnectionState CONNECTED for this subscription, null if not reported. */
    val dataConnected: Boolean? = null,
)

enum class Transport { WIFI, CELLULAR, ETHERNET, VPN, NONE, UNKNOWN }

/** What the default (internet-carrying) network is right now. */
data class InternetState(
    val transport: Transport = Transport.UNKNOWN,
    /** NET_CAPABILITY_VALIDATED: Android verified the network reaches the internet. */
    val validated: Boolean? = null,
    /** Subscription behind a cellular default network, only when Android exposes it. Usually null. */
    val cellularSubId: Int? = null,
)

data class PermissionState(
    val phoneState: Boolean,
    val notifications: Boolean,
)

/** Everything the monitor has read from the platform, before interpretation. */
data class RawSnapshot(
    val permissions: PermissionState,
    val subs: List<SubInfo> = emptyList(),
    val runtimes: Map<Int, SubRuntime> = emptyMap(),
    /** SubscriptionManager.getDefaultDataSubscriptionId(): the user's preferred data SIM. */
    val defaultDataSubId: Int = INVALID_SUB_ID,
    /** From ActiveDataSubscriptionIdListener. Null until the first callback arrives. */
    val activeDataSubId: Int? = null,
    val internet: InternetState = InternetState(),
)
