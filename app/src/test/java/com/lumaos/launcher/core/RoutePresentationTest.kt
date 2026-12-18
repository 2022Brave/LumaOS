package com.lumaos.launcher.core
import org.junit.Assert.*
import org.junit.Test
class RoutePresentationTest{
    private val start=Coordinates(30.0,78.0)
    private val points=(0..5).map{offsetPoint(start,0.0,it*100.0)}
    private val route=DrivingRoute(Destination("End","",points.last()),points,listOf(RouteStep(0,"Depart",50.0,roadName="Main Road",roadRef="NH 7")),500.0,50.0,"fixture")
    @Test fun remainingGeometryStartsAtCutAndRetainsDestination(){
        val cut=remainingRoutePoints(route,150.0)
        assertEquals(150.0,distance(start,cut.first()),.5)
        assertEquals(points.last(),cut.last())
        assertEquals(points,remainingRoutePoints(route,0.0))
        assertTrue(remainingRoutePoints(route,route.lengthM).isEmpty())
    }
    @Test fun brightRouteDoesNotExtendBehindConfirmedProgress(){
        assertEquals(50.0,routeRenderDistance(route,Progress(alongM=49.0)),.001)
        assertEquals(50.0,routeRenderDistance(route,Progress(alongM=49.0,gpsLost=true)),.001)
        assertEquals(0.0,routeRenderDistance(route,Progress()),.001)
        val near=route.lengthM-2.0
        assertEquals(near,routeRenderDistance(route,Progress(alongM=near)),.001)
        assertEquals(route.lengthM,routeRenderDistance(route,Progress(arrived=true)),.001)
    }
    @Test fun roadIdentityUsesConfirmedMatchAndClearsOnLoss(){
        val tracker=RouteTracker(route)
        tracker.update(Fix(start,5f,20f,1000,0f),1000)
        val p=tracker.update(Fix(offsetPoint(start,0.0,40.0),5f,20f,4000,0f),4000)
        assertEquals("Main Road",p.roadName);assertEquals("NH 7",p.roadRef)
        assertNull(tracker.update(null,15000).roadName)
    }
    @Test fun overlappingRouteBranchesDoNotAdvanceOnAmbiguousFix(){
        val a=start
        val b=offsetPoint(a,0.0,40.0)
        val c=offsetPoint(b,90.0,15.0)
        val d=offsetPoint(c,180.0,40.0)
        val e=offsetPoint(d,270.0,15.0)
        val f=offsetPoint(e,0.0,100.0)
        val r=DrivingRoute(Destination("End","",f),listOf(a,b,c,d,e,f),listOf(RouteStep(0,"Start",30.0)),210.0,30.0,"fixture")
        val tracker=RouteTracker(r,initialForwardM=200.0)
        val p=tracker.update(Fix(offsetPoint(a,0.0,20.0),5f,20f,1000,0f),1000)
        assertTrue(p.matchAmbiguous);assertNull(p.remainingM);assertFalse(p.offRoute);assertEquals(0.0,p.alongM,.01)
    }
    @Test fun shortOverlappingBranchesDoNotForceRouteProgress(){
        val a=start
        val b=offsetPoint(a,0.0,15.0)
        val c=offsetPoint(b,90.0,12.0)
        val d=offsetPoint(c,180.0,15.0)
        val e=offsetPoint(d,270.0,12.0)
        val f=offsetPoint(e,0.0,100.0)
        val r=DrivingRoute(Destination("End","",f),listOf(a,b,c,d,e,f),listOf(RouteStep(0,"Start",30.0)),154.0,30.0,"fixture")
        val tracker=RouteTracker(r,initialForwardM=100.0)
        val p=tracker.update(Fix(offsetPoint(a,0.0,8.0),5f,20f,1000,0f),1000)
        assertTrue(p.matchAmbiguous);assertNull(p.remainingM);assertEquals(0.0,p.alongM,.01)
    }
    @Test fun junctionClearanceScalesWithGpsAccuracy(){
        val tracker=RouteTracker(route)
        val p=tracker.update(Fix(offsetPoint(start,0.0,20.0),18f,20f,1000,0f),1000)
        assertNotNull(p.remainingM);assertNull(p.roadName);assertNull(p.roadRef)
        val clear=tracker.update(Fix(offsetPoint(start,0.0,55.0),18f,20f,4000,0f),4000)
        assertEquals("Main Road",clear.roadName)
    }
    @Test fun roadTextDoesNotInventMetadata(){
        assertEquals("NH 7",roadText("  NH   7 "))
        assertNull(roadText("   "))
        assertEquals(80,roadText("x".repeat(120))!!.length)
    }
}
