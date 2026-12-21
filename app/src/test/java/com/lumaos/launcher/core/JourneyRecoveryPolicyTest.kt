package com.lumaos.launcher.core

import org.junit.Assert.*
import org.junit.Test

class JourneyRecoveryPolicyTest{
    private val fix=Fix(Coordinates(30.0,78.0),5f,40f,1_000L,0f)

    @Test fun manualTakeoverCanCancelAtEveryPhase(){
        for(phase in 0..2){
            val gate=JourneyRecoveryGate()
            gate.request()
            if(phase>0)gate.started()
            if(phase==2)gate.finished(1000L,false)
            assertTrue(gate.pending)
            gate.cancel()
            assertFalse(gate.pending)
            assertFalse(gate.shouldAttempt(true,false,true,false,fix.copy(receivedAtMs=40000L),40000L))
        }
    }

    @Test fun restartNeedsRecordServiceAndFreshMeasuredFix(){
        val gate=JourneyRecoveryGate();gate.request()
        assertFalse(gate.shouldAttempt(false,false,true,false,fix,1_000L))
        assertFalse(gate.shouldAttempt(true,true,true,false,fix,1_000L))
        assertFalse(gate.shouldAttempt(true,false,false,false,fix,1_000L))
        assertFalse(gate.shouldAttempt(true,false,true,true,fix,1_000L))
        assertFalse(gate.shouldAttempt(true,false,true,false,fix,12_000L))
        assertTrue(gate.shouldAttempt(true,false,true,false,fix,1_000L))
    }

    @Test fun failuresBackOffAndSuccessOrCancelStopsRecovery(){
        val gate=JourneyRecoveryGate();gate.request();gate.started()
        assertFalse(gate.shouldAttempt(true,false,true,false,fix.copy(receivedAtMs=2_000L),2_000L))
        gate.finished(2_000L,false)
        assertFalse(gate.shouldAttempt(true,false,true,false,fix.copy(receivedAtMs=31_999L),31_999L))
        assertTrue(gate.shouldAttempt(true,false,true,false,fix.copy(receivedAtMs=32_000L),32_000L))
        gate.started();gate.finished(32_000L,true)
        assertFalse(gate.shouldAttempt(true,false,true,false,fix.copy(receivedAtMs=33_000L),33_000L))
        gate.request();gate.cancel()
        assertFalse(gate.shouldAttempt(true,false,true,false,fix.copy(receivedAtMs=34_000L),34_000L))
    }
}
