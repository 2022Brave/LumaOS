package com.luma.shared.carlink

import org.junit.Assert.*
import org.junit.Test
class CarReconnectPolicyTest{
    @Test fun initialAndRecoveryWindowsAreBounded(){
        val w=CarRetryWindow(1000)
        assertFalse(w.authorized);assertEquals(120000L,w.remaining(1000))
        assertEquals(0L,w.remaining(121000))
        w.ready();assertTrue(w.authorized);assertTrue(w.connected)
        w.lost(1000000);assertEquals(600000L,w.remaining(1000000))
        w.lost(1200000);assertEquals(400000L,w.remaining(1200000))
        assertEquals(0L,w.remaining(1600000))
        w.ready();w.lost(1700000);assertEquals(600000L,w.remaining(1700000))
    }
    @Test fun repeatedFailuresAreRateLimited(){
        assertEquals(1000L,carRetryDelay(0));assertEquals(8000L,carRetryDelay(3));assertEquals(15000L,carRetryDelay(100))
    }
    @Test fun relaySourceSwitchBreaksContinuity(){
        val a=CarTripAccumulator(0)
        val s=ObdSnapshot(true,false,setOf(0x0D,0x5E),listOf(CarReading(0x0D,36f,0),CarReading(0x5E,3.6f,0)))
        a.observe(s,1000,0);a.observe(s.copy(relayed=true),2000,0);a.observe(s.copy(relayed=true),3000,0)
        a.observe(ObdSnapshot(false,true,emptySet(),emptyList()),4000,0)
        a.observe(s,5000,0);a.observe(s,6000,0)
        assertEquals(2000L,a.snapshot(6000).commonCoverageMs)
    }
    @Test fun recoveryDoesNotIntegrateAcrossDisconnectedIntervals(){
        val a=CarTripAccumulator(0)
        val s=ObdSnapshot(true,false,setOf(0x0D,0x5E),listOf(CarReading(0x0D,36f,0),CarReading(0x5E,3.6f,0)))
        a.observe(s,1000,0);a.observe(s,2000,0);a.breakContinuity()
        a.observe(s,3000,0);a.observe(s,4000,0)
        val t=a.snapshot(4000)
        assertEquals(2000L,t.commonCoverageMs)
        assertEquals(0.02,t.distanceKm,0.00001)
        assertEquals(0.002,t.fuelLitres,0.00001)
    }
}
