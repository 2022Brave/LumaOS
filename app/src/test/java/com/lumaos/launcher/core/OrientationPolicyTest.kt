package com.lumaos.launcher.core
import org.junit.Assert.assertEquals
import org.junit.Test
class OrientationPolicyTest{
    @Test fun reducedMotionIsImmediate(){assertEquals(0,orientationTransitionMillis(0))}
    @Test fun budgetsBoundDuration(){assertEquals(140,orientationTransitionMillis(1));assertEquals(260,orientationTransitionMillis(2));assertEquals(420,orientationTransitionMillis(3))}
}
