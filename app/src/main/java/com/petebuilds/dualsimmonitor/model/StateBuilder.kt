package com.petebuilds.dualsimmonitor.model

/** One SIM as shown on the dashboard, notification and tile. */
data class SimState(
    val sub: SubInfo,
    val kind: CarrierKind,
    val friendlyName: String,
    val badge: Char,
    val runtime: SubRuntime,
    /** The user's preferred data SIM in Settings. Not necessarily carrying data. */
    val isDefaultData: Boolean,
    /** Android says this SIM is currently the one cellular data runs on. */
    val isActiveData: Boolean,
)

/** What the status-bar icon shows. */
sealed interface Indicator {
    data class Sim(val badge: Char, val kind: CarrierKind) : Indicator
    data object Unknown : Indicator
}

enum class Health {
    /** Everything needed was readable. */
    OK,
    /** READ_PHONE_STATE missing: SIMs cannot be identified. */
    NEEDS_PHONE_PERMISSION,
    /** Permission present but no subscriptions reported (no active SIM, airplane mode, etc). */
    NO_SIMS,
    /** Permission present, SIMs known, but Android reports no active data subscription. */
    NO_ACTIVE_DATA,
    /** Waiting for the first callback. */
    WAITING,
}

data class DataSimState(
    val health: Health,
    val sims: List<SimState>,
    val activeData: SimState?,
    val defaultData: SimState?,
    val internet: InternetState,
    val indicator: Indicator,
    val permissions: PermissionState,
) {
    /** True when the preferred SIM and the SIM actually carrying data differ (e.g. automatic data switching). */
    val defaultDiffersFromActive: Boolean
        get() = activeData != null && defaultData != null && activeData.sub.subId != defaultData.sub.subId
}

object StateBuilder {
    fun build(raw: RawSnapshot, overrides: Overrides): DataSimState {
        val sims = raw.subs.sortedBy { it.slotIndex }.map { sub ->
            val kind = CarrierClassifier.classify(sub)
            val name = overrides.nameFor(sub.storageKey)?.takeIf { it.isNotBlank() }
                ?: CarrierClassifier.defaultName(sub, kind)
            val badge = overrides.badgeFor(sub.storageKey) ?: CarrierClassifier.defaultBadge(kind, name)
            SimState(
                sub = sub,
                kind = kind,
                friendlyName = name,
                badge = badge,
                runtime = raw.runtimes[sub.subId] ?: SubRuntime(),
                isDefaultData = sub.subId == raw.defaultDataSubId,
                isActiveData = raw.activeDataSubId != null && sub.subId == raw.activeDataSubId,
            )
        }
        val active = sims.firstOrNull { it.isActiveData }
        val default = sims.firstOrNull { it.isDefaultData }

        val health = when {
            !raw.permissions.phoneState -> Health.NEEDS_PHONE_PERMISSION
            sims.isEmpty() -> Health.NO_SIMS
            raw.activeDataSubId == null -> Health.WAITING
            active == null -> Health.NO_ACTIVE_DATA
            else -> Health.OK
        }
        // The icon follows the ACTIVE data subscription only. It never falls back to the default,
        // because "preferred" and "in use" are different facts and the icon must not blur them.
        val indicator = active?.let { Indicator.Sim(it.badge, it.kind) } ?: Indicator.Unknown

        return DataSimState(health, sims, active, default, raw.internet, indicator, raw.permissions)
    }
}
