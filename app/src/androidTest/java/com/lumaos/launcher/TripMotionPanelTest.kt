package com.lumaos.launcher

import android.graphics.Bitmap
import android.os.Build
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.unit.dp
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.lumaos.launcher.core.*
import com.lumaos.launcher.ui.*
import java.io.File
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class TripMotionPanelTest{
    @get:Rule val compose=createComposeRule()
    @Test fun simulatedCalibrationStatesRemainExplicit(){
        var state by mutableStateOf(RoadMotionState(RoadMotionPhase.UNAVAILABLE,"Linear acceleration sensor not exposed by this device."))
        var style by mutableStateOf(ShellStyle.RETRO)
        compose.setContent{
            LumaTheme(0,true,style){
                Column(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background).padding(12.dp)){
                    TripMotionPanel(state,false,true,
                        {state=RoadMotionState(RoadMotionPhase.CALIBRATING,"Keep the mounted device still.")},
                        {state=RoadMotionState(RoadMotionPhase.IDLE,"Optional mounted-device noise calibration.")})
                }
            }
        }
        compose.onNodeWithTag("trip-motion-status").assertIsDisplayed()
        compose.onNodeWithText("Calibrate mounted sensor").assertDoesNotExist()
        compose.runOnIdle{state=RoadMotionState(RoadMotionPhase.IDLE,"Optional mounted-device noise calibration.")}
        compose.onNodeWithText("Calibrate mounted sensor").performClick()
        compose.onNodeWithText("Cancel calibration").performClick()
        compose.onNodeWithText("Calibrate mounted sensor").assertIsDisplayed()
        for(theme in ShellStyle.entries){
            compose.runOnIdle{style=theme;state=RoadMotionState(RoadMotionPhase.READY,"Fixture: calibrated for this foreground session.")}
            compose.onNodeWithText("Disable motion observation").assertIsDisplayed()
            compose.waitForIdle()
            val instrumentation=InstrumentationRegistry.getInstrumentation()
            instrumentation.waitForIdleSync()
            val bitmap=checkNotNull(instrumentation.uiAutomation.takeScreenshot())
            try{
                val dir=File(instrumentation.targetContext.filesDir,"visual-audit").apply{mkdirs()}
                File(dir,"motion_observation_${theme.name}_api_${Build.VERSION.SDK_INT}.png").outputStream().use{check(bitmap.compress(Bitmap.CompressFormat.PNG,100,it))}
            }finally{bitmap.recycle()}
        }
    }
}
