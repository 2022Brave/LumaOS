package com.lumaos.launcher.core

import org.junit.Assert.*
import org.junit.Test

class AdaptiveDisplayTest {
    private val tablet=DeviceBudget(8192,false,false,0,listOf(60f,120f,144f))
    private fun hint(d:DeviceBudget,api:Int=35)=refreshHint(api,d,
        PerformancePolicy.select(PerformanceMode.ADAPTIVE,MotionMode.ADAPTIVE,d,true))

    @Test fun honorsDisplayAndResourceLimits(){
        assertEquals(144f,requireNotNull(hint(tablet)),.01f)
        assertEquals(120f,requireNotNull(hint(tablet.copy(refreshRates=listOf(60f,120f)))),.01f)
        assertNull(hint(tablet,30))
        assertNull(hint(tablet.copy(memoryMb=4096)))
        assertNull(hint(tablet.copy(lowRam=true)))
        assertNull(hint(tablet.copy(thermal=2)))
        assertNull(hint(tablet.copy(powerSave=true)))
        assertNull(hint(tablet.copy(systemAnimations=false)))
        assertNull(hint(tablet.copy(refreshRates=listOf(60f,Float.NaN))))
    }

    @Test fun tabletMapGetsExtraWidth(){
        assertEquals(.24f,instrumentFraction(1024f),.001f)
        assertEquals(.18f,instrumentFraction(1600f),.001f)
        assertEquals(.16f,instrumentFraction(2400f),.001f)
        assertEquals(.24f,instrumentFraction(Float.NaN),.001f)
    }
}
