package com.lumaos.launcher.core

import org.junit.Assert.*
import org.junit.Test

class OpenNavigationPolicyTest{
    @Test fun locationMustBeFreshAccurateAndMonotonic(){
        val now=30_000_000_000L
        assertTrue(openFixUsable(28.0,77.0,15f,now-1_000_000_000L,now))
        assertFalse(openFixUsable(28.0,77.0,15f,now-11_000_000_000L,now))
        assertFalse(openFixUsable(28.0,77.0,15f,now+1,now))
        assertFalse(openFixUsable(28.0,77.0,51f,now,now))
        assertFalse(openFixUsable(Double.NaN,77.0,5f,now,now))
        assertFalse(openFixUsable(28.0,181.0,5f,now,now))
    }
    @Test fun explicitDestinationInputOnly(){
        assertEquals("New Delhi",externalDestination(" New Delhi "))
        assertNull(externalDestination(" "))
        assertNull(externalDestination("x".repeat(257)))
        assertNull(externalDestination("a\nb"))
    }
    @Test fun staleSdkStateCannotRefreshWithNewGps(){
        assertTrue(openSdkFixCurrent(50_000L,49_000L))
        assertFalse(openSdkFixCurrent(50_000L,46_499L))
        assertFalse(openSdkFixCurrent(50_000L,50_001L))
        assertFalse(openSdkFixCurrent(null,49_000L))
    }
    @Test fun rerouteCooldownAllowsStationaryRecoveryWithoutFlooding(){
        assertFalse(openRerouteAllowed(19_999,0,null,false))
        assertTrue(openRerouteAllowed(20_000,0,null,false))
        assertFalse(openRerouteAllowed(20_000,0,30f,false))
        assertTrue(openRerouteAllowed(20_000,0,60f,false))
        assertTrue(openRerouteAllowed(60_000,0,0f,false))
        assertFalse(openRerouteAllowed(60_000,0,100f,true))
        assertFalse(openRerouteAllowed(0,20_000,100f,false))
    }
    @Test fun activeDoesNotImplyReliableInstructions(){
        val snapshot=OpenGuidanceSnapshot(OpenGuidancePhase.GUIDING,instruction="Turn left",fixDeadlineElapsedMs=1000L)
        assertTrue(snapshot.active)
        assertTrue(snapshot.trustedAt(1000))
        assertFalse(snapshot.trustedAt(1001))
        assertFalse(snapshot.copy(phase=OpenGuidancePhase.GPS_WAIT).trustedAt(1000))
        assertTrue(snapshot.copy(phase=OpenGuidancePhase.OFF_ROUTE).active)
        assertFalse(snapshot.copy(phase=OpenGuidancePhase.ARRIVED).active)
        assertEquals(OpenManeuverDirection.LEFT,openManeuverDirection("LEFT"))
        assertEquals(OpenManeuverDirection.UNKNOWN,openManeuverDirection("unsupported"))
    }
}
