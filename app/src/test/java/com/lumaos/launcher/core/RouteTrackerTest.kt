package com.lumaos.launcher.core
import org.junit.Assert.*
import org.junit.Test
class RouteTrackerTest{
    private val points=(0..10).map{Coordinates(30.0+it*0.0005,78.0)}
    private val route=DrivingRoute(Destination("Test","",points.last()),points,listOf(RouteStep(0,"Depart",25.0),RouteStep(5,"Turn right",25.0),RouteStep(10,"Arrive",0.0)),556.0,50.0,"fixture")
    private fun fix(i:Int,t:Long,lon:Double=78.0,speed:Float=20f)=Fix(Coordinates(points[i].lat,lon),5f,speed,t)
    @Test fun progressionAndStale(){
        val tracker=RouteTracker(route)
        val a=tracker.update(fix(0,1000),1000)
        assertEquals("Turn right",a.nextInstruction)
        val b=tracker.update(fix(1,3000),3000)
        assertTrue(b.alongM>a.alongM)
        assertTrue(b.remainingM!!<a.remainingM!!)
        val c=tracker.update(fix(1,3000),14000)
        assertTrue(c.gpsLost);assertNull(c.remainingM)
    }
    @Test fun staleAndDepartingFixesDropTurnUntilReacquired(){
        val tracker=RouteTracker(route.copy(steps=route.steps.map{
            if(it.pointIndex==5)it.copy(manoeuvre=ManoeuvreGlyph.RIGHT) else it
        }))
        val start=tracker.update(fix(1,1000),1000)
        assertEquals(ManoeuvreGlyph.RIGHT,start.nextManoeuvre)
        val stale=tracker.update(null,13000)
        assertTrue(stale.gpsLost)
        assertEquals(start.alongM,stale.alongM,0.0)
        val recovered=tracker.update(fix(2,14000),14000)
        assertEquals("Turn right",recovered.nextInstruction)
        assertEquals(ManoeuvreGlyph.RIGHT,recovered.nextManoeuvre)
        val departure=tracker.update(fix(2,15000,78.003),15000)
        assertFalse(departure.offRoute)
        for(p in listOf(stale,departure)){
            assertEquals("",p.nextInstruction)
            assertNull(p.nextManoeuvre)
            assertNull(p.stepIndex)
            assertNull(p.turnDistanceM)
            assertNull(p.remainingS)
        }
    }
    @Test fun offRouteNeedsNewFixes(){
        val t=RouteTracker(route);t.update(fix(0,1000),1000)
        val bad=fix(0,2000,78.003)
        assertFalse(t.update(bad,2000).offRoute)
        assertFalse(t.update(bad,9000).offRoute)
        assertFalse(t.update(fix(0,6000,78.003),9000).offRoute)
        assertTrue(t.update(fix(0,10000,78.003),10000).offRoute)
    }
    @Test fun arrivalRequiresProgressAndRepeatedSlowFixes(){
        val t=RouteTracker(route)
        assertFalse(t.update(fix(10,1000,speed=0f),1000).arrived)
        for(i in 0..10)t.update(fix(i,2000+i*4000L),2000+i*4000L)
        assertFalse(t.update(fix(10,44000,speed=0f),44000).arrived)
        assertFalse(t.update(fix(10,46000,speed=0f),46000).arrived)
        assertTrue(t.update(fix(10,48000,speed=0f),48000).arrived)
    }
    @Test fun previewCanAcquireNearbyForwardPosition(){
        val tracker=RouteTracker(route,initialForwardM=160.0)
        val p=tracker.update(fix(2,1000),1000)
        assertTrue(p.alongM>100);assertNotNull(p.remainingM);assertFalse(p.arrived)
    }
    @Test fun gpsGapCanRecoverWithoutJumpingToEnd(){
        val tracker=RouteTracker(route)
        tracker.update(fix(0,1000),1000)
        assertTrue(tracker.update(null,13000).gpsLost)
        val p=tracker.update(fix(4,22000,speed=45f).copy(bearing=0f),22000)
        assertTrue(p.alongM>200);assertFalse(p.gpsLost);assertFalse(p.arrived)
        assertNotNull(p.remainingM)
    }
    @Test fun firstFixStillRejectsDistantDestination(){
        val tracker=RouteTracker(route,initialForwardM=100000.0)
        val p=tracker.update(fix(10,1000,speed=0f),1000)
        assertFalse(p.arrived);assertNull(p.remainingM)
    }
    @Test fun retainsTurnUntilPassed(){
        val t=RouteTracker(route)
        for(i in 0..4)t.update(fix(i,1000+i*4000L),1000+i*4000L)
        val near=Fix(Coordinates(points[5].lat-0.00003,78.0),5f,20f,21000)
        assertEquals("Turn right",t.update(near,21000).nextInstruction)
        val past=Fix(Coordinates(points[5].lat+0.00009,78.0),5f,20f,25000)
        assertEquals("Arrive",t.update(past,25000).nextInstruction)
    }
    @Test fun contraryHeadingCannotAdvance(){
        val t=RouteTracker(route)
        val a=t.update(fix(0,1000),1000)
        val b=t.update(fix(1,5000).copy(bearing=180f),5000)
        assertEquals(a.alongM,b.alongM,0.01);assertNull(b.remainingM)
        val c=t.update(fix(1,7000).copy(bearing=0f),7000)
        assertTrue(c.alongM>a.alongM)
    }
    @Test(expected=IllegalArgumentException::class) fun rejectsZeroGeometry(){
        DrivingRoute(Destination("Same","",points[0]),listOf(points[0],points[0]),listOf(RouteStep(0,"Start",1.0)),1.0,1.0,"fixture")
    }
    @Test fun stoppedGpsJumpDoesNotConsumeUpcomingRoute(){
        val tracker=RouteTracker(route)
        val initial=tracker.update(fix(0,1000,speed=0f),1000)
        val jump=tracker.update(fix(1,2000,speed=0f),2000)
        assertTrue(jump.matchAmbiguous)
        assertEquals(initial.alongM,jump.alongM,.01)
        assertFalse(jump.offRoute)
        assertNull(jump.turnDistanceM)
        val repeated=tracker.update(fix(1,3000,speed=0f),3000)
        assertEquals(initial.alongM,repeated.alongM,.01)
        assertTrue(repeated.matchAmbiguous)
        val recovered=tracker.update(fix(1,6000,speed=20f),6000)
        assertTrue(recovered.alongM>initial.alongM)
        assertNotNull(recovered.turnDistanceM)
    }
    @Test fun stoppedAfterMovingCanConfirmFinalPosition(){
        val tracker=RouteTracker(route)
        tracker.update(fix(0,1000),1000)
        val stopped=tracker.update(fix(1,5000,speed=0f),5000)
        assertTrue(stopped.alongM>40.0);assertFalse(stopped.matchAmbiguous)
    }
    @Test fun decodeSimplePolyline(){assertEquals(listOf(Coordinates(0.0,0.0),Coordinates(0.000001,-0.000001)),decodePolyline6("??A@"))}
    @Test(expected=IllegalArgumentException::class) fun rejectsTruncatedPolyline(){decodePolyline6("_")}
}
