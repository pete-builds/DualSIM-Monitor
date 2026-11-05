package com.petebuilds.dualsimmonitor

import com.petebuilds.dualsimmonitor.model.Describe
import com.petebuilds.dualsimmonitor.model.INVALID_SUB_ID
import com.petebuilds.dualsimmonitor.model.InternetState
import com.petebuilds.dualsimmonitor.model.PermissionState
import com.petebuilds.dualsimmonitor.model.RawSnapshot
import com.petebuilds.dualsimmonitor.model.RegState
import com.petebuilds.dualsimmonitor.model.StateBuilder
import com.petebuilds.dualsimmonitor.model.SubRuntime
import com.petebuilds.dualsimmonitor.model.Transport
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class DescribeTest {
    private fun state(active: Int? = fi.subId, default: Int = fi.subId, net: InternetState = InternetState(Transport.CELLULAR, true)) =
        StateBuilder.build(
            RawSnapshot(
                granted, listOf(fi, redPocket),
                runtimes = mapOf(fi.subId to SubRuntime(RegState.IN_SERVICE, 4, "5G", true)),
                defaultDataSubId = default, activeDataSubId = active, internet = net,
            ),
            NoOverrides,
        )

    @Test fun titleIncludesCarrierAndTech() = assertEquals("Data SIM: Google Fi · 5G", Describe.title(state()))

    @Test fun internetLineNamesTheSimOnCellular() = assertEquals("Internet: cellular (Google Fi)", Describe.internetLine(state()))

    @Test fun wifiIsDistinctFromDataSim() {
        val s = state(net = InternetState(Transport.WIFI, true))
        assertEquals("Internet: Wi-Fi", Describe.internetLine(s))
        assertTrue(Describe.title(s).contains("Google Fi"))
    }

    @Test fun unvalidatedNetworkIsFlagged() =
        assertEquals("Internet: Wi-Fi, no internet access", Describe.internetLine(state(net = InternetState(Transport.WIFI, false))))

    @Test fun notConnected() = assertEquals("Internet: not connected", Describe.internetLine(state(net = InternetState(Transport.NONE))))

    @Test fun roleKeepsPreferredAndActiveApart() {
        val s = state(active = redPocket.subId, default = fi.subId)
        assertEquals("Preferred for data, not in use now", Describe.dataRole(s.sims.first { it.sub.subId == fi.subId }))
        assertEquals("Carrying data (not the preferred SIM)", Describe.dataRole(s.sims.first { it.sub.subId == redPocket.subId }))
    }

    @Test fun expandedMentionsPreferredWhenDifferent() {
        assertTrue(Describe.expanded(state(active = redPocket.subId, default = fi.subId)).contains("Preferred data SIM: Google Fi"))
    }

    @Test fun missingValuesAreStatedNotInvented() {
        val line = Describe.simLine(state().sims.first { it.sub.subId == redPocket.subId })
        assertEquals("AT&T: Unknown, signal n/a", line)
    }

    @Test fun titlesForUnavailableStates() {
        val noPerm = StateBuilder.build(RawSnapshot(PermissionState(false, true)), NoOverrides)
        assertEquals("Allow phone state to identify SIMs", Describe.title(noPerm))
        val none = StateBuilder.build(RawSnapshot(granted, listOf(fi), activeDataSubId = INVALID_SUB_ID), NoOverrides)
        assertEquals("No SIM is carrying mobile data", Describe.title(none))
    }
}
