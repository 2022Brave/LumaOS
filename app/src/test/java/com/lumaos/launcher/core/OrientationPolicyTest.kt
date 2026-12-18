package com.lumaos.launcher.core
import org.junit.Assert.assertEquals
import org.junit.Test
class OrientationPolicyTest{
    @Test fun reducedMotionIsImmediate(){assertEquals(0,orientationTransitionMillis(0))}
    @Test fun widthClassChangesWithoutRotation(){
        org.junit.Assert.assertTrue(continuityChanged(continuityClass(2,500),continuityClass(2,900)))
        org.junit.Assert.assertFalse(continuityChanged(continuityClass(2,900),continuityClass(2,920)))
        org.junit.Assert.assertFalse(continuityChanged(continuityClass(0,500),continuityClass(2,900)))
        org.junit.Assert.assertTrue(continuityChanged(continuityClass(1,390),continuityClass(2,390)))
    }
    @Test fun motionOffsetsRespectBudget(){assertEquals(0f,continuityOffsetDp(0),0f);assertEquals(4f,continuityOffsetDp(1),0f);assertEquals(12f,continuityOffsetDp(3),0f)}
    @Test fun chromeReflowRespectsDeviceAndPageBudget(){
        val fast=DeviceBudget(12000,false,false,0,listOf(60f,120f))
        val rich=MotionBudget(3,120f)
        assertEquals(2,continuityChromeLevel("Cockpit",rich,fast))
        assertEquals(1,continuityChromeLevel("Map",rich.copy(level=1),fast))
        assertEquals(0,continuityChromeLevel("Settings",rich,fast))
        assertEquals(0,continuityChromeLevel("Cockpit",rich,fast.copy(memoryMb=4000)))
        assertEquals(0,continuityChromeLevel("Music",rich,fast.copy(thermal=2)))
        assertEquals(0,continuityChromeLevel("Music",rich,fast.copy(powerSave=true)))
        assertEquals(0,continuityChromeLevel("Music",rich,fast.copy(systemAnimations=false)))
    }
    @Test fun budgetsBoundDuration(){assertEquals(140,orientationTransitionMillis(1));assertEquals(260,orientationTransitionMillis(2));assertEquals(420,orientationTransitionMillis(3))}
}
