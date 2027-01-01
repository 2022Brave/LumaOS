package com.lumaos.launcher.core

import org.junit.Assert.*
import org.junit.Test

class TripTraceSpatialTest{
    private val trace=TripTrace(listOf(
        TripTracePoint(0,0.0,0.0,true),
        TripTracePoint(5000,30.0,40.0,false),
        TripTracePoint(30000,1000.0,0.0,true),
        TripTracePoint(35000,1060.0,80.0,false)
    ),false)
    @Test fun connectedDistanceDoesNotBridgeUnknownPath(){
        val summary=traceSpatialSummary(trace)!!
        assertEquals(2,summary.segmentCount)
        assertEquals(4,summary.sampleCount)
        assertEquals(150.0,summary.connectedPathMetres!!,0.00001)
    }
    @Test fun exactBoundaryAndDisconnectedSamplesAreCountedOnlyByPosition(){
        assertEquals(2,traceSamplesWithinRadius(trace,0,50.0))
        assertEquals(1,traceSamplesWithinRadius(trace,0,49.0))
        assertEquals(4,traceSamplesWithinRadius(trace,2,1100.0))
    }
    @Test fun noConnectedMovementIsUnknownRatherThanFabricatedDistance(){
        val disconnected=TripTrace(trace.points.map{it.copy(breakBefore=true)},true)
        assertNull(traceSpatialSummary(disconnected)!!.connectedPathMetres)
        assertEquals(4,traceSpatialSummary(disconnected)!!.segmentCount)
    }
    @Test fun rejectsInvalidTraceRadiusOrIndex(){
        assertNull(traceSpatialSummary(TripTrace(emptyList(),false)))
        assertNull(traceSamplesWithinRadius(trace,-1,100.0))
        assertNull(traceSamplesWithinRadius(trace,0,Double.NaN))
        assertNull(traceSamplesWithinRadius(trace,0,-1.0))
        assertNull(traceSamplesWithinRadius(trace,0,5001.0))
    }
}
