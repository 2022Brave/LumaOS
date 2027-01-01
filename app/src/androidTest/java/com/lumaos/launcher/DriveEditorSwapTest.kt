package com.lumaos.launcher
import android.graphics.Bitmap
import android.os.Build
import androidx.compose.runtime.*
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.lumaos.launcher.core.*
import com.lumaos.launcher.ui.*
import java.io.File
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class DriveEditorSwapTest{
    @get:Rule val compose=createComposeRule()
    @Test fun accessibleSwapIsDraftUntilSave(){
        val initial=CanvasLayout(mapOf(CanvasWidget.TURN to CanvasRect(.02f,.02f,.50f,.25f),
            CanvasWidget.JOURNEY to CanvasRect(.02f,.40f,.50f,.25f),CanvasWidget.SPEED to CanvasRect(.70f,.60f,.25f,.25f)))
        var applied:CanvasLayout?=null
        var style by mutableStateOf(ShellStyle.EXPRESSIVE)
        compose.setContent{LumaTheme(0,true,style){V4CanvasEditor(initial,{applied=it},{},surface=CanvasSurface.DRIVE)}}
        for(theme in ShellStyle.entries){
            compose.runOnIdle{style=theme}
            compose.waitForIdle()
            val instrumentation=InstrumentationRegistry.getInstrumentation()
            instrumentation.waitForIdleSync()
            val bitmap=checkNotNull(instrumentation.uiAutomation.takeScreenshot())
            try{
                val dir=File(instrumentation.targetContext.filesDir,"visual-audit").apply{mkdirs()}
                File(dir,"drive_editor_${theme.name}_api_${Build.VERSION.SDK_INT}.png").outputStream().use{check(bitmap.compress(Bitmap.CompressFormat.PNG,100,it))}
            }finally{bitmap.recycle()}
        }
        compose.onNodeWithTag("canvas-swap-JOURNEY").performScrollTo().performClick()
        compose.runOnIdle{assertNull(applied)}
        compose.onNodeWithText("Save layout").performClick()
        compose.runOnIdle{assertEquals(swapCanvasPositions(initial,CanvasWidget.TURN,CanvasWidget.JOURNEY).layout,applied)}
    }
}
