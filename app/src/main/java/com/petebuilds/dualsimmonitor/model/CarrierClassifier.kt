package com.petebuilds.dualsimmonitor.model

import java.util.Locale

enum class CarrierKind { GOOGLE_FI, ATT, OTHER }

/**
 * Maps a subscription to a known carrier. Uses Android's carrier id first (AOSP carrier list:
 * 1989 = Google Fi Wireless, 1187 = AT&T), then the carrier/display name, which also catches
 * MVNOs on those networks such as Red Pocket. Anything else is OTHER and gets a name from the user.
 */
object CarrierClassifier {
    private const val CARRIER_ID_GOOGLE_FI = 1989
    private const val CARRIER_ID_ATT = 1187

    private val fiName = Regex("""google\s*fi|project\s*fi""")
    private val attName = Regex("""at&t|\batt\b|red\s*pocket""")

    fun classify(sub: SubInfo): CarrierKind {
        when (sub.carrierId) {
            CARRIER_ID_GOOGLE_FI -> return CarrierKind.GOOGLE_FI
            CARRIER_ID_ATT -> return CarrierKind.ATT
        }
        val text = "${sub.carrierName} ${sub.displayName}".lowercase(Locale.ROOT)
        return when {
            fiName.containsMatchIn(text) -> CarrierKind.GOOGLE_FI
            attName.containsMatchIn(text) -> CarrierKind.ATT
            else -> CarrierKind.OTHER
        }
    }

    fun defaultName(sub: SubInfo, kind: CarrierKind): String = when (kind) {
        CarrierKind.GOOGLE_FI -> "Google Fi"
        CarrierKind.ATT -> "AT&T"
        CarrierKind.OTHER -> sub.displayName.ifBlank { sub.carrierName }.ifBlank { "SIM ${sub.slotIndex + 1}" }
    }

    /** Single uppercase letter for the status-bar icon. */
    fun defaultBadge(kind: CarrierKind, friendlyName: String): Char = when (kind) {
        CarrierKind.GOOGLE_FI -> 'F'
        CarrierKind.ATT -> 'A'
        CarrierKind.OTHER -> friendlyName.firstOrNull { it.isLetterOrDigit() }?.uppercaseChar() ?: '?'
    }
}

/** User-chosen overrides, stored locally. */
interface Overrides {
    fun nameFor(storageKey: String): String?
    fun badgeFor(storageKey: String): Char?
}
