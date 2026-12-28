package com.lumaos.launcher.core
import org.junit.Assert.*
import org.junit.Test
class EcoMotionTest {
    @Test fun ecoDisablesDecorativeMotionButRespectsAvailableRefresh(){
        val device=DeviceBudget(4096,false,false,0,listOf(60f,120f),reportedThermal=null)
        val budget=PerformancePolicy.select(PerformanceMode.ECO,MotionMode.CINEMATIC,device,true)
        assertEquals(0,budget.level)
        assertEquals(0,budget.durationMs)
        assertEquals(60f,budget.refreshHz,0f)
    }
    @Test fun ultraCanStillUseHighestSupportedRate(){
        val device=DeviceBudget(12000,false,false,0,listOf(60f,90f,120f,144f))
        val budget=PerformancePolicy.select(PerformanceMode.ULTRA,MotionMode.CINEMATIC,device,true)
        assertEquals(3,budget.level);assertEquals(144f,budget.refreshHz,0f)
    }
}
