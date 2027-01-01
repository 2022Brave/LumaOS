package com.lumaos.launcher

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.unit.dp
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.lumaos.launcher.ui.*
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.junit.Assert.*

@RunWith(AndroidJUnit4::class)
class SharedDestinationInboxRegressionTest {
    @get:Rule val compose=createComposeRule()

    @Test fun movingOrGuidanceGateDoesNotExposeDestinationOrReview(){
        var blocked by mutableStateOf(true)
        var reviewed:String?=null
        var dismissed:String?=null
        val query="Synthetic shared location"
        compose.setContent{
            LumaTheme(0,true,ShellStyle.EXPRESSIVE){
                CompositionLocalProvider(LocalLumaV4 provides true){
                    Box(Modifier.fillMaxWidth().padding(16.dp)){
                        SharedDestinationInboxCard(query,blocked,{reviewed=it},{dismissed=it})
                    }
                }
            }
        }
        compose.onNodeWithText(query).assertDoesNotExist()
        compose.onNodeWithTag("shared-destination-review").assertIsNotEnabled()
        compose.onNodeWithTag("shared-destination-dismiss").assertIsEnabled().performClick()
        compose.runOnIdle{assertNull(reviewed);assertEquals(query,dismissed);blocked=false}
        compose.onNodeWithText(query).assertIsDisplayed()
        compose.onNodeWithTag("shared-destination-review").assertIsEnabled().performClick()
        compose.runOnIdle{assertEquals(query,reviewed)}
    }
}
