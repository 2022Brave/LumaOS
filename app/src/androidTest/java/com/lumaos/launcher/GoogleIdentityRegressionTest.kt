package com.lumaos.launcher

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.runtime.remember
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.lumaos.launcher.ui.BaseMapController
import com.lumaos.launcher.ui.MapProviderSettings
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class GoogleIdentityRegressionTest {
    @get:Rule val compose=createComposeRule()
    @Test fun installedPackageAndPublicFingerprintAreVisibleOnlyOnRequest(){
        val context=InstrumentationRegistry.getInstrumentation().targetContext
        val identity=GoogleAndroidIdentity.read(context)
        assertEquals(context.packageName,identity.packageName)
        assertTrue(identity.sha1?.matches(Regex("([0-9A-F]{2}:){19}[0-9A-F]{2}"))==true)
        assertFalse(GoogleAndroidIdentity("com.lumaos.launcher.debug",GoogleAndroidIdentity.RELEASE_SHA1).matchesRelease)
        assertTrue(GoogleAndroidIdentity("com.lumaos.launcher",GoogleAndroidIdentity.RELEASE_SHA1).matchesRelease)
        compose.setContent {
            val ctx=LocalContext.current
            val controller=remember(ctx){BaseMapController(ctx)}
            Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState())){
                MapProviderSettings(controller)
            }
        }
        compose.onNodeWithTag("google-identity-package").assertDoesNotExist()
        compose.onNodeWithTag("google-identity-toggle").performScrollTo().performClick()
        compose.onNodeWithTag("google-identity-package").performScrollTo().assertTextEquals(identity.packageName)
        compose.onNodeWithTag("google-identity-sha1").performScrollTo().assertTextEquals(identity.sha1!!)
        compose.onNodeWithTag("google-identity-toggle").performScrollTo().performClick()
        compose.onNodeWithTag("google-identity-sha1").assertDoesNotExist()
    }
}
