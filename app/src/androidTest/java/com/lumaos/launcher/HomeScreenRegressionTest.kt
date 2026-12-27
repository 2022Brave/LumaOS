package com.lumaos.launcher

import android.content.pm.ActivityInfo
import android.content.res.Configuration
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createEmptyComposeRule
import androidx.test.core.app.ActivityScenario
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import org.junit.Rule
import org.junit.Test
import org.junit.Assert.*
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class HomeScreenRegressionTest {
    private val shellPrefs get()=InstrumentationRegistry.getInstrumentation().targetContext.getSharedPreferences("luma_ui",0)
    private var oldShell:Boolean=false
    @org.junit.Before fun useCompatibilityShell(){oldShell=shellPrefs.getBoolean("legacy_shell",false);shellPrefs.edit().putBoolean("legacy_shell",true).commit()}
    @org.junit.After fun restoreShell(){shellPrefs.edit().putBoolean("legacy_shell",oldShell).commit()}

    @get:Rule val compose=createEmptyComposeRule()
    @Test fun homeStartsAndLargeActionsWorkAcrossRotation(){
        InstrumentationRegistry.getInstrumentation().targetContext.getSharedPreferences("luma_ui",0).edit()
            .putBoolean("startup_animation",false).putBoolean("auto_immersive",false).putBoolean("immersive_restored_208",true).commit()
        ActivityScenario.launch(MainActivity::class.java).use{scenario->
            compose.onNodeWithTag("page-Home").assertIsDisplayed()
            compose.onNodeWithTag("home-Map").assertIsDisplayed()
            for(orientation in listOf(ActivityInfo.SCREEN_ORIENTATION_LANDSCAPE,ActivityInfo.SCREEN_ORIENTATION_PORTRAIT)){
                scenario.onActivity{it.requestedOrientation=orientation}
                val expected=if(orientation==ActivityInfo.SCREEN_ORIENTATION_LANDSCAPE)Configuration.ORIENTATION_LANDSCAPE else Configuration.ORIENTATION_PORTRAIT
                compose.waitUntil(timeoutMillis=10000){
                    var actual=Configuration.ORIENTATION_UNDEFINED
                    scenario.onActivity{actual=it.resources.configuration.orientation}
                    actual==expected
                }
                compose.waitForIdle()
                compose.onNodeWithTag("page-Home").assertIsDisplayed()
                // The lazy grid may retain its previous scroll position during configChanges.
                // Return to the first tile explicitly, then verify every destination is reachable.
                compose.onNodeWithTag("home-grid").performScrollToIndex(0)
                compose.onNodeWithTag("home-Map").assertIsDisplayed()
                var density=0f
                scenario.onActivity{density=it.resources.displayMetrics.density}
                for(page in listOf("Map","Music","Phone","Cockpit","Saved","Apps")){
                    compose.onNodeWithTag("home-grid").performScrollToNode(hasTestTag("home-$page"))
                    val tile=compose.onNodeWithTag("home-$page").assertIsDisplayed()
                    val bounds=tile.fetchSemanticsNode().boundsInRoot
                    assertTrue("$page must be at least 48 dp",bounds.width>=48f*density-1&&bounds.height>=48f*density-1)
                }
                for(page in listOf("Home","Cockpit","Map","Music","Apps","Saved","Settings")){
                    compose.onNodeWithContentDescription(page).assertIsDisplayed()
                }
            }
            compose.onNodeWithTag("home-grid").performScrollToNode(hasTestTag("home-Phone"))
            compose.onNodeWithTag("home-Phone").performClick()
            compose.onNodeWithTag("page-Phone").assertIsDisplayed()
            compose.onNodeWithContentDescription("Home").performClick()
            compose.onNodeWithTag("home-grid").performScrollToNode(hasTestTag("home-Map"))
            compose.onNodeWithTag("home-Map").performClick()
            compose.onNodeWithTag("page-Map").assertIsDisplayed()
        }
    }
    @Test fun expressiveAndRetroCanBeSelectedAndPersisted(){
        val prefs=InstrumentationRegistry.getInstrumentation().targetContext.getSharedPreferences("luma_ui",0)
        val original=prefs.getString("shell_style",null)
        prefs.edit().putBoolean("startup_animation",false).putBoolean("auto_immersive",false).putBoolean("immersive_restored_208",true).commit()
        try{
            ActivityScenario.launch(MainActivity::class.java).use{scenario->
                compose.onNodeWithTag("home-Settings").performClick()
                compose.onNodeWithTag("settings-section-APPEARANCE").performClick()
                compose.onNodeWithTag("settings-list").performScrollToNode(hasTestTag("shell-style-EXPRESSIVE"))
                compose.onNodeWithTag("shell-style-EXPRESSIVE").performClick().assertIsSelected()
                compose.runOnIdle{assertEquals("EXPRESSIVE",prefs.getString("shell_style",null))}
                scenario.recreate()
                compose.onNodeWithTag("settings-list").performScrollToNode(hasTestTag("shell-style-EXPRESSIVE"))
                compose.onNodeWithTag("shell-style-EXPRESSIVE").assertIsSelected()
                compose.onNodeWithTag("settings-list").performScrollToNode(hasTestTag("shell-style-RETRO"))
                compose.onNodeWithTag("shell-style-RETRO").performClick().assertIsSelected()
                compose.runOnIdle{assertEquals("RETRO",prefs.getString("shell_style",null))}
            }
        }finally{prefs.edit().putString("shell_style",original).commit()}
    }
    @Test fun phoneGuidanceSurvivesLocalListenerRefreshAndClearsOnDisconnect(){
        val i=InstrumentationRegistry.getInstrumentation()
        val sample=com.lumaos.launcher.core.NotificationSample("com.google.android.apps.maps","phone-google","navigation",null,true,false,"Turn left in 200 m","Main road",1)
        i.runOnMainSync{
            GuidanceBus.prefer(null)
            GuidanceBus.phoneSnapshot(sample)
            GuidanceBus.snapshot(emptyList())
            assertEquals("Turn left in 200 m",GuidanceBus.session.value.guidance?.title)
            GuidanceBus.phoneSnapshot(null)
            assertFalse(GuidanceBus.session.value.active)
        }
    }
}
