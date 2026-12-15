package com.lumaos.launcher.core
import org.junit.Assert.*
import org.junit.Test
class OfflineGraphTest{
    private val n=listOf(Coordinates(30.0,78.0),Coordinates(30.0002,78.0),Coordinates(30.0004,78.0),Coordinates(30.0002,78.0003))
    private val e=listOf(RoadEdge(0,1,5.0,"A",false,false),RoadEdge(1,2,5.0,"B",true,false),RoadEdge(1,3,8.0,"C",false,false),RoadEdge(3,2,8.0,"D",false,false))
    private val dest=Destination("End","",n[2])
    @Test fun permittedTurnsAndPreferences(){val g=OfflineGraph(n,e,mapOf(0 to setOf(1,2),2 to setOf(3)));assertEquals(10.0,g.route(n[0],dest,RouteOptions())!!.durationS,0.01);assertEquals(21.0,g.route(n[0],dest,RouteOptions(avoidTolls=true))!!.durationS,0.01)}
    @Test fun neverInventTurn(){assertNull(OfflineGraph(n,e,emptyMap()).route(n[0],dest,RouteOptions()))}
    @Test fun noReverseOrOutsideCoverage(){val g=OfflineGraph(n,e,mapOf(0 to setOf(1)));assertNull(g.route(n[2],Destination("Start","",n[0]),RouteOptions()));assertNull(g.route(Coordinates(31.0,78.0),dest,RouteOptions()))}
    @Test fun nightPolicy(){assertTrue(darkTheme(ThemeMode.AUTO_NIGHT,false,19));assertFalse(darkTheme(ThemeMode.AUTO_NIGHT,true,12));assertTrue(darkTheme(ThemeMode.SYSTEM,true,12))}
}
