package com.lumaos.launcher

import android.content.pm.ActivityInfo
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
    @get:Rule val compose=createEmptyComposeRule()
    @Test fun homeStartsAndLargeActionsWorkAcrossRotation(){
        InstrumentationRegistry.getInstrumentation().targetContext.getSharedPreferences("luma_ui",0).edit()
            .putBoolean("startup_animation",false).putBoolean("auto_immersive",false).putBoolean("immersive_restored_208",true).commit()
        ActivityScenario.launch(MainActivity::class.java).use{scenario->
            compose.onNodeWithTag("page-Home").assertIsDisplayed()
            for(orientation in listOf(ActivityInfo.SCREEN_ORIENTATION_LANDSCAPE,ActivityInfo.SCREEN_ORIENTATION_PORTRAIT)){
                scenario.onActivity{it.requestedOrientation=orientation}
                compose.onNodeWithTag("home-Map").assertIsDisplayed()
                val bounds=compose.onNodeWithTag("home-Map").fetchSemanticsNode().boundsInRoot
                assertTrue(bounds.width>=48f&&bounds.height>=48f)
            }
            compose.onNodeWithTag("home-Phone").performClick()
            compose.onNodeWithTag("page-Phone").assertIsDisplayed()
            compose.onNodeWithContentDescription("Home").performClick()
            compose.onNodeWithTag("home-Map").performClick()
            compose.onNodeWithTag("page-Map").assertIsDisplayed()
        }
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
