package com.lumaos.launcher

import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.lumaos.launcher.core.*
import com.lumaos.launcher.ui.DestinationReviewPanel
import com.lumaos.launcher.ui.V4CanvasEditor
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class V442RegressionTest {
    @get:Rule val compose=createComposeRule()

    @Test fun destinationPreviewCannotStartUntilGpsIsReady(){
        val gps=mutableStateOf(false)
        var starts=0;var saves=0
        compose.setContent{
            DestinationReviewPanel(Destination("Test destination","Test address",Coordinates(28.5,77.3)),
                gps.value,{starts++},{saves++},{})
        }
        compose.onNodeWithTag("review-start-route").assertIsNotEnabled()
        compose.onNodeWithText("Save").performClick()
        compose.runOnIdle{assertEquals(1,saves);assertEquals(0,starts);gps.value=true}
        compose.onNodeWithTag("review-start-route").assertIsEnabled().performClick()
        compose.runOnIdle{assertEquals(1,starts)}
    }

    @Test fun canvasResetIsDraftUntilExplicitSave(){
        val initial=CanvasLayout.default().changed(CanvasWidget.SPEED,CanvasRect(.74f,.65f,.22f,.27f))
        assertNotEquals(CanvasLayout.default(),initial)
        var applied:CanvasLayout?=null
        var cancels=0;var saves=0
        compose.setContent{V4CanvasEditor(initial,{applied=it},{saves++},onCancel={cancels++})}
        compose.onNodeWithText("Reset").performClick()
        compose.onNodeWithText("Cancel").performClick()
        compose.runOnIdle{assertNull(applied);assertEquals(1,cancels);assertEquals(0,saves)}
        compose.onNodeWithText("Save layout").performClick()
        compose.runOnIdle{assertEquals(CanvasLayout.default(),applied);assertEquals(1,saves)}
    }
}
