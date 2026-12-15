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
    @Test fun budgetsBoundDuration(){assertEquals(140,orientationTransitionMillis(1));assertEquals(260,orientationTransitionMillis(2));assertEquals(420,orientationTransitionMillis(3))}
}
