package com.lumaos.launcher.ui

import androidx.compose.foundation.Canvas
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.lumaos.launcher.LumaViewModel
import com.lumaos.launcher.core.*
import kotlin.math.cos
import kotlin.math.sin
import kotlin.math.roundToInt

/** Layout families share retained map and media content; no generated screen images or fake telemetry. */
@Composable internal fun FamilyCockpit(
    family:VisualFamily,geometry:CockpitGeometry,native:LumaViewModel.NativeState,speed:Float?,warning:Boolean,
    navigation: @Composable () -> Unit,
    map: @Composable (Modifier) -> Unit,
    media: @Composable (Modifier) -> Unit,
    pinnedName:String?,onPinned:()->Unit,modifier:Modifier=Modifier
){
    val wide=geometry!=CockpitGeometry.PORTRAIT
    val compact=geometry==CockpitGeometry.COMPACT_WIDE
    BoxWithConstraints(modifier){
        val height=maxHeight
        val width=maxWidth
        val short=compact||height<340.dp
        val miniHeight=if(short)96.dp else 124.dp
        val gap=if(short)4.dp else 8.dp
        when(family){
            VisualFamily.SIGNATURE->map(Modifier.fillMaxSize())
            VisualFamily.HORIZON->{
                Box(Modifier.fillMaxSize()){
                    map(Modifier.fillMaxSize())
                    Column(Modifier.align(Alignment.TopStart).width(if(wide)minOf(width*.56f,360.dp) else (width-64.dp).coerceAtLeast(100.dp)),verticalArrangement=Arrangement.spacedBy(gap)){
                        navigation()
                        SignatureSpeed(speed,warning,Modifier.width(if(short)82.dp else 110.dp).height(if(short)64.dp else 92.dp))
                    }
                    if(wide){
                        Column(Modifier.align(Alignment.BottomEnd).width((width*.44f).coerceIn(150.dp,340.dp)).padding(bottom=22.dp),verticalArrangement=Arrangement.spacedBy(gap)){
                            CompactJourney(native,Modifier.fillMaxWidth().height(44.dp))
                            media(Modifier.fillMaxWidth().height(miniHeight))
                        }
                    }else{
                        Column(Modifier.align(Alignment.BottomCenter).padding(start=6.dp,end=6.dp,bottom=22.dp),verticalArrangement=Arrangement.spacedBy(gap)){
                            CompactJourney(native,Modifier.fillMaxWidth().height(44.dp))
                            media(Modifier.fillMaxWidth().height(miniHeight))
                        }
                    }
                }
            }
            VisualFamily.CRIMSON->{
                if(wide){
                    Row(Modifier.fillMaxSize(),horizontalArrangement=Arrangement.spacedBy(gap)){
                        Column(Modifier.weight(.40f).fillMaxHeight(),verticalArrangement=Arrangement.spacedBy(gap)){
                            navigation()
                            SportDial(speed,warning,false,Modifier.fillMaxWidth().weight(1f))
                            CompactJourney(native,Modifier.fillMaxWidth().height(44.dp))
                        }
                        Column(Modifier.weight(.60f).fillMaxHeight(),verticalArrangement=Arrangement.spacedBy(gap)){
                            map(Modifier.fillMaxWidth().weight(1f))
                            media(Modifier.fillMaxWidth().height(miniHeight))
                        }
                    }
                }else{
                    Column(Modifier.fillMaxSize(),verticalArrangement=Arrangement.spacedBy(gap)){
                        navigation()
                        Row(Modifier.fillMaxWidth().height(if(short)100.dp else 146.dp),horizontalArrangement=Arrangement.spacedBy(gap)){
                            SportDial(speed,warning,false,Modifier.weight(1f).fillMaxHeight())
                            JourneyMetrics(native,Modifier.weight(1f).fillMaxHeight())
                        }
                        map(Modifier.fillMaxWidth().weight(1f))
                        media(Modifier.fillMaxWidth().height(miniHeight))
                    }
                }
            }
            VisualFamily.ORBITAL->{
                if(wide){
                    Row(Modifier.fillMaxSize(),horizontalArrangement=Arrangement.spacedBy(gap)){
                        Column(Modifier.weight(.46f).fillMaxHeight(),verticalArrangement=Arrangement.spacedBy(gap)){
                            SportDial(speed,warning,true,Modifier.fillMaxWidth().weight(1f))
                            media(Modifier.fillMaxWidth().height(miniHeight))
                        }
                        Column(Modifier.weight(.54f).fillMaxHeight(),verticalArrangement=Arrangement.spacedBy(gap)){
                            navigation()
                            map(Modifier.fillMaxWidth().weight(1f))
                            CompactJourney(native,Modifier.fillMaxWidth().height(44.dp))
                        }
                    }
                }else{
                    Column(Modifier.fillMaxSize(),verticalArrangement=Arrangement.spacedBy(gap)){
                        SportDial(speed,warning,true,Modifier.fillMaxWidth().height(if(short)108.dp else minOf(height*.26f,186.dp)))
                        navigation()
                        map(Modifier.fillMaxWidth().weight(1f))
                        CompactJourney(native,Modifier.fillMaxWidth().height(44.dp))
                        media(Modifier.fillMaxWidth().height(miniHeight))
                    }
                }
            }
            VisualFamily.TRACKLINE->{
                Column(Modifier.fillMaxSize(),verticalArrangement=Arrangement.spacedBy(gap)){
                    if(wide){
                        Row(Modifier.fillMaxWidth().height(if(short)116.dp else 142.dp),horizontalArrangement=Arrangement.spacedBy(gap)){
                            SportDial(speed,warning,false,Modifier.weight(.20f).fillMaxHeight())
                            Column(Modifier.weight(.42f).fillMaxHeight(),verticalArrangement=Arrangement.spacedBy(2.dp)){
                                navigation()
                                if(!short)CompactJourney(native,Modifier.fillMaxWidth().height(40.dp))
                            }
                            media(Modifier.weight(.38f).fillMaxHeight())
                        }
                        if(short)CompactJourney(native,Modifier.fillMaxWidth().height(38.dp))
                    }else{
                        Row(Modifier.fillMaxWidth().height(74.dp),horizontalArrangement=Arrangement.spacedBy(gap)){
                            SignatureSpeed(speed,warning,Modifier.weight(.30f).fillMaxHeight())
                            CompactJourney(native,Modifier.weight(.70f).fillMaxHeight())
                        }
                        navigation()
                        media(Modifier.fillMaxWidth().height(miniHeight))
                    }
                    map(Modifier.fillMaxWidth().weight(1f))
                }
            }
            VisualFamily.AQUA->{
                if(wide){
                    Row(Modifier.fillMaxSize(),horizontalArrangement=Arrangement.spacedBy(gap)){
                        Column(Modifier.weight(.58f).fillMaxHeight(),verticalArrangement=Arrangement.spacedBy(gap)){
                            navigation()
                            map(Modifier.fillMaxWidth().weight(1f))
                        }
                        Column(Modifier.weight(.42f).fillMaxHeight(),verticalArrangement=Arrangement.spacedBy(gap)){
                            Row(Modifier.fillMaxWidth().height(if(short)64.dp else 94.dp),horizontalArrangement=Arrangement.spacedBy(gap)){
                                SignatureSpeed(speed,warning,Modifier.weight(.36f).fillMaxHeight())
                                CompactJourney(native,Modifier.weight(.64f).fillMaxHeight())
                            }
                            media(Modifier.fillMaxWidth().weight(1f))
                            if(!short&&pinnedName!=null&&native.route==null)OutlinedButton(onClick=onPinned,modifier=Modifier.fillMaxWidth()){Text(pinnedName,maxLines=1,overflow=TextOverflow.Ellipsis)}
                        }
                    }
                }else{
                    Column(Modifier.fillMaxSize(),verticalArrangement=Arrangement.spacedBy(gap)){
                        navigation()
                        map(Modifier.fillMaxWidth().weight(1f))
                        Row(Modifier.fillMaxWidth().height(76.dp),horizontalArrangement=Arrangement.spacedBy(gap)){
                            SignatureSpeed(speed,warning,Modifier.weight(.28f).fillMaxHeight())
                            CompactJourney(native,Modifier.weight(.72f).fillMaxHeight())
                        }
                        media(Modifier.fillMaxWidth().height(miniHeight))
                        if(!short&&pinnedName!=null&&native.route==null)OutlinedButton(onClick=onPinned,modifier=Modifier.fillMaxWidth()){Text(pinnedName,maxLines=1,overflow=TextOverflow.Ellipsis)}
                    }
                }
            }
        }
    }
}

@Composable private fun SportDial(speed:Float?,warning:Boolean,orbital:Boolean,modifier:Modifier=Modifier){
    val colors=MaterialTheme.colorScheme
    val accent=if(warning)colors.error else colors.primary
    val arc by animateFloatAsState((speed?:0f).div(180f).coerceIn(0f,1f),animationSpec=motionSpec(),label="Instrument arc")
    SignatureSurface(modifier){
        BoxWithConstraints(Modifier.fillMaxSize(),contentAlignment=Alignment.Center){
            val tileHeight=maxHeight
            val tileWidth=maxWidth
            Canvas(Modifier.fillMaxSize().padding(8.dp)){
                val d=size.minDimension*.86f
                val center=Offset(size.width/2,size.height/2)
                val r=d/2
                val top=Offset(center.x-r,center.y-r)
                val bounds=Size(d,d)
                val start=if(orbital)112f else 140f
                val sweep=if(orbital)316f else 260f
                drawArc(colors.outlineVariant,start,sweep,false,top,bounds,style=Stroke(if(orbital)3.dp.toPx() else 8.dp.toPx(),cap=StrokeCap.Round))
                if(speed!=null)drawArc(accent,start,sweep*arc,false,top,bounds,style=Stroke(if(orbital)5.dp.toPx() else 8.dp.toPx(),cap=StrokeCap.Round))
                if(orbital)drawCircle(colors.outlineVariant.copy(alpha=.6f),radius=r*.76f,center=center,style=Stroke(1.dp.toPx()))
                for(i in 0..12){
                    val a=(start+sweep*i/12)*Math.PI/180
                    val inner=r*(if(i%3==0).77f else .84f)
                    val outer=r*.91f
                    drawLine(if(i%3==0)colors.onSurfaceVariant else colors.outline,
                        Offset(center.x+cos(a).toFloat()*inner,center.y+sin(a).toFloat()*inner),
                        Offset(center.x+cos(a).toFloat()*outer,center.y+sin(a).toFloat()*outer),
                        strokeWidth=if(i%3==0)2.dp.toPx()else 1.dp.toPx())
                }
            }
            Column(horizontalAlignment=Alignment.CenterHorizontally){
                Text(speed?.roundToInt()?.toString()?:"—",style=if(minOf(tileHeight,tileWidth)>=130.dp)MaterialTheme.typography.displayLarge else MaterialTheme.typography.headlineMedium,color=if(warning)accent else colors.onSurface,maxLines=1)
                Text("km/h",style=MaterialTheme.typography.labelSmall)
            }
        }
    }
}
