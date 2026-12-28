package com.lumaos.launcher.core
import org.junit.Assert.*
import org.junit.Test
class BuildEditionTest{
    private val fast=DeviceBudget(12000,false,false,0,listOf(60f,90f,120f,144f))
    @Test fun liteAlwaysUsesStaticConservativeBudget(){
        val resolved=editionMotionBudget(BuildEdition.LITE,PerformanceMode.ULTRA,MotionMode.CINEMATIC,fast,true)
        assertEquals(0,resolved.level);assertEquals(60f,resolved.refreshHz,.01f)
        assertFalse(editionMapOpticsAllowed(BuildEdition.LITE,35,fast,MotionBudget(3,144f)))
    }
    @Test fun ultraRetainsHardwareAndThermalConstraints(){
        assertEquals(PerformanceMode.ULTRA,editionDefaultMode(BuildEdition.ULTRA))
        assertEquals(144f,editionMotionBudget(BuildEdition.ULTRA,PerformanceMode.ULTRA,MotionMode.ADAPTIVE,fast,true).refreshHz,.01f)
        val hot=fast.copy(thermal=3,reportedThermal=3)
        val limited=editionMotionBudget(BuildEdition.ULTRA,PerformanceMode.ULTRA,MotionMode.ADAPTIVE,hot,true)
        assertEquals(60f,limited.refreshHz,.01f);assertTrue(limited.level<=1)
        assertFalse(editionMapOpticsAllowed(BuildEdition.ULTRA,35,hot,limited))
        assertFalse(editionMapOpticsAllowed(BuildEdition.ULTRA,35,fast.copy(reportedThermal=null),MotionBudget(3,144f)))
        assertTrue(editionMapOpticsAllowed(BuildEdition.ULTRA,35,fast,MotionBudget(3,144f)))
    }
    @Test fun decorativeMotionRequiresVerifiedStopAndHeadroom(){
        val full=MotionBudget(3,144f)
        assertTrue(editionPolishAllowed(BuildEdition.ULTRA,fast,full,true,false))
        assertTrue(editionPolishAllowed(BuildEdition.UNIVERSAL,fast,full,true,false))
        assertFalse(editionPolishAllowed(BuildEdition.LITE,fast,full,true,false))
        assertFalse(editionPolishAllowed(BuildEdition.ULTRA,fast,full,false,false))
        assertFalse(editionPolishAllowed(BuildEdition.ULTRA,fast,full,true,true))
        assertFalse(editionPolishAllowed(BuildEdition.ULTRA,fast.copy(memoryMb=4096),full,true,false))
        assertFalse(editionPolishAllowed(BuildEdition.ULTRA,fast.copy(memoryPressure=true),full,true,false))
        assertFalse(editionPolishAllowed(BuildEdition.ULTRA,fast.copy(powerSave=true),full,true,false))
        assertFalse(editionPolishAllowed(BuildEdition.ULTRA,fast.copy(reportedThermal=null),full,true,false))
        assertFalse(editionPolishAllowed(BuildEdition.ULTRA,fast.copy(thermal=2,reportedThermal=2),full,true,false))
        assertFalse(editionPolishAllowed(BuildEdition.ULTRA,fast,MotionBudget(1,60f),true,false))
    }
}
