package com.lumaos.launcher.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.lumaos.launcher.LumaViewModel
import com.lumaos.launcher.core.*

/** One retained map and one retained media composition in each adaptive, joined cockpit.
 * No background map copies, live blur, fake readings or JS rendering.
 * Cutout padding is inside the shared panel background, not a blank window gutter.
 */
@Composable internal fun JoinedCockpit(
    family:VisualFamily,native:LumaViewModel.NativeState,speed:Float?,warning:Boolean,
    navigation:@Composable ()->Unit,map:@Composable (Modifier)->Unit,media:@Composable (Modifier)->Unit,
    modifier:Modifier=Modifier,
    statusStrip:(@Composable (Modifier)->Unit)?=null
){
    val panel=MaterialTheme.colorScheme.surfaceContainer
    BoxWithConstraints(modifier.background(panel).testTag("joined-${family.name}")){
        // Capture constraints before entering nested Row/Column DSL scopes.
        val viewportWidth=maxWidth
        val viewportHeight=maxHeight
        val showStatus=statusStrip!=null&&viewportHeight>=360.dp
        val wide=cockpitGeometry(viewportWidth.value,viewportHeight.value)!=CockpitGeometry.PORTRAIT
        val roomy=wide&&viewportWidth>=760.dp&&viewportHeight>=300.dp
        val start=Modifier.background(panel).windowInsetsPadding(WindowInsets.displayCutout.only(WindowInsetsSides.Start))
        val end=Modifier.background(panel).windowInsetsPadding(WindowInsets.displayCutout.only(WindowInsetsSides.End))
        val both=Modifier.background(panel).windowInsetsPadding(WindowInsets.displayCutout.only(WindowInsetsSides.Horizontal))
        val gap=2.dp
        val rail=(viewportHeight*.36f).coerceIn(108.dp,160.dp)
        val mini=cockpitMediaHeight(viewportHeight.value).dp
        val console=adaptiveConsoleHeight(viewportHeight.value).dp
        if(family==VisualFamily.ATLAS){
            // A complete guidance rail above a single, wide map and independent media panel.
            // All horizontal insets live inside the rail's background, never outside the canvas.
            Column(Modifier.fillMaxSize(),verticalArrangement=Arrangement.spacedBy(gap)){
                if(showStatus)statusStrip?.invoke(Modifier.fillMaxWidth().then(both))
                if(wide&&viewportWidth>=680.dp&&viewportHeight>=300.dp){
                    Row(Modifier.fillMaxWidth().then(both),horizontalArrangement=Arrangement.spacedBy(gap),verticalAlignment=androidx.compose.ui.Alignment.CenterVertically){
                        SignatureSpeed(speed,warning,Modifier.width((viewportWidth*.15f).coerceIn(84.dp,140.dp)).height(console))
                        Box(Modifier.weight(1f)){navigation()}
                        CompactJourney(native,Modifier.width((viewportWidth*.27f).coerceIn(156.dp,280.dp)).height(console))
                    }
                }else{
                    Box(Modifier.fillMaxWidth().then(both)){navigation()}
                    if(!wide)Row(Modifier.fillMaxWidth().then(both).height(console),horizontalArrangement=Arrangement.spacedBy(gap)){
                        SignatureSpeed(speed,warning,Modifier.weight(.28f).fillMaxHeight())
                        CompactJourney(native,Modifier.weight(.72f).fillMaxHeight())
                    }
                }
                if(wide){
                    val mapShare=if(viewportWidth>=680.dp).66f else .57f
                    Row(Modifier.weight(1f).fillMaxWidth(),horizontalArrangement=Arrangement.spacedBy(gap)){
                        map(Modifier.weight(mapShare).fillMaxHeight())
                        Column(Modifier.weight(1f-mapShare).fillMaxHeight().then(end),verticalArrangement=Arrangement.spacedBy(gap)){
                            if(viewportWidth<680.dp||viewportHeight<300.dp){
                                Row(Modifier.fillMaxWidth().height(console),horizontalArrangement=Arrangement.spacedBy(gap)){
                                    SignatureSpeed(speed,warning,Modifier.weight(.38f).fillMaxHeight())
                                    CompactJourney(native,Modifier.weight(.62f).fillMaxHeight())
                                }
                            }
                            media(Modifier.fillMaxWidth().weight(1f))
                        }
                    }
                }else{
                    map(Modifier.fillMaxWidth().weight(1f))
                    media(Modifier.fillMaxWidth().then(both).height(mini))
                }
            }
            return@BoxWithConstraints
        }
        if(family==VisualFamily.APEX){
            // Media-first landscape with the map allowed into the far display edge.
            // Portrait retains a large map and a taller, adaptive artwork pane.
            if(wide){
                Row(Modifier.fillMaxSize(),horizontalArrangement=Arrangement.spacedBy(gap)){
                    media(Modifier.weight(.40f).fillMaxHeight().then(start))
                    Column(Modifier.weight(.60f).fillMaxHeight(),verticalArrangement=Arrangement.spacedBy(gap)){
                        if(showStatus)statusStrip?.invoke(Modifier.fillMaxWidth().then(end))
                        Box(Modifier.fillMaxWidth().then(end)){navigation()}
                        map(Modifier.weight(1f).fillMaxWidth())
                        Row(Modifier.fillMaxWidth().then(end).height(console),horizontalArrangement=Arrangement.spacedBy(gap)){
                            SignatureSpeed(speed,warning,Modifier.weight(.25f).fillMaxHeight())
                            CompactJourney(native,Modifier.weight(.75f).fillMaxHeight())
                        }
                    }
                }
            }else{
                Column(Modifier.fillMaxSize(),verticalArrangement=Arrangement.spacedBy(gap)){
                    if(showStatus)statusStrip?.invoke(Modifier.fillMaxWidth().then(both))
                    Box(Modifier.fillMaxWidth().then(both)){navigation()}
                    map(Modifier.fillMaxWidth().weight(1f))
                    Row(Modifier.fillMaxWidth().then(both).height(console),horizontalArrangement=Arrangement.spacedBy(gap)){
                        SignatureSpeed(speed,warning,Modifier.weight(.28f).fillMaxHeight())
                        CompactJourney(native,Modifier.weight(.72f).fillMaxHeight())
                    }
                    media(Modifier.fillMaxWidth().then(both).height((viewportHeight*.30f).coerceIn(96.dp,210.dp).coerceAtMost(viewportHeight*.38f)))
                }
            }
            return@BoxWithConstraints
        }
        if(wide){
            when(family){
                VisualFamily.MONOLITH->Row(Modifier.fillMaxSize(),horizontalArrangement=Arrangement.spacedBy(gap)){
                    map(Modifier.weight(.64f).fillMaxHeight())
                    Column(Modifier.weight(.36f).fillMaxHeight().then(end),verticalArrangement=Arrangement.spacedBy(gap)){
                        if(showStatus)statusStrip?.invoke(Modifier.fillMaxWidth())
                        navigation()
                        Row(Modifier.weight(1f).fillMaxWidth(),horizontalArrangement=Arrangement.spacedBy(gap)){
                            SignatureSpeed(speed,warning,Modifier.weight(.42f).fillMaxHeight())
                            CompactJourney(native,Modifier.weight(.58f).fillMaxHeight())
                        }
                        media(Modifier.weight(1.20f).fillMaxWidth())
                    }
                }
                VisualFamily.CONTINUUM->Column(Modifier.fillMaxSize(),verticalArrangement=Arrangement.spacedBy(gap)){
                    if(showStatus)statusStrip?.invoke(Modifier.fillMaxWidth().then(both))
                    map(Modifier.weight(1f).fillMaxWidth())
                    Row(Modifier.fillMaxWidth().height(rail).then(both),horizontalArrangement=Arrangement.spacedBy(gap)){
                        SignatureSpeed(speed,warning,Modifier.weight(.17f).fillMaxHeight())
                        Column(Modifier.weight(.40f).fillMaxHeight(),verticalArrangement=Arrangement.spacedBy(gap)){
                            navigation()
                            CompactJourney(native,Modifier.weight(1f).fillMaxWidth())
                        }
                        media(Modifier.weight(.43f).fillMaxHeight())
                    }
                }
                else->if(roomy){
                    Row(Modifier.fillMaxSize(),horizontalArrangement=Arrangement.spacedBy(gap)){
                        Column(Modifier.weight(.25f).fillMaxHeight().then(start),verticalArrangement=Arrangement.spacedBy(gap)){
                            if(showStatus)statusStrip?.invoke(Modifier.fillMaxWidth())
                            navigation()
                            SignatureSpeed(speed,warning,Modifier.weight(1f).fillMaxWidth())
                            CompactJourney(native,Modifier.fillMaxWidth().height(64.dp))
                        }
                        map(Modifier.weight(.48f).fillMaxHeight())
                        media(Modifier.weight(.27f).fillMaxHeight().then(end))
                    }
                }else{
                    Row(Modifier.fillMaxSize(),horizontalArrangement=Arrangement.spacedBy(gap)){
                        Column(Modifier.weight(.43f).fillMaxHeight().then(start),verticalArrangement=Arrangement.spacedBy(gap)){
                            if(showStatus)statusStrip?.invoke(Modifier.fillMaxWidth())
                            navigation()
                            Row(Modifier.weight(1f).fillMaxWidth(),horizontalArrangement=Arrangement.spacedBy(gap)){
                                SignatureSpeed(speed,warning,Modifier.weight(.42f).fillMaxHeight())
                                CompactJourney(native,Modifier.weight(.58f).fillMaxHeight())
                            }
                            media(Modifier.weight(1.20f).fillMaxWidth())
                        }
                        map(Modifier.weight(.57f).fillMaxHeight())
                    }
                }
            }
        }else{
            Column(Modifier.fillMaxSize(),verticalArrangement=Arrangement.spacedBy(gap)){
                if(showStatus)statusStrip?.invoke(Modifier.fillMaxWidth().then(both))
                if(family==VisualFamily.MERIDIAN){
                    Box(Modifier.fillMaxWidth().then(both)){navigation()}
                }else if(family==VisualFamily.MONOLITH){
                    Row(Modifier.fillMaxWidth().then(both).height(86.dp),horizontalArrangement=Arrangement.spacedBy(gap)){
                        SignatureSpeed(speed,warning,Modifier.weight(.30f).fillMaxHeight())
                        Box(Modifier.weight(.70f).fillMaxHeight()){navigation()}
                    }
                }
                map(Modifier.fillMaxWidth().weight(1f))
                if(family==VisualFamily.CONTINUUM){
                    Row(Modifier.fillMaxWidth().then(both).height(86.dp),horizontalArrangement=Arrangement.spacedBy(gap)){
                        SignatureSpeed(speed,warning,Modifier.weight(.30f).fillMaxHeight())
                        Box(Modifier.weight(.70f).fillMaxHeight()){navigation()}
                    }
                }
                if(family==VisualFamily.MERIDIAN){
                    Row(Modifier.fillMaxWidth().then(both).height(86.dp),horizontalArrangement=Arrangement.spacedBy(gap)){
                        SignatureSpeed(speed,warning,Modifier.weight(.33f).fillMaxHeight())
                        CompactJourney(native,Modifier.weight(.67f).fillMaxHeight())
                    }
                }else CompactJourney(native,Modifier.fillMaxWidth().then(both).height(48.dp))
                media(Modifier.fillMaxWidth().then(both).height(mini))
            }
        }
    }
}
