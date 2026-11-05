package com.petebuilds.dualsimmonitor.telephony

import android.Manifest
import android.annotation.SuppressLint
import android.content.Context
import android.content.pm.PackageManager
import android.net.ConnectivityManager
import android.net.Network
import android.net.NetworkCapabilities
import android.net.TelephonyNetworkSpecifier
import android.telephony.ServiceState
import android.telephony.SignalStrength
import android.telephony.SubscriptionInfo
import android.telephony.SubscriptionManager
import android.telephony.TelephonyCallback
import android.telephony.TelephonyDisplayInfo
import android.telephony.TelephonyManager
import com.petebuilds.dualsimmonitor.data.Settings
import com.petebuilds.dualsimmonitor.model.DataSimState
import com.petebuilds.dualsimmonitor.model.INVALID_SUB_ID
import com.petebuilds.dualsimmonitor.model.InternetState
import com.petebuilds.dualsimmonitor.model.PermissionState
import com.petebuilds.dualsimmonitor.model.RawSnapshot
import com.petebuilds.dualsimmonitor.model.RegState
import com.petebuilds.dualsimmonitor.model.StateBuilder
import com.petebuilds.dualsimmonitor.model.SubInfo
import com.petebuilds.dualsimmonitor.model.SubRuntime
import com.petebuilds.dualsimmonitor.model.Transport
import java.util.concurrent.Executor
import java.util.concurrent.Executors
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow

/**
 * Event-driven view of the phone's SIMs. No polling: every update arrives from a platform callback
 * (active data subscription, subscription list, per-SIM service/signal/display/data state, default
 * network). Clients [acquire] and [release]; callbacks are registered only while someone holds a
 * reference, so the dashboard and tile cost nothing when the service is off.
 *
 * All mutable state is touched only on [executor] (single thread), and every callback is delivered
 * on it too, so there are no locks.
 */
class SimMonitor private constructor(context: Context) {
    private val app = context.applicationContext
    private val settings = Settings(app)
    private val executor: Executor = Executors.newSingleThreadExecutor { r -> Thread(r, "sim-monitor") }

    private val tm = app.getSystemService(TelephonyManager::class.java)
    private val sm = app.getSystemService(SubscriptionManager::class.java)
    private val cm = app.getSystemService(ConnectivityManager::class.java)

    private val _state = MutableStateFlow(StateBuilder.build(RawSnapshot(readPermissions()), settings))
    val state: StateFlow<DataSimState> = _state

    // Executor-confined.
    private var clients = 0
    private var raw = RawSnapshot(readPermissions())
    private var globalCallback: GlobalCallback? = null
    private var subsListener: SubscriptionManager.OnSubscriptionsChangedListener? = null
    private var netCallback: ConnectivityManager.NetworkCallback? = null
    private val subCallbacks = mutableMapOf<Int, Pair<TelephonyManager, SubCallback>>()

    fun acquire() = executor.execute {
        clients++
        if (clients == 1) start()
        reconcile()
    }

    fun release() = executor.execute {
        if (clients > 0 && --clients == 0) stop()
    }

    /** Re-read permissions and subscriptions, e.g. after the user returns from a permission prompt. */
    fun refresh() = executor.execute { if (clients > 0) reconcile() }

    /** Re-evaluate names and badges after the user edits them. Works even when no client is registered. */
    fun settingsChanged() = executor.execute { publish() }

    private fun start() {
        subsListener = object : SubscriptionManager.OnSubscriptionsChangedListener() {
            override fun onSubscriptionsChanged() = reconcile()
        }
        runCatching { sm.addOnSubscriptionsChangedListener(executor, subsListener!!) }

        netCallback = object : ConnectivityManager.NetworkCallback() {
            override fun onCapabilitiesChanged(network: Network, caps: NetworkCapabilities) {
                executor.execute { setInternet(caps.toInternetState()); }
            }

            override fun onLost(network: Network) {
                executor.execute { setInternet(InternetState(Transport.NONE)) }
            }
        }
        runCatching { cm.registerDefaultNetworkCallback(netCallback!!) }
        if (cm.activeNetwork == null) setInternet(InternetState(Transport.NONE))
    }

    private fun stop() {
        subsListener?.let { runCatching { sm.removeOnSubscriptionsChangedListener(it) } }
        subsListener = null
        netCallback?.let { runCatching { cm.unregisterNetworkCallback(it) } }
        netCallback = null
        globalCallback?.let { runCatching { tm.unregisterTelephonyCallback(it) } }
        globalCallback = null
        subCallbacks.values.forEach { (t, cb) -> runCatching { t.unregisterTelephonyCallback(cb) } }
        subCallbacks.clear()
        // Drop the volatile pieces so a later acquire never shows stale data as current.
        raw = RawSnapshot(readPermissions())
        publish()
    }

    /** Idempotent: brings registrations in line with current permissions and subscriptions. */
    private fun reconcile() {
        val perms = readPermissions()
        raw = raw.copy(permissions = perms)

        if (!perms.phoneState) {
            // Without READ_PHONE_STATE the platform withholds subscription details and callbacks.
            globalCallback?.let { runCatching { tm.unregisterTelephonyCallback(it) } }
            globalCallback = null
            subCallbacks.values.forEach { (t, cb) -> runCatching { t.unregisterTelephonyCallback(cb) } }
            subCallbacks.clear()
            raw = raw.copy(subs = emptyList(), runtimes = emptyMap(), activeDataSubId = null, defaultDataSubId = INVALID_SUB_ID)
            publish()
            return
        }

        if (globalCallback == null) {
            val cb = GlobalCallback()
            val ok = runCatching { tm.registerTelephonyCallback(executor, cb) }.isSuccess
            if (ok) globalCallback = cb
        }

        val subs = readSubs()
        val ids = subs.map { it.subId }.toSet()
        // Tear down callbacks for SIMs that went away (eSIM disabled/removed).
        subCallbacks.keys.filter { it !in ids }.forEach { id ->
            subCallbacks.remove(id)?.let { (t, cb) -> runCatching { t.unregisterTelephonyCallback(cb) } }
        }
        // Register for new ones.
        ids.filter { it !in subCallbacks }.forEach { id ->
            val perSub = tm.createForSubscriptionId(id)
            val cb = SubCallback(id)
            if (runCatching { perSub.registerTelephonyCallback(executor, cb) }.isSuccess) subCallbacks[id] = perSub to cb
        }
        raw = raw.copy(
            subs = subs,
            runtimes = raw.runtimes.filterKeys { it in ids },
            defaultDataSubId = SubscriptionManager.getDefaultDataSubscriptionId(),
        )
        publish()
    }

    private fun readSubs(): List<SubInfo> {
        val list: List<SubscriptionInfo> = try {
            sm.activeSubscriptionInfoList.orEmpty()
        } catch (_: SecurityException) {
            emptyList()
        }
        return list.map {
            SubInfo(
                subId = it.subscriptionId,
                slotIndex = it.simSlotIndex,
                displayName = it.displayName?.toString().orEmpty(),
                carrierName = it.carrierName?.toString().orEmpty(),
                carrierId = it.carrierId,
                mccMnc = it.mccString.orEmpty() + it.mncString.orEmpty(),
                isEmbedded = it.isEmbedded,
            )
        }
    }

    private fun setInternet(internet: InternetState) {
        raw = raw.copy(internet = internet)
        publish()
    }

    private fun updateRuntime(subId: Int, change: (SubRuntime) -> SubRuntime) {
        val current = raw.runtimes[subId] ?: SubRuntime()
        raw = raw.copy(runtimes = raw.runtimes + (subId to change(current)))
        publish()
    }

    private fun publish() {
        _state.value = StateBuilder.build(raw, settings)
    }

    private fun readPermissions() = PermissionState(
        phoneState = app.checkSelfPermission(Manifest.permission.READ_PHONE_STATE) == PackageManager.PERMISSION_GRANTED,
        notifications = app.checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED,
    )

    private fun NetworkCapabilities.toInternetState(): InternetState {
        val transport = when {
            hasTransport(NetworkCapabilities.TRANSPORT_WIFI) -> Transport.WIFI
            hasTransport(NetworkCapabilities.TRANSPORT_CELLULAR) -> Transport.CELLULAR
            hasTransport(NetworkCapabilities.TRANSPORT_ETHERNET) -> Transport.ETHERNET
            hasTransport(NetworkCapabilities.TRANSPORT_VPN) -> Transport.VPN
            else -> Transport.UNKNOWN
        }
        // Android may redact the subscription behind a network from unprivileged apps; null is normal.
        val sub = if (transport == Transport.CELLULAR) {
            (networkSpecifier as? TelephonyNetworkSpecifier)?.subscriptionId?.takeIf { it != INVALID_SUB_ID }
        } else {
            null
        }
        return InternetState(
            transport = transport,
            validated = hasCapability(NetworkCapabilities.NET_CAPABILITY_VALIDATED),
            cellularSubId = sub,
        )
    }

    private inner class GlobalCallback : TelephonyCallback(), TelephonyCallback.ActiveDataSubscriptionIdListener {
        override fun onActiveDataSubscriptionIdChanged(subId: Int) {
            raw = raw.copy(
                activeDataSubId = subId,
                defaultDataSubId = SubscriptionManager.getDefaultDataSubscriptionId(),
            )
            publish()
        }
    }

    private inner class SubCallback(private val subId: Int) : TelephonyCallback(),
        TelephonyCallback.ServiceStateListener,
        TelephonyCallback.SignalStrengthsListener,
        TelephonyCallback.DisplayInfoListener,
        TelephonyCallback.DataConnectionStateListener {

        override fun onServiceStateChanged(serviceState: ServiceState) {
            val reg = when (serviceState.state) {
                ServiceState.STATE_IN_SERVICE -> RegState.IN_SERVICE
                ServiceState.STATE_OUT_OF_SERVICE -> RegState.OUT_OF_SERVICE
                ServiceState.STATE_EMERGENCY_ONLY -> RegState.EMERGENCY_ONLY
                ServiceState.STATE_POWER_OFF -> RegState.POWER_OFF
                else -> RegState.UNKNOWN
            }
            updateRuntime(subId) { it.copy(regState = reg) }
        }

        override fun onSignalStrengthsChanged(signalStrength: SignalStrength) {
            updateRuntime(subId) { it.copy(signalLevel = signalStrength.level) }
        }

        override fun onDisplayInfoChanged(telephonyDisplayInfo: TelephonyDisplayInfo) {
            updateRuntime(subId) { it.copy(networkTech = TechLabel.from(telephonyDisplayInfo.networkType, telephonyDisplayInfo.overrideNetworkType)) }
        }

        override fun onDataConnectionStateChanged(state: Int, networkType: Int) {
            updateRuntime(subId) { it.copy(dataConnected = state == TelephonyManager.DATA_CONNECTED) }
        }
    }

    companion object {
        // Holds the application context only, so there is no Activity leak.
        @SuppressLint("StaticFieldLeak")
        @Volatile private var instance: SimMonitor? = null

        fun get(context: Context): SimMonitor =
            instance ?: synchronized(this) { instance ?: SimMonitor(context).also { instance = it } }
    }
}
