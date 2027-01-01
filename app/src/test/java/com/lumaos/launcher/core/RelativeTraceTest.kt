package com.lumaos.launcher.core

import org.junit.Assert.*
import org.junit.Test

class RelativeTraceTest{
    private fun feed(r:LocalTripRecorder,i:Int,point:Coordinates?){
        val at=i*1000L
        r.observe(TripSpeedSample(at,36f,4f,point),at,1_800_000_000_000L+at)
    }
    @Test fun noTraceWithoutPositions(){
        val r=LocalTripRecorder()
        for(i in 0..20)feed(r,i,null)
        assertNull(requireNotNull(r.finish()).trace)
    }
    @Test fun relativeTraceHasNoAbsoluteOriginAndNoDuplicatePoints(){
        val r=LocalTripRecorder()
        for(i in 0..20)feed(r,i,Coordinates(25.0+i*.00009,70.0))
        feed(r,20,Coordinates(25.5,70.5))
        val trace=requireNotNull(requireNotNull(r.finish()).trace)
        assertTrue(trace.valid())
        assertEquals(5,trace.points.size)
        assertEquals(0.0,trace.points.first().eastM,0.001)
        assertEquals(0.0,trace.points.first().northM,0.001)
        assertEquals(200.0,trace.points.last().northM,1.0)
        assertFalse(trace.points.last().breakBefore)
    }
    @Test fun signalGapStartsNewSegment(){
        val r=LocalTripRecorder()
        for(i in 0..20)feed(r,i,Coordinates(25.0+i*.00009,70.0))
        feed(r,40,Coordinates(25.004,70.0))
        val trace=requireNotNull(requireNotNull(r.finish()).trace)
        assertTrue(trace.points.last().breakBefore)
    }
    @Test fun traceIsBoundedAndMarkedPartial(){
        val capture=RelativeTraceCapture()
        for(i in 0..520)capture.accept(TripSpeedSample(i*5000L,36f,4f,Coordinates(0.0,i*.0004)))
        val trace=requireNotNull(capture.finish())
        assertEquals(512,trace.points.size)
        assertTrue(trace.truncated)
    }
    @Test fun oldSummariesKeptWhenTraceLimitReached(){
        val trace=TripTrace(listOf(TripTracePoint(0,0.0,0.0,true),TripTracePoint(5000,40.0,0.0,false)),false)
        val trips=(0 until 15).map{LocalTrip(it.toString(),1L,20_000,0,0,0,200.0,trace)}
        val bounded=boundedLocalTrips(trips)
        assertEquals(15,bounded.size)
        assertEquals(10,bounded.count{it.trace!=null})
        assertEquals(3000.0,bounded.sumOf{it.estimatedMetres},0.01)
    }
}
