package com.lumaos.launcher.core
import org.junit.Assert.*
import org.junit.Test
class PitSearchTest{
    private val points=(0..10).map{Coordinates(30.0+it*.01,78.0)}
    private val route=DrivingRoute(Destination("End","",points.last()),points,listOf(RouteStep(0,"Depart",500.0)),11100.0,500.0,"fixture")
    @Test fun anchorAhead(){val anchor=PitSearch.anchor(route,route.cumulative[3]);assertTrue(anchor.lat>points[3].lat)}
    @Test fun excludesFarAndRanksNearby(){
        val near=Destination("Near","",Coordinates(30.07,78.001));val far=Destination("Far","",Coordinates(30.07,78.1))
        val behind=Destination("Behind","",Coordinates(30.02,78.001))
        val candidates=PitSearch.rank(route,route.cumulative[3],listOf(far,near,behind))
        assertEquals(listOf(near),candidates.map{it.destination});assertTrue(candidates.first().aheadM>0)
    }

    private fun routeOf(points:List<Coordinates>)=DrivingRoute(Destination("End","",points.last()),points,listOf(RouteStep(0,"Depart",500.0)),100000.0,500.0,"fixture")
    @Test fun anchorUsesActualPointOnSparseLongSegment(){
        val long=routeOf(listOf(Coordinates(30.0,78.0),Coordinates(31.0,78.0)))
        val anchor=PitSearch.anchor(long,0.0)
        assertEquals(5000.0,distance(long.points.first(),anchor),5.0)
        assertTrue(PitSearch.rank(long,0.0,listOf(Destination("Far ahead","",Coordinates(30.5,78.0)))).isEmpty())
    }
    @Test fun rejectsPassedResultOnSameLongEdge(){
        val long=routeOf(listOf(Coordinates(30.0,78.0),Coordinates(31.0,78.0)))
        val along=distance(long.points.first(),Coordinates(30.1,78.0))
        val behind=Destination("Passed","",Coordinates(30.09,78.0))
        val ahead=Destination("Ahead","",Coordinates(30.11,78.0))
        assertEquals(listOf(ahead),PitSearch.rank(long,along,listOf(behind,ahead)).map{it.destination})
    }
    @Test fun wrapsLongitudeForAnchorAndRank(){
        val crossing=routeOf(listOf(Coordinates(0.0,179.95),Coordinates(0.0,-179.85)))
        val anchor=PitSearch.anchor(crossing,5000.0)
        assertTrue(anchor.lon< -179.9)
        val before=Destination("Before","",Coordinates(0.002,179.96))
        val after=Destination("After","",Coordinates(0.002,-179.98))
        val ranked=PitSearch.rank(crossing,4000.0,listOf(before,after))
        assertEquals(listOf(after),ranked.map{it.destination})
        assertTrue(ranked.single().straightLineFromRouteM<250.0)
    }
    @Test fun movingVehicleRebasesAndRemovesPassedResults(){
        val a=PitCandidate(Destination("A","",points[2]),300.0,100.0)
        val b=PitCandidate(Destination("B","",points[3]),900.0,70.0)
        val result=PitSearch.advance(listOf(a,b),450.0)
        assertEquals(listOf(b.copy(aheadM=450.0)),result)
        assertTrue(PitSearch.advance(result,500.0).isEmpty())
    }
}
