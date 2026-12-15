package com.lumaos.launcher

import android.content.Intent
import android.content.pm.ActivityInfo
import android.content.pm.PackageManager
import androidx.test.core.app.ActivityScenario
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import androidx.lifecycle.Lifecycle
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class LauncherSmokeTest{
    @Test fun debugCannotReplaceHomeLauncher(){
        val c=InstrumentationRegistry.getInstrumentation().targetContext
        val home=Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME).setPackage(c.packageName)
        assertTrue(c.packageManager.queryIntentActivities(home,PackageManager.MATCH_DEFAULT_ONLY).isEmpty())
    }
    @Test fun startsAndSurvivesOrientationChanges(){
        ActivityScenario.launch(MainActivity::class.java).use{scenario->
            assertEquals(Lifecycle.State.RESUMED,scenario.state)
            scenario.onActivity{it.requestedOrientation=ActivityInfo.SCREEN_ORIENTATION_LANDSCAPE}
            InstrumentationRegistry.getInstrumentation().waitForIdleSync()
            scenario.onActivity{assertFalse(it.isFinishing);it.requestedOrientation=ActivityInfo.SCREEN_ORIENTATION_PORTRAIT}
            InstrumentationRegistry.getInstrumentation().waitForIdleSync()
            scenario.onActivity{assertFalse(it.isFinishing);it.requestedOrientation=ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED}
        }
    }
}
