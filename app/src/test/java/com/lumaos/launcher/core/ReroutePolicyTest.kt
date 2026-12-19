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

    @Test fun wrongTurnPreemptsSpeculativePreviewButNotAnInFlightReroute(){
        val gate=RerouteGate();val f=fix(5000)
        assertEquals(RerouteAction.REQUEST,gate.action(departed,f,5000,false,false,false))
        assertEquals(RerouteAction.PREEMPT_PREVIEW,gate.action(departed,f,5000,false,true,true))
        assertEquals(RerouteAction.PREEMPT_PREVIEW,gate.action(departed,f,5000,false,true,false))
        assertEquals(RerouteAction.WAIT,gate.action(departed,f,5000,true,true,true))
        assertEquals(RerouteAction.WAIT,gate.action(departed.copy(matchAmbiguous=true),f,5000,false,true,true))
        assertEquals(RerouteAction.WAIT,gate.action(departed,f,16000,false,true,true))
        gate.started()
        assertEquals(RerouteAction.WAIT,gate.action(departed,f,5000,false,true,true))
    }

    @Test fun rejoinRequiresTwoDistinctPreciseConfirmedFixes(){
        val gate=RerouteGate()
        val matched=Progress(alongM=200.0,remainingM=1800.0,turnDistanceM=100.0,gpsLost=false)
        assertFalse(gate.confirmedRejoin(matched,fix(1000),1000))
        gate.started()
        assertFalse(gate.confirmedRejoin(matched,fix(1000),1000))
        assertFalse(gate.confirmedRejoin(matched,fix(1000),2000))
        assertFalse(gate.confirmedRejoin(matched,fix(1500),1500))
        assertTrue(gate.confirmedRejoin(matched,fix(2000),2000))
        gate.finished(2000,true)
        assertFalse(gate.confirmedRejoin(matched,fix(3000),3000))
        gate.started()
        assertFalse(gate.confirmedRejoin(matched,fix(4000),4000))
        assertFalse(gate.confirmedRejoin(matched.copy(matchAmbiguous=true),fix(5000),5000))
        assertFalse(gate.confirmedRejoin(matched,fix(6000),6000))
        assertFalse(gate.confirmedRejoin(matched,fix(7000,30f),7000))
        assertFalse(gate.confirmedRejoin(matched,fix(8000),19000))
        assertFalse(gate.confirmedRejoin(matched,fix(20000),20000))
        assertFalse(gate.confirmedRejoin(matched,fix(27000),27000))
        assertTrue(gate.confirmedRejoin(matched,fix(28000),28000))
    }

    @Test fun measuredDepartureAndRejoinWhileNetworkIsPending(){
        val tracker=RouteTracker(route())
        tracker.update(fix(1000),1000)
        fun wrong(t:Long,ahead:Double)=fix(t,metres=ahead).let{it.copy(point=offsetPoint(it.point,90.0,28.0))}
        assertFalse(tracker.update(wrong(2000,10.0),2000).offRoute)
        assertFalse(tracker.update(wrong(6000,20.0),6000).offRoute)
        val departedFix=wrong(10000,30.0)
        val departure=tracker.update(departedFix,10000)
        assertTrue(departure.offRoute)
        val gate=RerouteGate()
        assertEquals(RerouteAction.PREEMPT_PREVIEW,gate.action(departure,departedFix,10000,false,true,true))
        gate.started()
        val first=fix(11000,metres=40.0)
        val p=tracker.update(first,11000)
        assertTrue(confirmedRouteMatch(p))
        assertFalse(gate.confirmedRejoin(p,first,11000))
        val second=fix(13000,metres=80.0)
        assertTrue(gate.confirmedRejoin(tracker.update(second,13000),second,13000))
        gate.reset();gate.started()
        assertTrue(gate.confirmedRejoin(Progress(arrived=true,remainingM=0.0,gpsLost=false),second,13000))
        assertTrue(gate.confirmedRejoin(Progress(arrived=true,remainingM=0.0,gpsLost=false),null,20000))
        assertFalse(confirmedRouteMatch(Progress(gpsLost=false,offRoute=false)))
    }

    @Test fun staleOrRegressedLocationCannotInstallReroute(){
        val origin=fix(10000)
        assertNull(freshRerouteFix(origin,null,12000))
        assertNull(freshRerouteFix(origin,fix(9999),12000))
        assertNull(freshRerouteFix(origin,fix(10000),21000))
        assertNull(freshRerouteFix(origin,fix(13000),12000))
        assertEquals(origin,freshRerouteFix(origin,origin,12000))
        assertEquals(fix(12000),freshRerouteFix(origin,fix(12000),12000))
    }
}
