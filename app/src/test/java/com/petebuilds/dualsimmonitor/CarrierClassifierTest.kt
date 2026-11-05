package com.petebuilds.dualsimmonitor

import com.petebuilds.dualsimmonitor.model.CarrierClassifier
import com.petebuilds.dualsimmonitor.model.CarrierKind
import org.junit.Assert.assertEquals
import org.junit.Test

class CarrierClassifierTest {
    @Test fun fiByCarrierId() = assertEquals(CarrierKind.GOOGLE_FI, CarrierClassifier.classify(fi.copy(carrierName = "x", displayName = "x")))

    @Test fun attByCarrierId() = assertEquals(CarrierKind.ATT, CarrierClassifier.classify(redPocket.copy(carrierId = 1187, carrierName = "x", displayName = "x")))

    @Test fun redPocketByName() = assertEquals(CarrierKind.ATT, CarrierClassifier.classify(redPocket))

    @Test fun attNameWithAmpersand() = assertEquals(CarrierKind.ATT, CarrierClassifier.classify(redPocket.copy(carrierName = "AT&T", displayName = "Work line")))

    @Test fun fiByNameWhenIdUnknown() = assertEquals(CarrierKind.GOOGLE_FI, CarrierClassifier.classify(fi.copy(carrierId = -1)))

    @Test fun unknownCarrierIsOther() = assertEquals(CarrierKind.OTHER, CarrierClassifier.classify(redPocket.copy(carrierName = "Mint", displayName = "Mint")))

    @Test fun wordsContainingAttDoNotMatch() = assertEquals(CarrierKind.OTHER, CarrierClassifier.classify(redPocket.copy(carrierName = "Battery Mobile", displayName = "Battery Mobile")))

    @Test fun badges() {
        assertEquals('F', CarrierClassifier.defaultBadge(CarrierKind.GOOGLE_FI, "Anything"))
        assertEquals('A', CarrierClassifier.defaultBadge(CarrierKind.ATT, "Anything"))
        assertEquals('M', CarrierClassifier.defaultBadge(CarrierKind.OTHER, "mint"))
        assertEquals('?', CarrierClassifier.defaultBadge(CarrierKind.OTHER, "  "))
    }

    @Test fun storageKeyIgnoresSubscriptionIdAndUserEditableName() {
        val renamed = fi.copy(subId = 99, displayName = "My SIM")
        assertEquals(fi.storageKey, renamed.storageKey)
    }
}
