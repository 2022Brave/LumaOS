package com.lumaos.launcher

import android.content.pm.ActivityInfo
import android.content.res.Configuration
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createEmptyComposeRule
import androidx.test.core.app.ActivityScenario
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import org.junit.*
import org.junit.runner.RunWith
import org.junit.Assert.assertTrue
import org.junit.Assert.assertEquals
import com.lumaos.launcher.core.RefuelEntry
import com.lumaos.launcher.data.VehicleLedgerStore

@RunWith(AndroidJUnit4::class)
class V4LauncherRegressionTest {
    @get:Rule val compose=createEmptyComposeRule()
    private val prefs get()=InstrumentationRegistry.getInstrumentation().targetContext.getSharedPreferences("luma_ui",0)
    @Before fun setup(){prefs.edit().putBoolean("legacy_shell",false).putBoolean("startup_animation",false).putBoolean("auto_immersive",false).putBoolean("immersive_restored_208",true).commit()}
    @Test fun driveStatusIsOverlayOnFullViewportInEveryTheme(){
        val chosen=prefs.getString("shell_style",null)
        val explicit=prefs.getBoolean("v4_design_selected",false)
        try {
            for(style in listOf("RETRO","EXPRESSIVE","GLASS")){
                prefs.edit().putString("shell_style",style).putBoolean("v4_design_selected",true).commit()
                ActivityScenario.launch(MainActivity::class.java).use{scenario->
                    scenario.onActivity{it.requestedOrientation=ActivityInfo.SCREEN_ORIENTATION_LANDSCAPE}
                    compose.waitUntil(timeoutMillis=10000){
                        var actual=Configuration.ORIENTATION_UNDEFINED
                        scenario.onActivity{actual=it.resources.configuration.orientation}
                        actual==Configuration.ORIENTATION_LANDSCAPE
                    }
                    compose.onNodeWithTag("home-grid").performScrollToNode(hasTestTag("home-Cockpit"))
                    compose.onNodeWithTag("home-Cockpit").performClick()
                    val drive=compose.onNodeWithTag("v4-drive").assertIsDisplayed().fetchSemanticsNode().boundsInRoot
                    val viewport=compose.onNodeWithTag("drive-map-viewport").assertIsDisplayed().fetchSemanticsNode().boundsInRoot
                    val status=compose.onNodeWithTag("drive-status-bar").assertIsDisplayed().fetchSemanticsNode().boundsInRoot
                    assertTrue("$style map viewport must begin at the display edge",kotlin.math.abs(drive.top-viewport.top)<2f&&kotlin.math.abs(drive.left-viewport.left)<2f)
                    assertTrue("$style map viewport must fill the display",kotlin.math.abs(drive.width-viewport.width)<2f&&kotlin.math.abs(drive.height-viewport.height)<2f)
                    assertTrue("$style status strip must overlay the map",status.top>=viewport.top-1f&&status.bottom<=viewport.bottom+1f)
                    compose.onNodeWithTag("drive-media-player").assertIsDisplayed()
                }
            }
        }finally{prefs.edit().putString("shell_style",chosen).putBoolean("v4_design_selected",explicit).commit()}
    }

    @Test fun modernHomeShowsSixActionsWithoutDuplicateDockAcrossRotation(){
        ActivityScenario.launch(MainActivity::class.java).use{scenario->
            for(o in listOf(ActivityInfo.SCREEN_ORIENTATION_LANDSCAPE,ActivityInfo.SCREEN_ORIENTATION_PORTRAIT)){
                scenario.onActivity{it.requestedOrientation=o}
                val expected=if(o==ActivityInfo.SCREEN_ORIENTATION_LANDSCAPE)Configuration.ORIENTATION_LANDSCAPE else Configuration.ORIENTATION_PORTRAIT
                compose.waitUntil(timeoutMillis=10000){
                    var actual=Configuration.ORIENTATION_UNDEFINED
                    scenario.onActivity{actual=it.resources.configuration.orientation}
                    actual==expected
                }
                compose.waitForIdle()
                compose.onNodeWithTag("page-Home").assertIsDisplayed()
                compose.onNodeWithTag("home-grid").performScrollToIndex(0)
                var density=0f
                scenario.onActivity{density=it.resources.displayMetrics.density}
                for(p in listOf("Map","Phone","Music","Cockpit","Vehicle","Apps")){
                    compose.onNodeWithTag("home-grid").performScrollToNode(hasTestTag("home-$p"))
                    val bounds=compose.onNodeWithTag("home-$p").assertIsDisplayed().fetchSemanticsNode().boundsInRoot
                    assertTrue("$p touch target",bounds.width>=48*density-1&&bounds.height>=48*density-1)
                    compose.onAllNodesWithContentDescription(p).assertCountEquals(1)
                }
                compose.onNodeWithTag("home-Settings").assertIsDisplayed()
                for(shortcut in listOf("Bluetooth","Wi-Fi","GPS","Weather")){
                    val bounds=compose.onNodeWithTag("home-quick-$shortcut").assertIsDisplayed().fetchSemanticsNode().boundsInRoot
                    assertTrue("$shortcut touch target",bounds.width>=48*density-1&&bounds.height>=48*density-1)
                }
            }
        }
    }
    @Test fun everyDesignKeepsAllHomeShortcutsAvailable(){
        val selected=prefs.getString("shell_style",null)
        val explicit=prefs.getBoolean("v4_design_selected",false)
        try {
            for(style in listOf("RETRO","EXPRESSIVE","GLASS")){
                prefs.edit().putString("shell_style",style).putBoolean("v4_design_selected",true).commit()
                ActivityScenario.launch(MainActivity::class.java).use{
                    compose.onNodeWithTag("home-layout-$style").assertIsDisplayed()
                    for(p in listOf("Map","Phone","Music","Cockpit","Vehicle","Apps")){
                        compose.onNodeWithTag("home-grid").performScrollToNode(hasTestTag("home-$p"))
                        compose.onNodeWithTag("home-$p").assertIsDisplayed().assertHasClickAction()
                    }
                    for(quick in listOf("Bluetooth","Wi-Fi","GPS","Weather"))
                        compose.onNodeWithTag("home-quick-$quick").assertIsDisplayed().assertHasClickAction()
                    compose.onNodeWithTag("home-Settings").performClick()
                    for(section in listOf("APPEARANCE","COCKPIT","NAVIGATION","MUSIC","CONNECTIVITY","PERFORMANCE","PERMISSIONS","UPDATE","ADVANCED")){
                        compose.onNodeWithTag("settings-list").performScrollToNode(hasTestTag("settings-section-$section"))
                        compose.onNodeWithTag("settings-section-$section").assertIsDisplayed().assertHasClickAction()
                    }
                }
            }
        } finally {prefs.edit().putString("shell_style",selected).putBoolean("v4_design_selected",explicit).commit()}
    }
    @Test fun homeWeatherShortcutShowsOptInAndDoesNotRequireGps(){
        val previous=prefs.getBoolean("weather",false)
        prefs.edit().putBoolean("weather",false).commit()
        try {
            ActivityScenario.launch(MainActivity::class.java).use{
                compose.onNodeWithTag("home-quick-Weather").performClick()
                compose.onNodeWithText("Online weather is off.").assertIsDisplayed()
                compose.onNodeWithText("Enable weather").assertIsDisplayed()
                compose.onNodeWithText("Close").performClick()
                compose.onNodeWithTag("home-grid").assertIsDisplayed()
                assertTrue(!prefs.getBoolean("weather",false))
            }
        } finally { prefs.edit().putBoolean("weather",previous).commit() }
    }
    @Test fun vehicleDoesNotInventTelemetryAndNavigationRemainsAvailable(){
        ActivityScenario.launch(MainActivity::class.java).use{
            compose.onNodeWithTag("home-grid").performScrollToNode(hasTestTag("home-Vehicle"))
            compose.onNodeWithTag("home-Vehicle").performClick()
            compose.onNodeWithTag("v4-vehicle").assertIsDisplayed()
            compose.onNodeWithText("No scanner connected").assertIsDisplayed()
            compose.onNodeWithContentDescription("Home").performClick()
            compose.onNodeWithTag("home-Map").performClick()
            compose.onNodeWithTag("google-map-unavailable").assertIsDisplayed()
            compose.onNodeWithTag("live-map").assertDoesNotExist()
            compose.onNodeWithTag("v4-find-destination").performClick()
            compose.onNodeWithTag("destination-query").assertIsDisplayed().assertIsNotEnabled()
        }
    }
    @Test fun homeLongPressOpensEditorAndVehicleHubOpens(){
        ActivityScenario.launch(MainActivity::class.java).use{
            compose.onNodeWithTag("home-grid").performScrollToNode(hasTestTag("home-Map"))
            compose.onNodeWithTag("home-Map").performTouchInput{longClick()}
            compose.onNodeWithText("Home layout").assertIsDisplayed()
            compose.onNodeWithTag("home-editor-list").performScrollToNode(hasTestTag("home-drag-Map"))
            compose.onNodeWithTag("home-drag-Map").assertIsDisplayed()
            compose.onNodeWithText("Cancel").performClick()
            compose.onNodeWithTag("home-grid").performScrollToNode(hasTestTag("home-Vehicle"))
            compose.onNodeWithTag("home-Vehicle").performClick()
            compose.onNodeWithText("Vehicle hub · fuel, parking & reminders").performClick()
            compose.onNodeWithTag("vehicle-hub").assertIsDisplayed()
        }
    }
    @Test fun vehicleTrendsAndRefuelCorrectionUseStoredData(){
        val context=InstrumentationRegistry.getInstrumentation().targetContext
        val ledgerPrefs=context.getSharedPreferences("vehicle_ledger",0)
        val saved=ledgerPrefs.getString("refuels",null)
        val store=VehicleLedgerStore(context)
        val id="ci-refuel"
        val time=System.currentTimeMillis()-60000L
        try{
            ledgerPrefs.edit().remove("refuels").commit()
            assertTrue(store.append(RefuelEntry(id,time,1000.0,20.0,2000.0,true)))
            ActivityScenario.launch(MainActivity::class.java).use{
                compose.onNodeWithTag("home-grid").performScrollToNode(hasTestTag("home-Vehicle"))
                compose.onNodeWithTag("home-Vehicle").performClick()
                compose.onNodeWithText("Vehicle hub · fuel, parking & reminders").performClick()
                compose.onNodeWithTag("vehicle-hub-list").performScrollToNode(hasTestTag("fuel-trends"))
                compose.onNodeWithTag("fuel-trends").assertExists()
                compose.onNodeWithText("Six-month fuel spend").assertExists()
                compose.onNodeWithTag("vehicle-hub-list").performScrollToNode(hasTestTag("refuel-correct"))
                compose.onNodeWithTag("refuel-correct").performClick()
                compose.onNodeWithText("Correct refuel").assertIsDisplayed()
                compose.onNodeWithTag("refuel-correction-km").performTextReplacement("1050")
                compose.onNodeWithText("Save correction").performClick()
                compose.waitUntil(timeoutMillis=5000){store.entries().singleOrNull()?.odometerKm==1050.0}
                val corrected=store.entries().single()
                assertEquals(id,corrected.id);assertEquals(time,corrected.timeMs)
                assertEquals(20.0,corrected.litres,0.0);assertEquals(2000.0,corrected.cost,0.0)
            }
        }finally{
            val edit=ledgerPrefs.edit()
            if(saved==null)edit.remove("refuels")else edit.putString("refuels",saved)
            edit.commit()
        }
    }
    @Test fun musicAndDriveOpenTheNewScreens(){
        ActivityScenario.launch(MainActivity::class.java).use{
            compose.onNodeWithTag("home-grid").performScrollToNode(hasTestTag("home-Music"));compose.onNodeWithTag("home-Music").performClick()
            compose.onNodeWithTag("full-music-panel").assertIsDisplayed()
            compose.onNodeWithContentDescription("Home").performClick()
            compose.onNodeWithTag("home-grid").performScrollToNode(hasTestTag("home-Cockpit"));compose.onNodeWithTag("home-Cockpit").performClick()
            compose.onNodeWithTag("v4-drive").assertIsDisplayed()
            compose.onNodeWithTag("drive-status-bar").assertIsDisplayed()
            compose.onNodeWithTag("drive-media-player").assertIsDisplayed()
            compose.onNodeWithTag("google-map-unavailable").assertIsDisplayed()
            compose.onNodeWithTag("live-map").assertDoesNotExist()
            compose.onNodeWithTag("drive-speed").assertIsDisplayed()
        }
    }
}
