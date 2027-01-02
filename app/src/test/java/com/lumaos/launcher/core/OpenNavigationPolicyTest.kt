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
    @Test fun invalidFixWatermarkCannotBeRevivedByOlderOrFutureFix(){
        assertTrue(openGpsStampNew(20L,10L,30L))
        assertFalse(openGpsStampNew(20L,20L,30L))
        assertFalse(openGpsStampNew(19L,20L,30L))
        assertFalse(openGpsStampNew(31L,20L,30L))
        assertFalse(openGpsStampNew(0L,0L,30L))
    }
    @Test fun previewsExpireAndRequireCurrentOrigin(){
        assertTrue(openPreviewCurrent(121_000L,1_000L,100f))
        assertFalse(openPreviewCurrent(121_001L,1_000L,0f))
        assertFalse(openPreviewCurrent(999L,1_000L,0f))
        assertFalse(openPreviewCurrent(5_000L,0L,0f))
        assertFalse(openPreviewCurrent(5_000L,1_000L,101f))
        assertFalse(openPreviewCurrent(5_000L,1_000L,null))
        assertFalse(openPreviewCurrent(5_000L,1_000L,Float.NaN))
    }
    @Test fun onlyCurrentBoundedProviderSpeechIsEligible(){
        assertTrue(openVoiceEligible(true,false,"Turn left",100L,100L))
        assertFalse(openVoiceEligible(true,false,"Turn left",101L,100L))
        assertFalse(openVoiceEligible(false,false,"Turn left",100L,100L))
        assertFalse(openVoiceEligible(true,true,"Turn left",100L,100L))
        assertFalse(openVoiceEligible(true,false," ",100L,100L))
        assertFalse(openVoiceEligible(true,false,"a".repeat(1025),100L,100L))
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
    @Test fun terminalEventsAreDistinctAndNeverActive(){
        try{
            OpenGuidanceBridge.publish(OpenGuidanceSnapshot(OpenGuidancePhase.ARRIVED))
            val a=OpenGuidanceBridge.state.value
            assertEquals("Arrived",a.terminalMessage())
            assertNotNull(a.terminalEvent)
            assertFalse(a.active)
            OpenGuidanceBridge.publish(OpenGuidanceSnapshot(OpenGuidancePhase.FAILED))
            val b=OpenGuidanceBridge.state.value
            assertNotEquals(a.terminalEvent,b.terminalEvent)
            assertNotNull(b.terminalMessage())
            assertFalse(b.active)
            OpenGuidanceBridge.publish(OpenGuidanceSnapshot(OpenGuidancePhase.GPS_WAIT))
            assertNull(OpenGuidanceBridge.state.value.terminalEvent)
            assertNull(OpenGuidanceBridge.state.value.terminalMessage())
        }finally{OpenGuidanceBridge.publish(OpenGuidanceSnapshot())}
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
