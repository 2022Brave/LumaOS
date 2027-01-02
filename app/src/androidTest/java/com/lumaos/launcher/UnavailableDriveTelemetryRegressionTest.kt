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

/** Synthetic only: exercise the independent readout without an OBD adapter or a Google route. */
@RunWith(AndroidJUnit4::class)
class UnavailableDriveTelemetryRegressionTest {
    @get:Rule val compose=createComposeRule()
    @Test fun unavailableMapRetainsEnabledIndependentReadingsAcrossThemes(){
        val instrumentation=InstrumentationRegistry.getInstrumentation()
        val controller=BaseMapController(instrumentation.targetContext).apply{fail("Synthetic unavailable fixture")}
        val enabled=CanvasLayout.default(surface=CanvasSurface.DRIVE).copy(hidden=emptySet())
        var style by mutableStateOf(ShellStyle.RETRO)
        var layout by mutableStateOf(enabled)
        var telemetry by mutableStateOf(DriveTelemetry(1850f,91f,12.5,7.0))
        compose.setContent{
            LumaTheme(0,true,style){
                key(style){
                    Box(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background).padding(8.dp)){
                        V4MapOverlay(LumaViewModel.NativeState(),null,46f,{},{},{},layout,true,
                            driveMode=true,telemetry=telemetry,unavailable=controller)
                    }
                }
            }
        }
        for(theme in ShellStyle.entries){
            compose.runOnIdle{style=theme}
            compose.onNodeWithTag("google-map-retry").performScrollTo().assertIsDisplayed()
            compose.onNodeWithTag("drive-speed").performScrollTo().assertIsDisplayed()
            for(tag in listOf("unavailable-rpm","unavailable-coolant","unavailable-economy")){
                compose.onNodeWithTag(tag).performScrollTo().assertIsDisplayed()
            }
            compose.onNodeWithText("Est. remaining fuel",substring=true).assertDoesNotExist()
            compose.waitForIdle()
            instrumentation.waitForIdleSync()
            val screenshot=checkNotNull(instrumentation.uiAutomation.takeScreenshot())
            try{
                val directory=File(instrumentation.targetContext.filesDir,"visual-audit").apply{mkdirs()}
                File(directory,"unavailable_telemetry_synthetic_${theme.name}_api_${Build.VERSION.SDK_INT}.png").outputStream().use{check(screenshot.compress(Bitmap.CompressFormat.PNG,100,it))}
            }finally{screenshot.recycle()}
        }
        compose.runOnIdle{layout=enabled.copy(hidden=setOf(CanvasWidget.ENGINE,CanvasWidget.TRIP))}
        compose.onNodeWithTag("unavailable-live-telemetry").assertDoesNotExist()
        compose.runOnIdle{layout=enabled;telemetry=DriveTelemetry(Float.NaN,null,Double.NaN,7.0)}
        compose.onNodeWithTag("unavailable-live-telemetry").assertDoesNotExist()
    }
}
