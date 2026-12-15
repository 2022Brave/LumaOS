package com.lumaos.launcher.core
import org.junit.Assert.*
import org.junit.Test
class MappedSpeedLimitTest {
    private val a=Coordinates(30.0,78.0)
    private val b=Coordinates(30.001,78.0)
    private val destination=Destination("End","",b)
    private fun route(limit:Int?)=DrivingRoute(destination,listOf(a,b),listOf(RouteStep(0,"Continue",15.0,limit),RouteStep(1,"Arrive",0.0)),distance(a,b),15.0,"Offline graph")
    private fun fix(lat:Double=30.0003,accuracy:Float=5f,time:Long=1000)=Fix(Coordinates(lat,78.0),accuracy,30f,time,0f)
    @Test fun mappedLimitRequiresConfidentMatch(){
        val tracker=RouteTracker(route(50))
        assertEquals(50,tracker.update(fix(),1000).mappedLimitKmh)
        assertNull(tracker.update(null,12000).mappedLimitKmh)
    }
    @Test fun noGuessOrJunctionLimit(){
        assertNull(RouteTracker(route(null)).update(fix(),1000).mappedLimitKmh)
        assertNull(RouteTracker(route(50)).update(fix(lat=30.00001),1000).mappedLimitKmh)
        assertNull(RouteTracker(route(50)).update(fix(accuracy=25f),1000).mappedLimitKmh)
    }
    @Test fun offlineEdgePropagatesExplicitLimit(){
        val graph=OfflineGraph(listOf(a,b),listOf(RoadEdge(0,1,15.0,"A",false,false,50)),emptyMap())
        assertEquals(50,graph.route(a,destination,RouteOptions())!!.steps.first().mappedLimitKmh)
    }
}
