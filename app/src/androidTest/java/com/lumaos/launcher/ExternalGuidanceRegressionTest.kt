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
    private val shellPrefs get()=InstrumentationRegistry.getInstrumentation().targetContext.getSharedPreferences("luma_ui",0)
    private var oldShell:Boolean=false
    @org.junit.Before fun useCompatibilityShell(){oldShell=shellPrefs.getBoolean("legacy_shell",false);shellPrefs.edit().putBoolean("legacy_shell",true).commit()}
    @org.junit.After fun restoreShell(){shellPrefs.edit().putBoolean("legacy_shell",oldShell).commit()}

    @get:Rule val compose=createEmptyComposeRule()

    @Suppress("DEPRECATION")
    private fun mapsPost(title:String,posted:Long,category:String="navigation",ongoing:Boolean=true):NotificationSample{
        val ctx=InstrumentationRegistry.getInstrumentation().targetContext
        val notice=android.app.Notification.Builder(ctx,"navigation")
            .setCategory(category).setOngoing(ongoing).setContentTitle(title)
            .setContentText("Arrive 13:56").setWhen(900000)
            .setStyle(android.app.Notification.BigTextStyle().setBigContentTitle("Google Maps")
                .bigText("Arrive 13:56")).build()
        val pkg=checkNotNull(Provider.GOOGLE.packageName)
        val event=android.service.notification.StatusBarNotification(pkg,pkg,8,null,
            android.os.Process.myUid(),android.os.Process.myPid(),0,notice,android.os.Process.myUserHandle(),posted)
        return adaptGuidance(ctx,event)
    }

    @Test fun androidNotificationUpdatesReplaceOnlyTheirKeyAndRemovalIsImmediate(){
        val first=mapsPost("200 m · Turn left",100L)
        val second=mapsPost("180 m · Turn left",200L)
        val other=first.copy(pkg="com.waze",key="another",postedAt=50L)
        val initial=mergeGuidanceEvent(listOf(other),first.key,first)
        org.junit.Assert.assertEquals(100L,first.postedAt)
        org.junit.Assert.assertEquals("200 m · Turn left",initial.last().title)
        val update=mergeGuidanceEvent(initial,second.key,second)
        org.junit.Assert.assertEquals(2,update.size)
        org.junit.Assert.assertEquals("180 m · Turn left",update.last().title)
        org.junit.Assert.assertEquals("Arrive 13:56",update.last().detail)
        org.junit.Assert.assertEquals(listOf(other),mergeGuidanceEvent(update,second.key,null))
        for(negative in listOf(mapsPost("Message",300L,"message"),mapsPost("Review",400L,ongoing=false))){
            org.junit.Assert.assertEquals(listOf(other),mergeGuidanceEvent(update,negative.key,negative))
        }
    }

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
                compose.onNodeWithContentDescription("Cockpit").performClick()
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
                compose.onNodeWithText("Find destination").assertDoesNotExist()
                compose.onNodeWithText("Search").assertIsDisplayed()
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
