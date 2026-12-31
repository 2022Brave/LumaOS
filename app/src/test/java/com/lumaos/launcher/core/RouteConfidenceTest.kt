package com.lumaos.launcher.core

import org.junit.Assert.*
import org.junit.Test

class RouteConfidenceTest{
    private val start=Coordinates(30.0,78.0)
    private val points=(0..5).map{offsetPoint(start,0.0,it*100.0)}
    private val route=DrivingRoute(Destination("End","",points.last()),points,
        listOf(RouteStep(0,"Depart",10.0),RouteStep(1,"Turn right",40.0),RouteStep(5,"Arrive",0.0)),500.0,50.0,"fixture")

    private fun fix(t:Long,ahead:Double,cross:Double=0.0,speed:Float=20f,accuracy:Float=5f,bearing:Float?=0f):Fix=
        Fix(offsetPoint(offsetPoint(start,0.0,ahead),90.0,cross),accuracy,speed,t,bearing)

    @Test fun uncertainCrossTrackHoldsGuidanceWithoutFalseReroute(){
        val t=RouteTracker(route)
        val first=t.update(fix(1000,0.0),1000)
        for(ms in listOf(2000L,6000L,10000L)){
            val p=t.update(fix(ms,10.0,20.0),ms)
            assertEquals(first.alongM,p.alongM,.01)
            assertTrue(p.matchAmbiguous)
            assertFalse(p.offRoute)
            assertNull(p.remainingM)
            assertNull(p.turnDistanceM)
        }
        val reacquired=t.update(fix(11000,20.0),11000)
        assertFalse(reacquired.matchAmbiguous)
        assertNotNull(reacquired.remainingM)
        assertTrue(reacquired.alongM>10.0)
    }

    @Test fun oneBorderlineSampleDoesNotEraseSustainedDeparture(){
        val t=RouteTracker(route)
        t.update(fix(1000,0.0),1000)
        assertFalse(t.update(fix(2000,10.0,28.0),2000).offRoute)
        assertFalse(t.update(fix(6000,20.0,28.0),6000).offRoute)
        val borderline=t.update(fix(8000,25.0,20.0),8000)
        assertTrue(borderline.matchAmbiguous)
        assertFalse(borderline.offRoute)
        val departed=t.update(fix(10000,30.0,28.0),10000)
        assertTrue(departed.offRoute)
        assertFalse(departed.matchAmbiguous)
    }

    @Test fun prolongedUncertaintyResetsDepartureEvidence(){
        val t=RouteTracker(route)
        t.update(fix(1000,0.0),1000)
        t.update(fix(2000,10.0,28.0),2000)
        assertTrue(t.update(fix(7000,20.0,20.0),7000).matchAmbiguous)
        assertFalse(t.update(fix(10000,30.0,28.0),10000).offRoute)
        assertFalse(t.update(fix(14000,40.0,28.0),14000).offRoute)
        assertTrue(t.update(fix(18000,50.0,28.0),18000).offRoute)
    }

    @Test fun repeatedClearDepartureOnNearbyRoadRequestsReroute(){
        val t=RouteTracker(route)
        t.update(fix(1000,0.0),1000)
        assertFalse(t.update(fix(2000,10.0,28.0),2000).offRoute)
        assertFalse(t.update(fix(6000,20.0,28.0),6000).offRoute)
        val departed=t.update(fix(10000,30.0,28.0),10000)
        assertTrue(departed.offRoute)
        assertNull(departed.remainingM)
        assertFalse(departed.matchAmbiguous)
    }

    @Test fun slowReversalPausesGuidanceAndNeedsSustainedEvidence(){
        val t=RouteTracker(route)
        val first=t.update(fix(1000,50.0),1000)
        val reverse=t.update(fix(2000,30.0,speed=8f,bearing=null),2000)
        assertNull(reverse.turnDistanceM)
        assertFalse(reverse.offRoute)
        assertEquals(first.alongM,reverse.alongM,.01)
        assertFalse(t.update(fix(6000,25.0,speed=8f,bearing=null),6000).offRoute)
        assertTrue(t.update(fix(10000,20.0,speed=8f,bearing=null),10000).offRoute)
    }

    @Test fun stationaryJitterCannotSkipTurn(){
        val t=RouteTracker(route,initialForwardM=160.0)
        val before=t.update(fix(1000,98.0,speed=0f,bearing=null),1000)
        assertEquals("Turn right",before.nextInstruction)
        val jitter=t.update(fix(2000,107.0,speed=0f,bearing=null),2000)
        assertEquals(before.alongM,jitter.alongM,.01)
        assertEquals("Turn right",jitter.nextInstruction)
        val moving=t.update(fix(4000,113.0,speed=20f),4000)
        assertEquals("Arrive",moving.nextInstruction)
    }

    @Test fun preciseServiceRoadOffsetCannotConfirmPlannedRoad(){
        val t=RouteTracker(route)
        val initial=t.update(fix(1000,0.0,accuracy=3f),1000)
        val uncertain=t.update(fix(2000,14.0,12.5,accuracy=3f),2000)
        assertTrue(uncertain.matchAmbiguous);assertFalse(uncertain.offRoute)
        assertEquals(initial.alongM,uncertain.alongM,.01)
        assertNull(uncertain.nextManoeuvre)
        val back=t.update(fix(4000,23.0,1.0,accuracy=3f),4000)
        assertFalse(back.matchAmbiguous);assertTrue(back.alongM>10.0)
    }
    @Test fun contraryCourseDoesNotConsumeJunctionTurn(){
        val corner=offsetPoint(start,0.0,60.0)
        val end=offsetPoint(corner,90.0,100.0)
        val r=DrivingRoute(Destination("End","",end),listOf(start,corner,end),
            listOf(RouteStep(0,"Depart",5.0),RouteStep(1,"Turn right",10.0,manoeuvre=ManoeuvreGlyph.RIGHT),
                RouteStep(2,"Arrive",0.0,manoeuvre=ManoeuvreGlyph.ARRIVAL)),160.0,15.0,"fixture")
        val tracker=RouteTracker(r)
        val before=tracker.update(fix(1000,45.0,speed=25f),1000)
        val beyond=offsetPoint(corner,90.0,25.0)
        val uncertain=tracker.update(Fix(beyond,5f,25f,4000,0f),4000)
        assertTrue(uncertain.matchAmbiguous);assertFalse(uncertain.offRoute)
        assertEquals(before.alongM,uncertain.alongM,.01);assertNull(uncertain.turnDistanceM)
        val confirmed=tracker.update(Fix(offsetPoint(corner,90.0,30.0),5f,25f,5000,90f),5000)
        assertFalse(confirmed.matchAmbiguous);assertTrue(confirmed.alongM>before.alongM)
        assertEquals(ManoeuvreGlyph.ARRIVAL,confirmed.nextManoeuvre)
    }
    @Test fun weakOrLateralFixesCannotConfirmArrival(){
        val tracker=RouteTracker(route)
        for(i in 0..10){
            val t=1000L+i*4000
            tracker.update(fix(t,i*50.0),t)
        }
        // Weak GPS at the destination and a well-reported close parallel lane
        // can both appear inside the normal road-matching tolerance.
        for(t in listOf(43000L,45000L,47000L))
            assertFalse(tracker.update(fix(t,500.0,speed=0f,accuracy=35f),t).arrived)
        for(t in listOf(49000L,51000L,53000L))
            assertFalse(tracker.update(fix(t,500.0,cross=20.0,speed=0f,accuracy=18f),t).arrived)
        assertFalse(tracker.update(fix(55000,500.0,speed=0f),55000).arrived)
        assertFalse(tracker.update(fix(57000,500.0,speed=0f),57000).arrived)
        assertTrue(tracker.update(fix(59000,500.0,speed=0f),59000).arrived)
    }
    @Test fun weakPositionCannotRotateHeadingUpCamera(){
        val tracking=MapTracking()
        val good=tracking.update(fix(1000,0.0,bearing=90f),true)!!
        val weak=fix(2000,20.0,accuracy=40f,bearing=270f)
        val camera=tracking.update(weak,true)!!
        assertEquals(good.bearing,camera.bearing,.001)
        assertEquals(camera.point,forwardCameraPoint(camera,weak,true,15.5,800))
    }

    @Test fun ambiguousProgressCannotSpeakEvenWithTurnFields(){
        val planner=VoicePlanner()
        val p=Progress(nextInstruction="Turn right",turnDistanceM=20.0,gpsLost=false,stepIndex=1,matchAmbiguous=true)
        assertNull(planner.prompt(p))
        assertNotNull(planner.prompt(p.copy(matchAmbiguous=false)))
    }

    @Test fun implausibleForwardTurnJumpNeedsDistinctCorroboration(){
        val corner=offsetPoint(start,0.0,30.0)
        val end=offsetPoint(corner,90.0,100.0)
        val r=DrivingRoute(Destination("End","",end),listOf(start,corner,end),
            listOf(RouteStep(0,"Depart",5.0),RouteStep(1,"Turn right",10.0,manoeuvre=ManoeuvreGlyph.RIGHT),
                RouteStep(2,"Arrive",0.0,manoeuvre=ManoeuvreGlyph.ARRIVAL)),130.0,15.0,"fixture")
        val tracker=RouteTracker(r)
        val before=tracker.update(fix(1000,5.0),1000)
        val jump=Fix(offsetPoint(corner,90.0,30.0),5f,20f,2000,90f)
        val held=tracker.update(jump,2000)
        assertTrue(held.matchAmbiguous);assertFalse(held.offRoute)
        assertEquals(before.alongM,held.alongM,.01);assertNull(held.turnDistanceM)
        assertEquals(held,tracker.update(jump,2100))
        val confirmed=tracker.update(Fix(offsetPoint(corner,90.0,35.0),5f,20f,3000,90f),3000)
        assertFalse(confirmed.matchAmbiguous);assertTrue(confirmed.alongM>50.0)
        assertEquals(ManoeuvreGlyph.ARRIVAL,confirmed.nextManoeuvre)
    }

    @Test fun farOutgoingProjectionWithContraryCourseCannotConsumeTurn(){
        val corner=offsetPoint(start,0.0,60.0)
        val end=offsetPoint(corner,90.0,120.0)
        val r=DrivingRoute(Destination("End","",end),listOf(start,corner,end),
            listOf(RouteStep(0,"Depart",5.0),RouteStep(1,"Turn right",10.0,manoeuvre=ManoeuvreGlyph.RIGHT),
                RouteStep(2,"Arrive",0.0,manoeuvre=ManoeuvreGlyph.ARRIVAL)),180.0,15.0,"fixture")
        val tracker=RouteTracker(r)
        val before=tracker.update(fix(1000,55.0,speed=25f),1000)
        val held=tracker.update(Fix(offsetPoint(corner,90.0,50.0),5f,25f,5000,0f),5000)
        assertEquals(before.alongM,held.alongM,.01);assertNull(held.turnDistanceM)
        assertFalse(held.offRoute)
    }
}
