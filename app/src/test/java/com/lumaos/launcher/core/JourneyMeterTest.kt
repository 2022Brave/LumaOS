package com.lumaos.launcher.core
import org.junit.Assert.*
import org.junit.Test
class JourneyMeterTest {
    @Test fun integratesMeasuredRates(){
        val meter=JourneyMeter(0)
        for(t in 0L..360000L step 1000L){meter.speed(t,60.0);meter.fuel(t,6.0)}
        val result=meter.finish(360000)!!
        assertEquals(6000L,result.distanceMetres)
        assertEquals(600L,result.fuelMillilitres!!)
    }
    @Test fun missingFuelIsUnknownAndStaleSpeedRejected(){
        val a=JourneyMeter(0);a.speed(0,60.0);a.speed(5000,60.0)
        assertNull(a.finish(5000)!!.fuelMillilitres)
        val b=JourneyMeter(0);b.speed(0,60.0);b.speed(20000,60.0)
        assertNull(b.finish(20000))
    }
    @Test fun duplicateReadingDoesNotAddDistance(){
        val a=JourneyMeter(0);a.speed(0,36.0);a.speed(0,36.0);a.speed(1000,36.0)
        assertEquals(10L,a.finish(1000)!!.distanceMetres)
    }
}
