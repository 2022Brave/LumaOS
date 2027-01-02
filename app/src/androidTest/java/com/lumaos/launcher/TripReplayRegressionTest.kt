package com.lumaos.launcher

import android.graphics.Bitmap
import android.os.Build
import androidx.compose.foundation.background
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.SemanticsActions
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
class TripReplayRegressionTest {
    @get:Rule val compose=createComposeRule()
    @Test fun scrubOwnedSyntheticTraceAcrossThemes(){
        val trace=TripTrace(listOf(TripTracePoint(0,0.0,0.0,true),TripTracePoint(5000,40.0,0.0,false),
            TripTracePoint(10000,60.0,35.0,false),TripTracePoint(30000,100.0,75.0,true),
            TripTracePoint(35000,160.0,75.0,false)),false)
        var style by mutableStateOf(ShellStyle.RETRO)
        compose.setContent{
            LumaTheme(0,true,style){
                key(style){Column(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background).padding(12.dp).verticalScroll(rememberScrollState())){RelativeTripReplay(trace)}}
            }
        }
        for(theme in ShellStyle.entries){
            compose.runOnIdle{style=theme}
            compose.onNodeWithTag("relative-trip-replay").assertIsDisplayed()
            compose.onNodeWithTag("trip-replay-scrub").performScrollTo().performSemanticsAction(SemanticsActions.SetProgress){it(3f)}
            compose.onNodeWithText("Sample 4/5",substring=true).performScrollTo().assertIsDisplayed()
            compose.onNodeWithTag("trace-spatial-summary").performScrollTo().assertIsDisplayed()
            compose.onNodeWithTag("trip-radius-100").performScrollTo().performClick()
            compose.onNodeWithText("4 recorded samples within 100 m").performScrollTo().assertIsDisplayed()
            compose.waitForIdle()
            val instrumentation=InstrumentationRegistry.getInstrumentation()
            instrumentation.waitForIdleSync()
            val bitmap=checkNotNull(instrumentation.uiAutomation.takeScreenshot())
            try{
                val dir=File(instrumentation.targetContext.filesDir,"visual-audit").apply{mkdirs()}
                File(dir,"relative_trip_${theme.name}_api_${Build.VERSION.SDK_INT}.png").outputStream().use{check(bitmap.compress(Bitmap.CompressFormat.PNG,100,it))}
            }finally{bitmap.recycle()}
        }
    }
}
