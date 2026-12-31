package com.lumaos.launcher.core

import org.junit.Assert.assertEquals
import org.junit.Test

class ControlFeedbackPolicyTest {
    @Test fun constrainedFeedbackSnapsImmediately() {
        assertEquals(0,controlFeedbackDuration(false,true))
        assertEquals(0,controlFeedbackDuration(false,false))
    }
    @Test fun decorativeFeedbackIsFastAndAsymmetric() {
        assertEquals(90,controlFeedbackDuration(true,true))
        assertEquals(180,controlFeedbackDuration(true,false))
    }
}
