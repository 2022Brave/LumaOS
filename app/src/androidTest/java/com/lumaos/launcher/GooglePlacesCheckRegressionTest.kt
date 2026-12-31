package com.lumaos.launcher

import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.lumaos.launcher.core.PlacesCheckPhase
import org.junit.Assume.assumeFalse
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class GooglePlacesCheckRegressionTest{
    @get:Rule val compose=createAndroidComposeRule<GooglePlacesCheckActivity>()

    @Test fun keylessBuildCannotInitiateGoogleNetworkCheck(){
        assumeFalse(BuildConfig.MAPS_CONFIGURED)
        compose.onNodeWithTag("places-check-status").assertTextEquals(PlacesCheckPhase.IDLE.message)
        compose.onNodeWithText("Open Google autocomplete").performClick()
        compose.onNodeWithTag("places-check-status").assertTextEquals(PlacesCheckPhase.LOCAL_BLOCKED.message)
    }
}
