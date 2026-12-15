package com.lumaos.launcher.core
import org.junit.Assert.*
import org.junit.Test
class PerformancePolicyTest{
    private val high=DeviceBudget(12000,false,false,0,listOf(60f,90f,120f,144f))
    @Test fun honorsDisplayModes(){assertEquals(144f,PerformancePolicy.select(PerformanceMode.ADAPTIVE,MotionMode.CINEMATIC,high,true).refreshHz,0f);assertEquals(120f,PerformancePolicy.select(PerformanceMode.PERFORMANCE,MotionMode.CINEMATIC,high,true).refreshHz,0f)}
    @Test fun constrained(){val b=PerformancePolicy.select(PerformanceMode.ULTRA,MotionMode.CINEMATIC,high.copy(memoryMb=4000),true);assertEquals(60f,b.refreshHz,0f);assertEquals(1,b.level)}
    @Test fun motionReduced(){assertEquals(0,PerformancePolicy.select(PerformanceMode.ULTRA,MotionMode.CINEMATIC,high.copy(systemAnimations=false),true).level);assertEquals(1,PerformancePolicy.select(PerformanceMode.ULTRA,MotionMode.CINEMATIC,high,false).level);assertEquals(2,PerformancePolicy.select(PerformanceMode.BALANCED,MotionMode.CINEMATIC,high,true).level)}
    @Test fun thermalDerating(){
        val warm=PerformancePolicy.select(PerformanceMode.ULTRA,MotionMode.CINEMATIC,high.copy(thermal=2),true)
        assertEquals(60f,warm.refreshHz,0f);assertEquals(1,warm.level)
        val severe=PerformancePolicy.select(PerformanceMode.ULTRA,MotionMode.CINEMATIC,high.copy(thermal=4),true)
        assertEquals(60f,severe.refreshHz,0f);assertEquals(0,severe.level)
    }
    @Test fun noUnsupportedRefresh(){assertEquals(90f,PerformancePolicy.select(PerformanceMode.ECO,MotionMode.FLUID,high.copy(refreshRates=listOf(90f)),true).refreshHz,0f)}
}
