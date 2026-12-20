package com.lumaos.launcher.ui

import com.lumaos.launcher.LumaViewModel
import com.lumaos.launcher.core.*
import org.junit.Assert.*
import org.junit.Test

class PersistentGuidanceTest{
    private val points=listOf(Coordinates(30.0,78.0),Coordinates(30.01,78.0))
    private val route=DrivingRoute(Destination("Destination","",points.last()),points,
        listOf(RouteStep(0,"Turn left",60.0,manoeuvre=ManoeuvreGlyph.LEFT)),1112.0,60.0,"fixture")

    @Test fun reliableNativeGuidanceKeepsDirectionAndJourneyMetrics(){
        val progress=Progress(nextInstruction="Turn left",turnDistanceM=360.0,remainingM=19000.0,remainingS=1440.0,gpsLost=false,nextManoeuvre=ManoeuvreGlyph.LEFT)
        val content=guidanceCapsuleContent(LumaViewModel.NativeState(route,progress),null,false)
        assertTrue(content.visible)
        assertEquals("Turn left",content.title)
        assertEquals(ManoeuvreGlyph.LEFT,content.manoeuvre)
        assertEquals(360.0,content.turnDistanceM!!,0.01)
        assertEquals(19000.0,content.remainingM!!,0.01)
        assertEquals(1440.0,content.remainingS!!,0.01)
    }

    @Test fun staleOrAmbiguousNativePositionNeverShowsEtaAsLive(){
        val stale=guidanceCapsuleContent(LumaViewModel.NativeState(route,Progress(gpsLost=true,remainingM=1000.0,remainingS=60.0)),null,false)
        assertEquals("GPS unavailable — guidance paused",stale.title)
        assertNull(stale.remainingM);assertNull(stale.remainingS);assertNull(stale.turnDistanceM)
        val uncertain=guidanceCapsuleContent(LumaViewModel.NativeState(route,Progress(gpsLost=false,matchAmbiguous=true,remainingM=1000.0)),null,false)
        assertEquals("Confirming road position",uncertain.title)
        assertNull(uncertain.remainingM)
    }

    @Test fun externalCapsuleUsesOnlyProviderNotification(){
        val guidance=Guidance(Provider.MAPPLS,"key","Keep right","450 m",1)
        val content=guidanceCapsuleContent(LumaViewModel.NativeState(),guidance,true)
        assertTrue(content.visible);assertTrue(content.external)
        assertEquals("Keep right",content.title);assertEquals("450 m",content.detail)
        assertEquals(ManoeuvreGlyph.RIGHT,content.manoeuvre)
        assertNull(content.remainingM);assertNull(content.remainingS)
    }

    @Test fun inactiveNavigationDoesNotCoverOtherPages(){
        assertFalse(guidanceCapsuleContent(LumaViewModel.NativeState(),null,false).visible)
    }
}
