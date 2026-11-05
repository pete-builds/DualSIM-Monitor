package com.petebuilds.dualsimmonitor

import com.petebuilds.dualsimmonitor.model.CarrierKind
import com.petebuilds.dualsimmonitor.model.Health
import com.petebuilds.dualsimmonitor.model.INVALID_SUB_ID
import com.petebuilds.dualsimmonitor.model.Indicator
import com.petebuilds.dualsimmonitor.model.InternetState
import com.petebuilds.dualsimmonitor.model.PermissionState
import com.petebuilds.dualsimmonitor.model.RawSnapshot
import com.petebuilds.dualsimmonitor.model.RegState
import com.petebuilds.dualsimmonitor.model.StateBuilder
import com.petebuilds.dualsimmonitor.model.SubRuntime
import com.petebuilds.dualsimmonitor.model.Transport
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class StateBuilderTest {
    private fun raw(active: Int?, default: Int = fi.subId) =
        RawSnapshot(granted, subs = listOf(redPocket, fi), activeDataSubId = active, defaultDataSubId = default)

    @Test fun activeFiShowsF() {
        val s = StateBuilder.build(raw(active = fi.subId), NoOverrides)
        assertEquals(Health.OK, s.health)
        assertEquals(Indicator.Sim('F', CarrierKind.GOOGLE_FI), s.indicator)
    }

    @Test fun switchingActiveSubscriptionChangesIndicator() {
        val before = StateBuilder.build(raw(active = fi.subId), NoOverrides)
        val after = StateBuilder.build(raw(active = redPocket.subId), NoOverrides)
        assertEquals(Indicator.Sim('F', CarrierKind.GOOGLE_FI), before.indicator)
        assertEquals(Indicator.Sim('A', CarrierKind.ATT), after.indicator)
    }

    @Test fun defaultIsNotMistakenForActive() {
        // Preferred SIM is Fi, but Android reports Red Pocket carrying data (automatic data switching).
        val s = StateBuilder.build(raw(active = redPocket.subId, default = fi.subId), NoOverrides)
        assertEquals("AT&T", s.activeData!!.friendlyName)
        assertEquals("Google Fi", s.defaultData!!.friendlyName)
        assertTrue(s.defaultDiffersFromActive)
        assertEquals('A', (s.indicator as Indicator.Sim).badge)
    }

    @Test fun noActiveDataDoesNotFallBackToDefault() {
        val s = StateBuilder.build(raw(active = INVALID_SUB_ID, default = fi.subId), NoOverrides)
        assertEquals(Health.NO_ACTIVE_DATA, s.health)
        assertEquals(Indicator.Unknown, s.indicator)
        assertNull(s.activeData)
        assertNotNull(s.defaultData)
    }

    @Test fun beforeFirstCallbackIsWaitingNotUnknownSim() {
        val s = StateBuilder.build(raw(active = null), NoOverrides)
        assertEquals(Health.WAITING, s.health)
        assertEquals(Indicator.Unknown, s.indicator)
    }

    @Test fun missingPhonePermissionIsReportedHonestly() {
        val s = StateBuilder.build(RawSnapshot(PermissionState(phoneState = false, notifications = true)), NoOverrides)
        assertEquals(Health.NEEDS_PHONE_PERMISSION, s.health)
        assertEquals(Indicator.Unknown, s.indicator)
        assertTrue(s.sims.isEmpty())
    }

    @Test fun singleSimDoesNotCrashAndStillIdentifies() {
        val s = StateBuilder.build(RawSnapshot(granted, subs = listOf(fi), activeDataSubId = fi.subId, defaultDataSubId = fi.subId), NoOverrides)
        assertEquals(1, s.sims.size)
        assertEquals(Health.OK, s.health)
        assertFalse(s.defaultDiffersFromActive)
    }

    @Test fun noSimsAtAll() {
        val s = StateBuilder.build(RawSnapshot(granted, activeDataSubId = INVALID_SUB_ID), NoOverrides)
        assertEquals(Health.NO_SIMS, s.health)
        assertEquals(Indicator.Unknown, s.indicator)
    }

    @Test fun activeIdOfUnknownSubscriptionIsUnknownNotGuessed() {
        val s = StateBuilder.build(raw(active = 42), NoOverrides)
        assertEquals(Health.NO_ACTIVE_DATA, s.health)
        assertEquals(Indicator.Unknown, s.indicator)
    }

    @Test fun friendlyNameAndBadgeOverrides() {
        val ov = MapOverrides(names = mapOf(fi.storageKey to "Fi Travel"), badges = mapOf(fi.storageKey to 'T'))
        val s = StateBuilder.build(raw(active = fi.subId), ov)
        assertEquals("Fi Travel", s.activeData!!.friendlyName)
        assertEquals(Indicator.Sim('T', CarrierKind.GOOGLE_FI), s.indicator)
    }

    @Test fun blankOverrideFallsBackToAutomaticName() {
        val s = StateBuilder.build(raw(active = fi.subId), MapOverrides(names = mapOf(fi.storageKey to "  ")))
        assertEquals("Google Fi", s.activeData!!.friendlyName)
    }

    @Test fun simsAreOrderedBySlotAndCarryRuntime() {
        val r = raw(active = fi.subId).copy(runtimes = mapOf(fi.subId to SubRuntime(RegState.IN_SERVICE, 3, "5G", true)))
        val s = StateBuilder.build(r, NoOverrides)
        assertEquals(listOf(fi.subId, redPocket.subId), s.sims.map { it.sub.subId })
        assertEquals(3, s.sims[0].runtime.signalLevel)
        assertEquals(SubRuntime(), s.sims[1].runtime)
    }

    @Test fun wifiTransportIsIndependentOfActiveDataSim() {
        val r = raw(active = fi.subId).copy(internet = InternetState(Transport.WIFI, validated = true))
        val s = StateBuilder.build(r, NoOverrides)
        assertEquals(Transport.WIFI, s.internet.transport)
        assertEquals(Indicator.Sim('F', CarrierKind.GOOGLE_FI), s.indicator)
    }
}
