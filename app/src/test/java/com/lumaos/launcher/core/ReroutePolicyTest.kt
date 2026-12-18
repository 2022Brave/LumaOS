package com.lumaos.launcher.core

import org.junit.Assert.*
import org.junit.Test

class ReroutePolicyTest {
    private val point=Coordinates(30.0,78.0)
    private val departed=Progress(gpsLost=false,offRoute=true)
    private fun fix(t:Long,accuracy:Float=5f,metres:Double=0.0)=Fix(offsetPoint(point,0.0,metres),accuracy,80f,t,0f)

    @Test fun firstConfirmedDepartureIsImmediatelyEligible(){
        val gate=RerouteGate()
        assertTrue(gate.canRequest(departed,fix(1000),1000))
        assertFalse(gate.canRequest(departed.copy(gpsLost=true),fix(1000),1000))
        assertFalse(gate.canRequest(departed.copy(matchAmbiguous=true),fix(1000),1000))
        assertFalse(gate.canRequest(departed,fix(1000,40f),1000))
        assertFalse(gate.canRequest(departed,fix(1000),12000))
        gate.started()
        assertFalse(gate.canRequest(departed,fix(2000),2000))
    }

    @Test fun retriesBackOffFromCompletionAndResetForNewJourney(){
        val gate=RerouteGate()
        gate.started()
        gate.finished(20000,success=false)
        assertFalse(gate.canRequest(departed,fix(49999),49999))
        assertTrue(gate.canRequest(departed,fix(50000),50000))
        gate.started()
        gate.finished(65000,success=false)
        assertFalse(gate.canRequest(departed,fix(124999),124999))
        assertTrue(gate.canRequest(departed,fix(125000),125000))
        gate.started()
        gate.finished(130000,success=true)
        assertFalse(gate.canRequest(departed,fix(144999),144999))
        assertTrue(gate.canRequest(departed,fix(145000),145000))
        gate.reset()
        assertTrue(gate.canRequest(departed,fix(1000),1000))
    }

    private fun route():DrivingRoute {
        val points=(0..50).map{offsetPoint(point,0.0,it*40.0)}
        return DrivingRoute(Destination("End","",points.last()),points,
            listOf(RouteStep(0,"Depart",120.0),RouteStep(50,"Arrive",0.0)),2000.0,120.0,"fixture")
    }

    @Test fun slowRerouteAcquiresMovingCarAfterTwoConfirmedFixes(){
        val origin=fix(1000)
        val latest=fix(41000,metres=800.0)
        val tracker=trackerForReroute(route(),origin,1500,latest,41000)
        val waiting=tracker.update(latest,41000)
        assertFalse(waiting.offRoute)
        assertNull(waiting.remainingM)
        val confirmed=tracker.update(fix(43000,metres=840.0),43000)
        assertNotNull(confirmed.remainingM)
        assertTrue(confirmed.alongM>800.0)
        assertFalse(confirmed.arrived)
    }

    @Test fun historicalOriginDoesNotBecomeLiveGuidance(){
        val tracker=trackerForReroute(route(),fix(1000),1500,null,16000)
        val p=tracker.update(null,16000)
        assertTrue(p.gpsLost)
        assertNull(p.remainingM)
        assertNull(p.turnDistanceM)
    }

    @Test fun oldPreviewExpiresOnMovementOrAgeButIgnoresStaleDisplacement(){
        assertFalse(routePreviewExpired(point,1000,fix(2000,metres=100.0),2000))
        assertTrue(routePreviewExpired(point,1000,fix(2000,metres=180.0),2000))
        assertFalse(routePreviewExpired(point,1000,fix(2000,metres=180.0),15000))
        assertTrue(routePreviewExpired(point,1000,null,121001))
    }

    @Test fun initialWindowSurvivesAnUnmatchedFirstFix(){
        val tracker=RouteTracker(route(),initialForwardM=205.0)
        val off=Fix(offsetPoint(point,90.0,500.0),5f,20f,1000,0f)
        assertNull(tracker.update(off,1000).remainingM)
        val confirmed=tracker.update(fix(2000,metres=180.0),2000)
        assertNotNull(confirmed.remainingM)
        assertTrue(confirmed.alongM>150.0)
    }

    @Test fun routeProjectionCrossesAntimeridianWithoutGlobeSizeJump(){
        val start=Coordinates(0.0,179.999)
        val end=Coordinates(0.0,-179.999)
        val route=DrivingRoute(Destination("End","",end),listOf(start,end),listOf(RouteStep(0,"Depart",12.0)),222.4,12.0,"fixture")
        val tracker=RouteTracker(route)
        tracker.update(Fix(start,4f,80f,1000,90f),1000)
        val p=tracker.update(Fix(Coordinates(0.0,-179.9998),4f,80f,7000,90f),7000)
        assertNotNull(p.remainingM)
        assertTrue(p.alongM in 120.0..150.0)
    }
}
