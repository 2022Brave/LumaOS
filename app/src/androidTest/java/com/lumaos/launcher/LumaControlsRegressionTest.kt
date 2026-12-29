package com.lumaos.launcher

import androidx.compose.foundation.layout.*
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.lumaos.launcher.ui.LumaTheme
import com.lumaos.launcher.ui.ShellStyle
import com.lumaos.launcher.ui.design.*
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class LumaControlsRegressionTest {
    @get:Rule val compose=createComposeRule()

    @Test fun foregroundRemoteKeysConsumeOnlyAcceptedPhysicalPresses(){
        val received=mutableListOf<String>()
        val bridge=ForegroundMediaKeys{action->received+=action;action!="previous"}
        val key=android.view.KeyEvent.KEYCODE_MEDIA_NEXT
        val down=android.view.KeyEvent.ACTION_DOWN
        val up=android.view.KeyEvent.ACTION_UP
        assertTrue(bridge.dispatch(android.view.KeyEvent(100L,100L,down,key,0)))
        assertTrue(bridge.dispatch(android.view.KeyEvent(100L,120L,down,key,1)))
        assertTrue(bridge.dispatch(android.view.KeyEvent(100L,140L,up,key,0)))
        assertFalse(bridge.dispatch(android.view.KeyEvent(200L,200L,down,android.view.KeyEvent.KEYCODE_MEDIA_PREVIOUS,0)))
        assertFalse(bridge.dispatch(android.view.KeyEvent(200L,220L,up,android.view.KeyEvent.KEYCODE_MEDIA_PREVIOUS,0)))
        assertFalse(bridge.dispatch(android.view.KeyEvent(300L,300L,down,android.view.KeyEvent.KEYCODE_VOLUME_UP,0)))
        assertEquals(listOf("next","previous"),received)
    }

    @Test fun themedControlsKeepNativeSemanticsAndState(){
        val style=mutableStateOf(ShellStyle.RETRO)
        val selected=mutableStateOf(false)
        val checked=mutableStateOf(false)
        val value=mutableStateOf(.25f)
        compose.setContent{
            LumaTheme(0,true,style.value){
                Column(Modifier.fillMaxWidth()){
                    LumaChoice("Selection",selected.value,{selected.value=true},Modifier.testTag("choice"))
                    LumaToggle("Toggle",checked.value,{checked.value=it},Modifier.fillMaxWidth().testTag("toggle"))
                    LumaSlider(value.value,{value.value=it},0f..1f,"Test level",Modifier.fillMaxWidth().testTag("slider"))
                }
            }
        }
        for(t in ShellStyle.entries){
            compose.runOnIdle{style.value=t;selected.value=false;checked.value=false;value.value=.25f}
            compose.onNodeWithTag("choice").assertIsDisplayed().assertIsNotSelected().performClick()
            compose.onNodeWithTag("choice").assertIsSelected()
            compose.onNodeWithTag("toggle").assertIsOff().performClick()
            compose.onNodeWithTag("toggle").assertIsOn()
            compose.onNodeWithTag("slider").assertIsDisplayed().performSemanticsAction(SemanticsActions.SetProgress){it(.75f)}
            compose.runOnIdle{assertEquals(.75f,value.value,.02f)}
        }
    }
}
