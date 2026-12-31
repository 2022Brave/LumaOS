package com.lumaos.launcher.core
import org.junit.Assert.*
import org.junit.Test

class JourneyEstimateTest {
    private val fix=Fix(Coordinates(28.6,77.3),5f,30f,1000L)
    private val progress=Progress(remainingM=2500.0,remainingS=120.0,gpsLost=false)
    @Test fun confirmedEstimateUsesMeasuredTimeAndNeverDriftsOnRepeatedFix(){
        val first=rememberConfirmedJourneyEstimate(null,progress,false,fix,2000L,1000000L)!!
        assertEquals(1119000L,first.arrivalWallMs)
        assertSame(first,rememberConfirmedJourneyEstimate(first,progress,false,fix,3000L,1001000L))
        assertSame(first,rememberConfirmedJourneyEstimate(first,progress,false,null,20000L,1018000L))
        val next=rememberConfirmedJourneyEstimate(first,progress.copy(remainingM=2000.0,remainingS=90.0),false,fix.copy(receivedAtMs=4000L),4000L,1002000L)!!
        assertEquals(2000.0,next.remainingM,0.0);assertEquals(1092000L,next.arrivalWallMs)
    }
    @Test fun noSnapshotForAmbiguityStaleFixOrBusyRoute(){
        assertNull(rememberConfirmedJourneyEstimate(null,progress.copy(matchAmbiguous=true),false,fix,2000L,1000000L))
        assertNull(rememberConfirmedJourneyEstimate(null,progress.copy(gpsLost=true),false,fix,2000L,1000000L))
        assertNull(rememberConfirmedJourneyEstimate(null,progress,false,fix,12000L,1000000L))
        assertNull(rememberConfirmedJourneyEstimate(null,progress,true,fix,2000L,1000000L))
        assertNull(rememberConfirmedJourneyEstimate(null,progress.copy(remainingS=Double.NaN),false,fix,2000L,1000000L))
    }
    @Test fun previewNeverTakesOverActiveGuidance(){
        assertTrue(destinationReviewAllowed(false,false,false))
        assertFalse(destinationReviewAllowed(true,false,false))
        assertFalse(destinationReviewAllowed(false,true,false))
        assertFalse(destinationReviewAllowed(false,false,true))
    }
}
