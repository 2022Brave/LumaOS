package com.lumaos.launcher

import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createEmptyComposeRule
import androidx.test.core.app.ActivityScenario
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.lumaos.launcher.core.NotificationSample
import com.lumaos.launcher.core.Provider
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class ExternalGuidanceRegressionTest {
    @get:Rule val compose=createEmptyComposeRule()

    @Test fun externalSessionIsConsistentAcrossMapAndCockpitEvenWithProviderFilter(){
        val instrumentation=InstrumentationRegistry.getInstrumentation()
        val context=instrumentation.targetContext
        context.getSharedPreferences("luma_ui",0).edit()
            .putBoolean("startup_animation",false).putBoolean("immersive_restored_208",true)
            .putBoolean("auto_immersive",false).commit()
        val sample=NotificationSample("com.google.android.apps.maps","test-guidance",
            "navigation","navigation",true,false,"Turn right in 450 m","On Main Road",1)
        var model:LumaViewModel?=null
        var previous:Provider?=null
        try{
            ActivityScenario.launch(MainActivity::class.java).use{scenario->
                scenario.onActivity{activity->
                    model=NavigationOwner.model(activity.application)
                    previous=model?.preferredProvider?.value
                }
                val vm=checkNotNull(model)
                compose.runOnIdle{
                    vm.preferExternal(null)
                    GuidanceBus.snapshot(listOf(sample))
                }
                compose.onNodeWithText("Turn right in 450 m").assertIsDisplayed()
                compose.onNodeWithText("External route line unavailable").assertIsDisplayed()
                compose.onNodeWithText("On Main Road",substring=true).assertIsDisplayed()
                compose.onNodeWithContentDescription("Map").performClick()
                compose.onNodeWithText("Turn right in 450 m").assertIsDisplayed()
                compose.onNodeWithText("External route line unavailable").assertIsDisplayed()
                compose.runOnIdle{vm.preferExternal(Provider.WAZE)}
                compose.onNodeWithText("Selected source not reporting guidance").assertIsDisplayed()
                compose.onNodeWithText("Turn right in 450 m").assertDoesNotExist()
                compose.onNodeWithText("On Main Road",substring=true).assertDoesNotExist()
                compose.onNodeWithText("External route line unavailable").assertIsDisplayed()
                compose.onNodeWithContentDescription("Cockpit").performClick()
                compose.onNodeWithText("Selected source not reporting guidance").assertIsDisplayed()
                compose.runOnIdle{GuidanceBus.snapshot(emptyList())}
                compose.onNodeWithText("Selected source not reporting guidance").assertDoesNotExist()
                compose.onNodeWithText("External route line unavailable").assertDoesNotExist()
            }
        }finally{
            instrumentation.runOnMainSync{
                GuidanceBus.snapshot(emptyList())
                model?.preferExternal(previous)
            }
        }
    }
}
