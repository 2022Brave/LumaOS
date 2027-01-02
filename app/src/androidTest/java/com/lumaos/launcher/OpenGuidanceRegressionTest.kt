package com.lumaos.launcher

import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.lumaos.launcher.core.*
import com.lumaos.launcher.ui.*
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class OpenGuidanceRegressionTest{
    @get:Rule val compose=createComposeRule()
    @Test fun actualBandRetainsReturnActionWhileSuppressingExpiredInstruction(){
        val now=mutableLongStateOf(100L)
        val snap=mutableStateOf(OpenGuidanceSnapshot(OpenGuidancePhase.GUIDING,"Test destination",
            instruction="Turn left",nextDistanceM=150.0,remainingM=2000.0,remainingSeconds=120.0,
            fixDeadlineElapsedMs=1000,direction=OpenManeuverDirection.LEFT))
        var opens=0
        compose.setContent{
            LumaTheme(0,true,ShellStyle.EXPRESSIVE){OpenGuidanceBand(snap.value,now.longValue,{opens++})}
        }
        compose.onNodeWithTag("open-guidance-band").assertIsDisplayed()
        compose.onNodeWithText("Turn left",substring=true).assertExists()
        compose.onNodeWithText("2 min",substring=true).assertExists()
        compose.onNodeWithTag("open-guidance-return").performClick()
        compose.runOnIdle{assertEquals(1,opens);now.longValue=1001L}
        compose.onNodeWithText("Turn left",substring=true).assertDoesNotExist()
        compose.onNodeWithText("2 min",substring=true).assertDoesNotExist()
        compose.onNodeWithText("Waiting for current GPS guidance",substring=true).assertExists()
        compose.onNodeWithTag("open-guidance-return").assertIsEnabled()
        compose.runOnIdle{snap.value=snap.value.copy(phase=OpenGuidancePhase.IDLE)}
        compose.onNodeWithTag("open-guidance-band").assertDoesNotExist()
    }
}
