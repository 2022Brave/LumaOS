package com.lumaos.launcher

import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.material3.Button
import androidx.compose.material3.Text
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.lumaos.launcher.core.*
import com.lumaos.launcher.ui.DestinationReviewPanel
import com.lumaos.launcher.ui.V4CanvasEditor
import com.lumaos.launcher.ui.LocalShellStyle
import com.lumaos.launcher.ui.ShellStyle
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

    @Test fun googleSelectionCannotPersistOrStartWhenSdkUnavailable(){
        compose.setContent{
            DestinationReviewPanel(Destination("Selected Google place","",Coordinates(28.5,77.3)),true,
                {error("Guidance must not start")},{error("Place content must not be saved")},{},
                allowSave=false,guidanceAvailable=false)
        }
        compose.onNodeWithTag("review-start-route").assertIsNotEnabled()
        compose.onNodeWithText("Save").assertDoesNotExist()
    }

    @Test fun expressiveCanvasResetIsDraftUntilExplicitSave()=checkCanvasReset(ShellStyle.EXPRESSIVE)
    @Test fun retroCanvasResetIsDraftUntilExplicitSave()=checkCanvasReset(ShellStyle.RETRO)
    @Test fun glassCanvasResetIsDraftUntilExplicitSave()=checkCanvasReset(ShellStyle.GLASS)

    private fun checkCanvasReset(style:ShellStyle){
        val expected=CanvasLayout.default(CanvasPreset.valueOf(style.name))
        val speed=expected.widgets.getValue(CanvasWidget.SPEED)
        val initial=expected.changed(CanvasWidget.SPEED,speed.copy(y=speed.y-.04f))
        assertNotEquals(expected,initial)
        val visible=mutableStateOf(true)
        var applied:CanvasLayout?=null
        var cancels=0;var saves=0
        compose.setContent{
            CompositionLocalProvider(LocalShellStyle provides style){
                if(visible.value)V4CanvasEditor(initial,{applied=it},{saves++;visible.value=false},
                    onCancel={cancels++;visible.value=false})
                else Button(onClick={visible.value=true}){Text("Edit again")}
            }
        }
        compose.onNodeWithText("Reset").performClick()
        compose.onNodeWithText("Cancel").performClick()
        compose.runOnIdle{assertNull(applied);assertEquals(1,cancels);assertEquals(0,saves)}
        compose.onNodeWithText("Edit again").performClick()
        compose.onNodeWithText("Save layout").performClick()
        compose.runOnIdle{assertEquals(initial,applied);assertEquals(1,saves)}
        compose.onNodeWithText("Edit again").performClick()
        compose.onNodeWithText("Reset").performClick()
        compose.onNodeWithText("Save layout").performClick()
        compose.runOnIdle{assertEquals(expected,applied);assertEquals(2,saves)}
    }

    @Test fun driveViewportAndVisibilityPersistSeparatelyByThemeAndOrientation(){
        val context=androidx.test.platform.app.InstrumentationRegistry.getInstrumentation().targetContext
        val prefs=context.getSharedPreferences("drive_canvas_regression",0)
        prefs.edit().clear().commit()
        val saved=CanvasLayout.default(CanvasPreset.RETRO,CanvasSurface.DRIVE,false)
            .setVisible(CanvasWidget.JOURNEY,false).copy(mapViewport=DriveMapViewport(.75f,.6f,1f,0f))
        com.lumaos.launcher.ui.saveCanvas(prefs,false,saved,ShellStyle.RETRO,CanvasSurface.DRIVE)
        val restored=com.lumaos.launcher.ui.loadCanvas(prefs,false,ShellStyle.RETRO,CanvasSurface.DRIVE)
        assertEquals(saved.mapViewport,restored.mapViewport)
        assertFalse(restored.isVisible(CanvasWidget.JOURNEY))
        assertEquals(DriveMapViewport(),com.lumaos.launcher.ui.loadCanvas(prefs,true,ShellStyle.RETRO,CanvasSurface.DRIVE).mapViewport)
        assertEquals(DriveMapViewport(),com.lumaos.launcher.ui.loadCanvas(prefs,false,ShellStyle.GLASS,CanvasSurface.DRIVE).mapViewport)
        assertEquals(3,com.lumaos.launcher.ui.loadCanvas(prefs,false,ShellStyle.RETRO,CanvasSurface.MAP).widgets.size)
        prefs.edit().clear().commit()
    }
}
