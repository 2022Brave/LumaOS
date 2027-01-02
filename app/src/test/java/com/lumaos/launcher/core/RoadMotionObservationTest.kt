package com.lumaos.launcher.core

import org.junit.Assert.*
import org.junit.Test

class RoadMotionObservationTest{
    private fun s(t:Long,magnitude:Double)=LinearMotionSample(t,magnitude,0.0,0.0)
    @Test fun stationaryCalibrationRequiresContinuousQuietSamples(){
        val c=StationaryMotionCalibration()
        for(i in 0..80)c.accept(s(i*50L,.2))
        assertTrue(c.complete())
        assertEquals(.2,requireNotNull(c.baseline()),.0001)
        val short=StationaryMotionCalibration()
        for(i in 0..30)short.accept(s(i*50L,.2))
        assertNull(short.baseline())
    }
    @Test fun movementOrSensorGapsInvalidateCalibration(){
        val noisy=StationaryMotionCalibration()
        for(i in 0..80)noisy.accept(s(i*50L,if(i==40)2.0 else .1))
        assertNull(noisy.baseline())
        val gapped=StationaryMotionCalibration()
        for(i in 0..40)gapped.accept(s(i*50L,.1))
        for(i in 50..90)gapped.accept(s(i*50L,.1))
        assertNull(gapped.baseline())
    }
    @Test fun magnitudeIsIndependentOfDeviceAxis(){
        assertEquals(5.0,requireNotNull(LinearMotionSample(0,3.0,4.0,0.0).magnitude()),.0001)
        assertEquals(5.0,requireNotNull(LinearMotionSample(0,0.0,3.0,4.0).magnitude()),.0001)
        assertNull(LinearMotionSample(0,Double.NaN,0.0,0.0).magnitude())
    }
    @Test fun sustainedImpulseCountsOnceAndIsNotAConfirmedBump(){
        val a=RoadMotionAccumulator(.2)
        for(i in 0..240){
            val m=when(i){in 40..45->3.5;in 100..100->4.0;in 160..165->3.5;else->.3}
            a.accept(s(i*50L,m))
        }
        val summary=requireNotNull(a.summary())
        assertEquals(12_000L,summary.observedMs)
        assertEquals(2,summary.impulses)
        assertEquals(4.0,summary.peakMps2,.0001)
        assertTrue(summary.rmsMps2>0.3)
    }
    @Test fun noCoverageFromGapsOrInsufficientData(){
        val a=RoadMotionAccumulator(.1)
        for(i in 0..100)a.accept(s(i*50L,.2))
        assertNull(a.summary())
        a.gap()
        for(i in 1000..1100)a.accept(s(i*50L,.2))
        val result=requireNotNull(a.summary())
        assertEquals(10_000L,result.observedMs)
        assertEquals(0,result.impulses)
        assertEquals(.2,result.rmsMps2,.001)
    }
}
