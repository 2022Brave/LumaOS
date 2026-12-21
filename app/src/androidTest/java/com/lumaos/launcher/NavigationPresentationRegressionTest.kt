package com.lumaos.launcher

import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.lumaos.launcher.core.*
import com.lumaos.launcher.ui.NavigationPresentation
import com.lumaos.launcher.ui.rememberNavigationPresentation
import java.util.concurrent.atomic.AtomicInteger
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class NavigationPresentationRegressionTest{
    @get:Rule val compose=createComposeRule()

    @Test fun idleStripOpensSearchAndYieldsToRouting(){
        val calls=AtomicInteger()
        val state=mutableStateOf(LumaViewModel.NativeState())
        compose.setContent {
            com.lumaos.launcher.ui.NavigationIsland(state.value,null,{calls.incrementAndGet()},{},{},null,{},compact=true)
        }
        compose.onNodeWithTag("destination-strip").assertIsDisplayed().assertHasClickAction().performClick()
        compose.runOnIdle {
            assertEquals(1,calls.get())
            state.value=state.value.copy(busy=true)
        }
        compose.onNodeWithTag("destination-strip").assertDoesNotExist()
        compose.onNodeWithContentDescription("Navigation actions").assertExists()
    }

    @Test fun telemetryUpdatesLiveConsumerWithoutRecomposingShell(){
        val origin=Coordinates(28.5,77.3)
        val end=Coordinates(28.51,77.3)
        val route=DrivingRoute(Destination("End","",end),listOf(origin,end),
            listOf(RouteStep(0,"Depart",100.0)),1112.0,100.0,"fixture")
        val fixes=mutableStateOf<Fix?>(Fix(origin,5f,30f,1000,0f))
        val tick=mutableLongStateOf(1000)
        val external=mutableStateOf(ExternalNavigationSession())
        val raw=mutableStateOf(LumaViewModel.NativeState(route=route,
            progress=Progress(nextInstruction="Turn left",turnDistanceM=500.0,remainingM=1000.0,gpsLost=false)))
        val count=AtomicInteger()
        val elapsed:()->Long={tick.longValue}
        compose.setContent{
            val p=rememberNavigationPresentation(fixes,tick,raw,external,elapsed)
            // The shell uses only these low-frequency topology values.
            val nativeActive=p.hasRoute.value||p.busy.value
            Text(if(nativeActive)"Native journey" else "No native journey")
            SideEffect{count.incrementAndGet()}
            LiveProbe(p)
        }
        compose.onNodeWithText("Fix 30 · 500").assertExists()
        val baseline=compose.runOnIdle{count.get()}
        compose.runOnIdle{
            tick.longValue=2000
            fixes.value=Fix(origin,5f,40f,2000,0f)
            raw.value=raw.value.copy(progress=raw.value.progress?.copy(turnDistanceM=400.0,remainingM=900.0))
        }
        compose.onNodeWithText("Fix 40 · 400").assertExists()
        compose.runOnIdle{assertEquals(baseline,count.get())}
        // An unchanged sample still expires; stale instruction and ETA are not rendered.
        compose.runOnIdle{tick.longValue=13000}
        compose.onNodeWithText("GPS unavailable").assertExists()
        compose.runOnIdle{assertEquals(baseline,count.get())}
        // Real topology changes must still invalidate the shell and hide native guidance.
        compose.runOnIdle{external.value=ExternalNavigationSession(active=true)}
        compose.onNodeWithText("No native journey").assertExists()
        compose.onNodeWithText("External only").assertExists()
        compose.runOnIdle{assertTrue(count.get()>baseline)}
    }

    @Composable private fun LiveProbe(p:NavigationPresentation){
        val native=p.native.value
        val valid=p.valid.value
        Text(when{
            p.externalActive.value&&native.route==null->"External only"
            valid==null&&native.progress?.gpsLost==true&&native.progress?.turnDistanceM==null->"GPS unavailable"
            else->"Fix ${valid?.speedKmh?.toInt()} · ${native.progress?.turnDistanceM?.toInt()}"
        })
    }
}
