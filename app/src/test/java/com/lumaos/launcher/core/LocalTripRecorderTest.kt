package com.lumaos.launcher.core

import org.junit.Assert.*
import org.junit.Test

class LocalTripRecorderTest{
    private fun sample(r:LocalTripRecorder,at:Long,speed:Float,accuracy:Float=4f)=r.observe(TripSpeedSample(at,speed,accuracy),at,1_800_000_000_000L+at)
    @Test fun noStationaryOrBriefMotionTrip(){
        val r=LocalTripRecorder()
        for(i in 0..50)sample(r,i*1000L,1f)
        assertFalse(r.recording);assertNull(r.finish())
        for(i in 0..4)sample(r,i*1000L,30f)
        assertFalse(r.recording);assertNull(r.finish())
    }
    @Test fun continuousMeasuredSpeedIntegratesWithoutCoordinates(){
        val r=LocalTripRecorder()
        for(i in 0..20)sample(r,i*1000L,36f)
        assertTrue(r.recording)
        val trip=requireNotNull(r.finish())
        assertEquals(200.0,trip.estimatedMetres,0.001)
        assertEquals(20_000L,trip.movingMs)
        assertEquals(0L,trip.unknownMs);assertFalse(r.recording);assertNull(r.finish())
    }
    @Test fun duplicatePoorAndStaleMeasurementsCannotFillGap(){
        val r=LocalTripRecorder()
        for(i in 0..20)sample(r,i*1000L,36f)
        sample(r,20_000L,100f)
        sample(r,21_000L,36f,40f)
        r.observe(TripSpeedSample(22_000L,36f,4f),30_000L,1_800_000_030_000L)
        sample(r,40_000L,36f)
        val trip=requireNotNull(r.finish())
        assertEquals(200.0,trip.estimatedMetres,0.001)
        assertEquals(20_000L,trip.unknownMs)
    }
    @Test fun measuredCrawlAndStopAreSeparateAndAutoFinish(){
        val r=LocalTripRecorder()
        for(i in 0..20)sample(r,i*1000L,36f)
        for(i in 21..30)sample(r,i*1000L,7f)
        for(i in 31..210)assertNull(sample(r,i*1000L,0f))
        val t=requireNotNull(sample(r,211_000L,0f))
        assertEquals(9_000L,t.crawlingMs)
        assertEquals(180_000L,t.stoppedMs)
        assertEquals(2_000L,t.unknownMs)
        assertFalse(r.recording)
    }
    @Test fun lostSignalEndsAtLastMeasurement(){
        val r=LocalTripRecorder()
        for(i in 0..20)sample(r,i*1000L,36f)
        val t=requireNotNull(r.observe(null,140_000L,1_800_000_140_000L))
        assertEquals(20_000L,t.durationMs)
        assertFalse(r.recording)
    }
}
