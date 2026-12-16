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
    modifier:Modifier=Modifier
){
    val panel=MaterialTheme.colorScheme.surfaceContainer
    BoxWithConstraints(modifier.background(panel).testTag("joined-${family.name}")){
        val wide=cockpitGeometry(maxWidth.value,maxHeight.value)!=CockpitGeometry.PORTRAIT
        val roomy=wide&&maxWidth>=760.dp&&maxHeight>=300.dp
        val start=Modifier.background(panel).windowInsetsPadding(WindowInsets.displayCutout.only(WindowInsetsSides.Start))
        val end=Modifier.background(panel).windowInsetsPadding(WindowInsets.displayCutout.only(WindowInsetsSides.End))
        val both=Modifier.background(panel).windowInsetsPadding(WindowInsets.displayCutout.only(WindowInsetsSides.Horizontal))
        val gap=2.dp
        val rail=(maxHeight*.36f).coerceIn(108.dp,160.dp)
        val mini=cockpitMediaHeight(maxHeight.value).dp
        if(wide){
            when(family){
                VisualFamily.MONOLITH->Row(Modifier.fillMaxSize(),horizontalArrangement=Arrangement.spacedBy(gap)){
                    map(Modifier.weight(.64f).fillMaxHeight())
                    Column(Modifier.weight(.36f).fillMaxHeight().then(end),verticalArrangement=Arrangement.spacedBy(gap)){
                        navigation()
                        Row(Modifier.weight(1f).fillMaxWidth(),horizontalArrangement=Arrangement.spacedBy(gap)){
                            SignatureSpeed(speed,warning,Modifier.weight(.42f).fillMaxHeight())
                            CompactJourney(native,Modifier.weight(.58f).fillMaxHeight())
                        }
                        media(Modifier.weight(1.20f).fillMaxWidth())
                    }
                }
                VisualFamily.CONTINUUM->Column(Modifier.fillMaxSize(),verticalArrangement=Arrangement.spacedBy(gap)){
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
