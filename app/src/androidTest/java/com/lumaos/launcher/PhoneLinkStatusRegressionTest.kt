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
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class PhoneLinkStatusRegressionTest {
    @get:Rule val compose=createComposeRule()

    @Test fun waitingRadioOffAndRetryAreDistinctAndDirectDisconnectRemainsAvailable(){
        var style by mutableStateOf(ShellStyle.EXPRESSIVE)
        var state by mutableStateOf(PhoneLinkState())
        var disconnects=0
        compose.setContent{
            LumaTheme(0,true,style){
                CompositionLocalProvider(LocalLumaV4 provides true){
                    Box(Modifier.fillMaxWidth().padding(8.dp)){
                        PhoneLinkConnectionStatus(state){disconnects++}
                    }
                }
            }
        }
        for(theme in ShellStyle.entries){
            compose.runOnIdle{style=theme;state=PhoneLinkState()}
            compose.onNodeWithTag("phone-link-disconnect").assertDoesNotExist()
            for(phase in listOf(PhoneLinkPhase.WAITING_FOR_PEER,PhoneLinkPhase.RADIO_OFF,PhoneLinkPhase.RETRYING,PhoneLinkPhase.NEGOTIATING,PhoneLinkPhase.CONNECTED)){
                compose.runOnIdle{state=PhoneLinkState(true,phase==PhoneLinkPhase.CONNECTED,false,"Synthetic link state",phase)}
                compose.onNodeWithTag("phone-link-phase").assertTextEquals(if(theme==ShellStyle.RETRO)phase.label.uppercase() else phase.label).assertIsDisplayed()
                compose.onNodeWithTag("phone-link-disconnect").assertIsEnabled().assertIsDisplayed().performClick()
            }
        }
        compose.runOnIdle{assertEquals(ShellStyle.entries.size*5,disconnects)}
    }
}
