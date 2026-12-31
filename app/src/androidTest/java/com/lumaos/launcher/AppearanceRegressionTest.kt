package com.lumaos.launcher

import android.content.pm.ActivityInfo
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createEmptyComposeRule
import androidx.test.core.app.ActivityScenario
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.lumaos.launcher.ui.LiveMapIdentity
import com.lumaos.launcher.ui.MapSlotIdentity
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class AppearanceRegressionTest{
    private val shellPrefs get()=InstrumentationRegistry.getInstrumentation().targetContext.getSharedPreferences("luma_ui",0)
    private var oldShell:Boolean=false
    @org.junit.Before fun useCompatibilityShell(){oldShell=shellPrefs.getBoolean("legacy_shell",false);shellPrefs.edit().putBoolean("legacy_shell",true).commit()}
    @org.junit.After fun restoreShell(){shellPrefs.edit().putBoolean("legacy_shell",oldShell).commit()}

    @get:Rule val compose=createEmptyComposeRule()

    private fun hasLiveMap():Boolean=
        BuildConfig.MAPS_CONFIGURED&&compose.onAllNodesWithTag("live-map",useUnmergedTree=true).fetchSemanticsNodes().isNotEmpty()

    private fun assertMapSurface(){
        if(hasLiveMap()){
            compose.onNodeWithTag("live-map").assertIsDisplayed()
            compose.onNodeWithTag("google-map-unavailable").assertDoesNotExist()
        }else{
            compose.onNodeWithTag("google-map-unavailable").assertIsDisplayed()
            compose.onNodeWithTag("live-map").assertDoesNotExist()
        }
    }

    private fun mapSlotIdentities():Pair<Int,Int?>{
        assertMapSurface()
        return if(hasLiveMap()){
            val cfg=compose.onNodeWithTag("live-map",useUnmergedTree=true).assertIsDisplayed().fetchSemanticsNode().config
            cfg[MapSlotIdentity] to cfg[LiveMapIdentity]
        }else{
            val cfg=compose.onNodeWithTag("google-map-unavailable",useUnmergedTree=true).assertIsDisplayed().fetchSemanticsNode().config
            cfg[MapSlotIdentity] to null
        }
    }
    @Test fun cockpitControlsStayBelowVisibleStatusBar(){
        val prefs=InstrumentationRegistry.getInstrumentation().targetContext.getSharedPreferences("luma_ui",0)
        prefs.edit().putBoolean("startup_animation",false).putBoolean("immersive_restored_208",true)
            .putBoolean("auto_immersive",false).commit()
        ActivityScenario.launch(MainActivity::class.java).use{scenario->
                compose.onNodeWithContentDescription("Cockpit").performClick()
            compose.onNodeWithTag("page-Cockpit").assertIsDisplayed()
            var statusHeight=0
            scenario.onActivity{activity->
                val insets=checkNotNull(androidx.core.view.ViewCompat.getRootWindowInsets(activity.window.decorView))
                statusHeight=insets.getInsets(androidx.core.view.WindowInsetsCompat.Type.statusBars()).top
            }
            val bounds=compose.onNodeWithTag("page-Cockpit").fetchSemanticsNode().boundsInWindow
            assertTrue("Cockpit overlaps system clock",bounds.top+1f>=statusHeight)
            val dock=compose.onNodeWithContentDescription("Cockpit").fetchSemanticsNode().boundsInWindow
            assertTrue("Dock overlaps status icons",dock.top+1f>=statusHeight)
        }
    }

    @Test fun appearanceSelectionWithoutParkedConfirmationAndPersistence(){
        val prefs=InstrumentationRegistry.getInstrumentation().targetContext.getSharedPreferences("luma_ui",0)
        prefs.edit().putBoolean("startup_animation",false).putBoolean("immersive_restored_208",true).putBoolean("auto_immersive",false).putInt("palette",0).putString("theme_mode","DARK").commit()
        ActivityScenario.launch(MainActivity::class.java).use{scenario->
                compose.onNodeWithContentDescription("Cockpit").performClick()
            compose.onNodeWithContentDescription("Settings").performClick()
            compose.onNodeWithText("Appearance",substring=false).performClick()
            compose.onNodeWithTag("page-Settings").assertIsDisplayed()
            compose.onNodeWithText("Enable parked visual setup").assertDoesNotExist()
            compose.onNodeWithTag("settings-list").performScrollToNode(hasTestTag("palette-1"))
            compose.onNodeWithTag("palette-1").assertIsEnabled().performClick().assertIsSelected()
            compose.runOnIdle{assertEquals(1,prefs.getInt("palette",-1))}
            compose.onNodeWithTag("settings-list").performScrollToNode(hasText("Light",substring=false))
            compose.onNodeWithText("Light",substring=false).performClick()
            compose.runOnIdle{assertEquals("LIGHT",prefs.getString("theme_mode",""))}
            scenario.recreate()
            compose.onNodeWithTag("page-Settings").assertIsDisplayed()
            compose.onNodeWithTag("settings-list").performScrollToNode(hasTestTag("palette-1"))
            compose.onNodeWithTag("palette-1").assertIsSelected()
        }
    }
    @Test fun dashboardControlsDoNotRequireGps(){
        val prefs=InstrumentationRegistry.getInstrumentation().targetContext.getSharedPreferences("luma_ui",0)
        prefs.edit().putBoolean("startup_animation",false).putBoolean("immersive_restored_208",true).putBoolean("auto_immersive",false).putBoolean("auto_immersive",false).commit()
        ActivityScenario.launch(MainActivity::class.java).use{
                compose.onNodeWithContentDescription("Cockpit").performClick()
            compose.onNodeWithContentDescription("Settings").performClick()
            compose.onNodeWithTag("settings-section-COCKPIT").performClick()
            compose.onNodeWithTag("settings-list").performScrollToNode(hasTestTag("dashboard-weather"))
            compose.onNodeWithTag("dashboard-weather").assertIsEnabled()
            compose.onNodeWithTag("settings-list").performScrollToNode(hasTestTag("dashboard-speed-correction"))
            compose.onNodeWithTag("dashboard-speed-correction").assertIsEnabled()
        }
    }
    @Test fun landscapeMusicPageHasPanel(){
        val prefs=InstrumentationRegistry.getInstrumentation().targetContext.getSharedPreferences("luma_ui",0)
        prefs.edit().putBoolean("startup_animation",false).putBoolean("immersive_restored_208",true).putBoolean("auto_immersive",false).commit()
        ActivityScenario.launch(MainActivity::class.java).use{scenario->
                compose.onNodeWithContentDescription("Cockpit").performClick()
            scenario.onActivity{it.requestedOrientation=ActivityInfo.SCREEN_ORIENTATION_LANDSCAPE}
            compose.onNodeWithContentDescription("Music").performClick()
            compose.onNodeWithTag("full-music-panel").assertIsDisplayed()
            scenario.onActivity{it.requestedOrientation=ActivityInfo.SCREEN_ORIENTATION_PORTRAIT}
            compose.onNodeWithTag("full-music-panel").assertIsDisplayed()
        }
    }
    @Test fun joinedFamiliesKeepMapAndMediaInBothOrientations(){
        val context=InstrumentationRegistry.getInstrumentation().targetContext
        val ui=context.getSharedPreferences("luma_ui",0)
        ui.edit().putBoolean("startup_animation",false).putBoolean("immersive_restored_208",true).putBoolean("auto_immersive",false).putString("theme_mode","LIGHT").commit()
        val cockpit=context.getSharedPreferences("luma_cockpit",0)
        val original=cockpit.getString("family",null)
        val originalLayout=cockpit.getString("layout",null)
        try{
            for(family in listOf("MONOLITH","CONTINUUM","MERIDIAN","ATLAS","APEX")){
                cockpit.edit().putString("family",family).putString("layout","SPLIT").commit()
                ActivityScenario.launch(MainActivity::class.java).use{scenario->
                compose.onNodeWithContentDescription("Cockpit").performClick()
                    compose.onNodeWithTag("joined-"+family).assertIsDisplayed()
                    assertMapSurface()
                    compose.onNodeWithTag("cockpit-music-panel").assertIsDisplayed()
                    scenario.onActivity{it.requestedOrientation=ActivityInfo.SCREEN_ORIENTATION_LANDSCAPE}
                    compose.onNodeWithTag("joined-"+family).assertIsDisplayed()
                    assertMapSurface()
                    compose.onNodeWithTag("cockpit-music-panel").assertIsDisplayed()
                    scenario.onActivity{it.requestedOrientation=ActivityInfo.SCREEN_ORIENTATION_PORTRAIT}
                    compose.onNodeWithTag("joined-"+family).assertIsDisplayed()
                }
            }
        }finally{
            cockpit.edit().putString("family",original).putString("layout",originalLayout).commit()
        }
    }
    @Test fun newCockpitFamiliesAreSelectableWithoutGps(){
        val context=InstrumentationRegistry.getInstrumentation().targetContext
        context.getSharedPreferences("luma_ui",0).edit()
            .putBoolean("startup_animation",false).putBoolean("immersive_restored_208",true)
            .putBoolean("auto_immersive",false).commit()
        val prefs=context.getSharedPreferences("luma_cockpit",0)
        val family=prefs.getString("family",null)
        val layout=prefs.getString("layout",null)
        try{
            ActivityScenario.launch(MainActivity::class.java).use{
                compose.onNodeWithContentDescription("Cockpit").performClick()
                compose.onNodeWithContentDescription("Settings").performClick()
                compose.onNodeWithTag("settings-section-COCKPIT").performClick()
                for(name in listOf("ATLAS","APEX")){
                    val tag="cockpit-family-"+name
                    compose.onNodeWithTag("settings-list").performScrollToNode(hasTestTag(tag))
                    compose.onNodeWithTag(tag).assertIsEnabled().performClick().assertIsSelected()
                    compose.runOnIdle{assertEquals(name,prefs.getString("family",null))}
                }
                compose.onNodeWithContentDescription("Cockpit").performClick()
                compose.onNodeWithTag("joined-APEX").assertIsDisplayed()
                assertMapSurface()
                compose.onNodeWithTag("cockpit-music-panel").assertIsDisplayed()
            }
        }finally{prefs.edit().putString("family",family).putString("layout",layout).commit()}
    }
    @Test fun cockpitAndMapShareNativeView(){
        val context=InstrumentationRegistry.getInstrumentation().targetContext
        context.getSharedPreferences("luma_ui",0).edit()
            .putBoolean("startup_animation",false).putBoolean("immersive_restored_208",true)
            .putBoolean("auto_immersive",false).commit()
        val prefs=context.getSharedPreferences("luma_cockpit",0)
        val family=prefs.getString("family",null)
        val layout=prefs.getString("layout",null)
        try{
            prefs.edit().putString("family","SIGNATURE").putString("layout","SPLIT").commit()
            ActivityScenario.launch(MainActivity::class.java).use{
                compose.onNodeWithContentDescription("Cockpit").performClick()
                val initial=mapSlotIdentities()
                repeat(2){
                    compose.onNodeWithContentDescription("Map").performClick()
                    assertEquals(initial,mapSlotIdentities())
                    compose.onNodeWithContentDescription("Cockpit").performClick()
                    assertEquals(initial,mapSlotIdentities())
                }
            }
        }finally{prefs.edit().putString("family",family).putString("layout",layout).commit()}
    }
    @Test fun repeatedMapRetirementSurvivesActivityRecreation(){
        val context=InstrumentationRegistry.getInstrumentation().targetContext
        context.getSharedPreferences("luma_ui",0).edit()
            .putBoolean("startup_animation",false).putBoolean("immersive_restored_208",true)
            .putBoolean("auto_immersive",false).commit()
        repeat(2){
            ActivityScenario.launch(MainActivity::class.java).use{scenario->
                compose.onNodeWithContentDescription("Cockpit").performClick()
                compose.onNodeWithContentDescription("Map").performClick()
                assertMapSurface()
                compose.onNodeWithContentDescription("Saved").performClick()
                compose.onNodeWithText("Saved places",substring=false).assertIsDisplayed()
                compose.onNodeWithContentDescription("Map").performClick()
                assertMapSurface()
                scenario.recreate()
                assertMapSurface()
            }
            // Exercise the native finalizer after the Activity and AndroidView have retired.
            // Do this on the instrumentation thread, not the UI thread.
            Runtime.getRuntime().gc()
            System.runFinalization()
            InstrumentationRegistry.getInstrumentation().waitForIdleSync()
        }
        ActivityScenario.launch(MainActivity::class.java).use{
                compose.onNodeWithContentDescription("Cockpit").performClick()
            compose.onNodeWithContentDescription("Settings").performClick()
            compose.onNodeWithTag("page-Settings").assertIsDisplayed()
        }
    }
    @Test fun rapidPageSwitchAndRotateKeepsContent(){
        val prefs=InstrumentationRegistry.getInstrumentation().targetContext.getSharedPreferences("luma_ui",0)
        prefs.edit().putBoolean("startup_animation",false).putBoolean("immersive_restored_208",true).putBoolean("auto_immersive",false).commit()
        ActivityScenario.launch(MainActivity::class.java).use{scenario->
                compose.onNodeWithContentDescription("Cockpit").performClick()
            repeat(3){
                compose.onNodeWithContentDescription("Saved").performClick()
                compose.onNodeWithText("Saved places",substring=false).assertIsDisplayed()
                compose.onNodeWithContentDescription("Settings").performClick()
                compose.onNodeWithText("Appearance",substring=false).assertIsDisplayed()
                compose.onNodeWithContentDescription("Map").performClick()
                compose.onNodeWithText("Find destination",substring=false).assertIsDisplayed()
            }
            scenario.onActivity{it.requestedOrientation=ActivityInfo.SCREEN_ORIENTATION_LANDSCAPE}
            compose.onNodeWithText("Find destination",substring=false).assertIsDisplayed()
            scenario.onActivity{it.requestedOrientation=ActivityInfo.SCREEN_ORIENTATION_PORTRAIT}
            compose.onNodeWithContentDescription("Saved").performClick()
            compose.onNodeWithText("Saved places",substring=false).assertIsDisplayed()
            scenario.onActivity{it.requestedOrientation=ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED}
        }
    }
}
