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
}
