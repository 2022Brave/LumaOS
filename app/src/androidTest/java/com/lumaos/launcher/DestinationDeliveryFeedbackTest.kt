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
import com.lumaos.launcher.core.DestinationDeliveryPhase
import com.lumaos.launcher.ui.*
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class DestinationDeliveryFeedbackTest {
    @get:Rule val compose=createComposeRule()

    @Test fun allThemesDistinguishPendingConfirmedRejectedAndLegacy(){
        var style by mutableStateOf(ShellStyle.EXPRESSIVE)
        var phase by mutableStateOf(DestinationDeliveryPhase.IDLE)
        compose.setContent{
            LumaTheme(0,true,style){
                Box(Modifier.fillMaxWidth().padding(16.dp)){
                    DestinationDeliveryFeedback(phase)
                }
            }
        }
        compose.onNodeWithTag("destination-delivery-feedback").assertDoesNotExist()
        val statuses=listOf(
            DestinationDeliveryPhase.SENDING to "Sending destination…",
            DestinationDeliveryPhase.AWAITING_RECEIPT to "Waiting for head unit receipt.",
            DestinationDeliveryPhase.RECEIVED to "Head unit confirmed receipt. Review in Phone Link before starting guidance.",
            DestinationDeliveryPhase.REJECTED to "Head unit declined this destination. Check the destination and try again.",
            DestinationDeliveryPhase.SENT_WITHOUT_RECEIPT to "Sent to an older LumaOS build. Receipt unavailable; check Phone Link.",
            DestinationDeliveryPhase.NOT_CONFIRMED to "Delivery not confirmed. Check Phone Link before retrying."
        )
        for(theme in ShellStyle.entries){
            compose.runOnIdle{style=theme}
            for((state,label) in statuses){
                compose.runOnIdle{phase=state}
                compose.onNodeWithTag("destination-delivery-feedback").assertTextEquals(label).assertIsDisplayed()
            }
        }
    }
}
