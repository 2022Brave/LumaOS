package com.lumaos.launcher

import android.graphics.Bitmap
import android.os.Build
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.unit.dp
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.lumaos.launcher.ui.LocalLumaDark
import com.lumaos.launcher.ui.LocalOpticalLevel
import com.lumaos.launcher.ui.LocalShellStyle
import com.lumaos.launcher.ui.LocalV4DecorativeMotion
import com.lumaos.launcher.ui.ShellStyle
import com.lumaos.launcher.ui.V4Dock
import com.lumaos.launcher.ui.design.*
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import java.io.File

/** Synthetic, app-owned optical target. No Google imagery, real album art or other-app content. */
@RunWith(AndroidJUnit4::class)
class WaterDropControlsTest {
    @get:Rule val compose=createComposeRule()

    @Test fun nativeControlSemanticsRemainAuthoritative(){
        var checked by mutableStateOf(false)
        var volume by mutableFloatStateOf(.25f)
        var page by mutableStateOf("Map")
        compose.setContent{
            val tokens=remember{createLumaTokens(0,true,ShellStyle.GLASS)}
            CompositionLocalProvider(LocalLumaTokens provides tokens,LocalShellStyle provides ShellStyle.GLASS){
                MaterialTheme(colorScheme=tokens.colors.scheme){
                    Column(Modifier.fillMaxSize().background(tokens.colors.scheme.background).padding(8.dp)){
                        LumaToggle("Test switch",checked,{checked=it},Modifier.testTag("optical-switch"))
                        LumaToggle("Unavailable switch",false,{error("Disabled control invoked")},Modifier.testTag("disabled-optical-switch"),enabled=false)
                        LumaSlider(volume,{volume=it},0f..1f,"Test volume",Modifier.testTag("optical-slider"))
                        V4Dock(page,{page=it})
                    }
                }
            }
        }
        compose.onNodeWithTag("optical-switch").assertIsOff().performClick().assertIsOn()
        compose.onNodeWithTag("disabled-optical-switch").assertIsNotEnabled().assertIsOff()
        compose.onNodeWithTag("optical-slider").performSemanticsAction(SemanticsActions.SetProgress){it(.75f)}
        compose.runOnIdle{assertEquals(.75f,volume,.001f);assertTrue(checked)}
        compose.onNodeWithContentDescription("Map").assertIsSelected()
        compose.onNodeWithContentDescription("Music").performClick().assertIsSelected()
        compose.onNodeWithContentDescription("Map").assertIsNotSelected()
        compose.runOnIdle{assertEquals("Music",page)}
    }

    @Test fun captureOwnedOpticalTarget(){
        val artwork=Bitmap.createBitmap(160,120,Bitmap.Config.ARGB_8888).apply{
            val colors=intArrayOf(0xFF0C1630.toInt(),0xFF98D5DD.toInt(),0xFF31567E.toInt(),0xFFE0A876.toInt())
            for(y in 0 until height)for(x in 0 until width)setPixel(x,y,colors[((x+y/3)/16)%colors.size])
        }
        compose.setContent{
            val tokens=remember{createLumaTokens(0,true,ShellStyle.GLASS)}
            CompositionLocalProvider(LocalLumaTokens provides tokens,LocalShellStyle provides ShellStyle.GLASS,
                LocalLumaDark provides true,LocalOpticalLevel provides 2,LocalV4DecorativeMotion provides true){
                MaterialTheme(colorScheme=tokens.colors.scheme){
                    ArtworkGlassStage(artwork,Modifier.fillMaxSize()){
                        Image(artwork.asImageBitmap(),null,Modifier.matchParentSize(),contentScale=ContentScale.Crop)
                        LumaSurface(Modifier.align(Alignment.Center).fillMaxWidth(.72f).height(160.dp).testTag("owned-optical-fixture")){
                            Column(Modifier.fillMaxSize().padding(16.dp),verticalArrangement=Arrangement.SpaceEvenly){
                                Text("Water Drop",color=Color.White)
                                LumaAction("Optical control",{},Modifier.fillMaxWidth())
                            }
                        }
                    }
                }
            }
        }
        compose.onNodeWithTag("owned-optical-fixture").assertIsDisplayed()
        compose.waitForIdle()
        val instrumentation=InstrumentationRegistry.getInstrumentation()
        instrumentation.waitForIdleSync()
        android.os.SystemClock.sleep(300)
        val screenshot=checkNotNull(instrumentation.uiAutomation.takeScreenshot())
        try{
            val dir=File(instrumentation.targetContext.filesDir,"visual-audit").apply{mkdirs()}
            File(dir,"owned_optical_target_api_${Build.VERSION.SDK_INT}.png").outputStream().use{
                check(screenshot.compress(Bitmap.CompressFormat.PNG,100,it))
            }
        }finally{screenshot.recycle()}
        // The artwork remains alive for the Compose activity until rule teardown.
    }
}
