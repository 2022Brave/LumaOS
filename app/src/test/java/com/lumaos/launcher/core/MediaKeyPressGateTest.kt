package com.lumaos.launcher.core
import org.junit.Assert.*
import org.junit.Test
class MediaKeyPressGateTest{
    @Test fun successfulKeyPressIsDispatchedExactlyOnce(){
        val gate=MediaKeyPressGate();var count=0
        assertTrue(gate.down(4,87,0){count++;true})
        assertTrue(gate.down(4,87,1){count++;true})
        assertFalse(gate.up(5,87));assertTrue(gate.up(4,87))
        assertFalse(gate.up(4,87));assertEquals(1,count)
        assertTrue(gate.down(4,87,0){count++;true});assertEquals(2,count)
    }
    @Test fun newDownTimestampRecoversFromMissingRelease(){
        val gate=MediaKeyPressGate();var count=0
        assertTrue(gate.down(4,87,0,1000L){count++;true})
        assertTrue(gate.down(4,87,1,1000L){count++;true})
        assertTrue(gate.down(4,87,0,1800L){count++;true})
        assertEquals(2,count)
    }
    @Test fun delayedReleaseAndDuplicateDownCannotDisruptNewAcceptedPress(){
        val gate=MediaKeyPressGate();var count=0
        assertTrue(gate.down(4,87,0,1000L){count++;true})
        assertTrue(gate.down(4,87,0,1800L){count++;true})
        assertTrue(gate.up(4,87,1000L))
        assertTrue(gate.down(4,87,1,1800L){count++;true})
        assertTrue(gate.up(4,87,1800L))
        assertTrue(gate.down(4,87,0,1800L){count++;true})
        assertEquals(2,count)
        assertFalse(gate.up(4,87,999L))
        gate.clear()
        assertFalse(gate.up(4,87,1800L))
    }
    @Test fun rejectedOrRepeatedOrphanIsNotConsumed(){
        val gate=MediaKeyPressGate()
        assertFalse(gate.down(1,88,0){false})
        assertFalse(gate.up(1,88));assertFalse(gate.down(1,88,1){error("must not send")})
        assertFalse(PhoneLinkPolicy.supportsMediaCommand("pause",false))
        assertTrue(PhoneLinkPolicy.supportsMediaCommand("pause",true))
        assertTrue(PhoneLinkPolicy.supportsMediaCommand("next",false))
        assertFalse(PhoneLinkPolicy.supportsMediaCommand("arbitrary",true))
    }
}
