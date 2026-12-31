package com.lumaos.launcher.core

import org.junit.Assert.*
import org.junit.Test

class ReplacementRouteTest {
    private val start=Coordinates(28.0,77.0)
    private val end=Coordinates(28.01,77.0)
    private val route=DrivingRoute(Destination("Test","",end),listOf(start,end),listOf(RouteStep(0,"Continue",120.0),RouteStep(1,"Arrive",0.0)),1112.0,120.0,"test")
    private fun fix(p:Coordinates,t:Long)=Fix(p,5f,36f,t,0f)
    @Test fun freshMatchingReplacementCanPublish(){
        val origin=fix(start,1000)
        val accepted=matchedReplacement(route,origin,1000,fix(Coordinates(28.00015,77.0),3000),3000)
        assertNotNull(accepted)
        assertTrue(confirmedRouteMatch(accepted!!.progress))
    }
    @Test fun staleOrMovedReplacementCannotReplaceJourney(){
        val origin=fix(start,1000)
        assertNull(matchedReplacement(route,origin,1000,null,3000))
        assertNull(matchedReplacement(route,origin,1000,fix(start,500),3000))
        assertNull(matchedReplacement(route,origin,1000,fix(Coordinates(28.00015,77.002),3000),3000))
    }
    @Test fun obsoleteResultWaitsWithoutIncreasingFailureBackoff(){
        val gate=RerouteGate()
        val p=Progress(offRoute=true,gpsLost=false)
        gate.started();gate.obsolete(2000)
        assertFalse(gate.canRequest(p,fix(start,9000),9000))
        assertTrue(gate.canRequest(p,fix(start,10000),10000))
        gate.started();gate.finished(10000,false)
        assertTrue(gate.canRequest(p,fix(start,40000),40000))
    }
}
