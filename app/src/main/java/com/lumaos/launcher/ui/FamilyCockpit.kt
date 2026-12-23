package com.lumaos.launcher.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.ui.platform.testTag
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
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
    pinnedName:String?,onPinned:()->Unit,modifier:Modifier=Modifier,
    statusStrip:(@Composable (Modifier)->Unit)?=null,
    homeDestination:Destination?=null,workDestination:Destination?=null,onQuickDestination:((Destination)->Unit)?=null
){
    val wide=geometry!=CockpitGeometry.PORTRAIT
    val compact=geometry==CockpitGeometry.COMPACT_WIDE
    BoxWithConstraints(modifier){
        val height=maxHeight
        val width=maxWidth
        val short=compact||height<340.dp
        val showStatus=statusStrip!=null&&height>=360.dp
        val showQuickRow=native.route==null&&height>=380.dp&&onQuickDestination!=null&&(homeDestination!=null||workDestination!=null)
        val miniHeight=cockpitMediaHeight(height.value).dp
        val gap=2.dp
        val panel=MaterialTheme.colorScheme.surfaceContainer
        val startSafe=Modifier.background(panel).windowInsetsPadding(WindowInsets.displayCutout.only(WindowInsetsSides.Start))
        val endSafe=Modifier.background(panel).windowInsetsPadding(WindowInsets.displayCutout.only(WindowInsetsSides.End))
        val bothSafe=Modifier.background(panel).windowInsetsPadding(WindowInsets.displayCutout.only(WindowInsetsSides.Horizontal))
        val safeNavigation:@Composable (Modifier)->Unit={safe->Box(Modifier.fillMaxWidth().then(safe)){navigation()}}
        val quickRow:@Composable (Modifier)->Unit={m->
            Row(m.fillMaxWidth(),horizontalArrangement=Arrangement.spacedBy(4.dp)){
                homeDestination?.let{d->
                    FilledTonalButton(onClick={onQuickDestination?.invoke(d)},modifier=Modifier.weight(1f).heightIn(min=40.dp),contentPadding=PaddingValues(horizontal=8.dp,vertical=4.dp)){
                        Text("Home",maxLines=1,overflow=TextOverflow.Ellipsis)
                    }
                }
                workDestination?.let{d->
                    FilledTonalButton(onClick={onQuickDestination?.invoke(d)},modifier=Modifier.weight(1f).heightIn(min=40.dp),contentPadding=PaddingValues(horizontal=8.dp,vertical=4.dp)){
                        Text("Work",maxLines=1,overflow=TextOverflow.Ellipsis)
                    }
                }
            }
        }
        when(family){
            VisualFamily.MONOLITH,VisualFamily.CONTINUUM,VisualFamily.MERIDIAN,VisualFamily.ATLAS,VisualFamily.APEX->JoinedCockpit(family,native,speed,warning,navigation,map,media,Modifier.fillMaxSize(),statusStrip=statusStrip)
            VisualFamily.SIGNATURE->map(Modifier.fillMaxSize())
            VisualFamily.HORIZON->{
                if(wide&&compactHorizonSplit(width.value,height.value)){
                    Row(Modifier.fillMaxSize(),horizontalArrangement=Arrangement.spacedBy(gap)){
                        map(Modifier.weight(.57f).fillMaxHeight())
                        Column(Modifier.weight(.43f).fillMaxHeight().then(endSafe),verticalArrangement=Arrangement.spacedBy(gap)){
                            if(showStatus)statusStrip?.invoke(Modifier.fillMaxWidth())
                            navigation()
                            Row(Modifier.fillMaxWidth().weight(.85f),horizontalArrangement=Arrangement.spacedBy(gap)){
                                SignatureSpeed(speed,warning,Modifier.weight(.48f).fillMaxHeight())
                                CompactJourney(native,Modifier.weight(.52f).fillMaxHeight())
                            }
                            if(showQuickRow)quickRow(Modifier)
                            media(Modifier.fillMaxWidth().weight(1.35f))
                        }
                    }
                }else Box(Modifier.fillMaxSize()){
                    map(Modifier.fillMaxSize())
                    Column(Modifier.align(Alignment.TopStart).then(startSafe).width(if(wide)minOf(width*.56f,360.dp) else (width-64.dp).coerceAtLeast(100.dp)),verticalArrangement=Arrangement.spacedBy(gap)){
                        if(showStatus)statusStrip?.invoke(Modifier.fillMaxWidth().background(panel.copy(alpha=.90f)))
                        navigation()
                        SignatureSpeed(speed,warning,Modifier.width(if(short)82.dp else 110.dp).height(if(short)64.dp else 92.dp))
                    }
                    if(wide){
                        Column(Modifier.align(Alignment.BottomEnd).then(endSafe).width((width*.44f).coerceIn(150.dp,340.dp)).padding(bottom=22.dp),verticalArrangement=Arrangement.spacedBy(gap)){
                            CompactJourney(native,Modifier.fillMaxWidth().height(44.dp))
                            media(Modifier.fillMaxWidth().then(bothSafe).height(miniHeight))
                        }
                    }else{
                        Column(Modifier.align(Alignment.BottomCenter).then(bothSafe).padding(start=6.dp,end=6.dp,bottom=22.dp),verticalArrangement=Arrangement.spacedBy(gap)){
                            CompactJourney(native,Modifier.fillMaxWidth().height(44.dp))
                            media(Modifier.fillMaxWidth().then(bothSafe).height(miniHeight))
                        }
                    }
                }
            }
            VisualFamily.CRIMSON->{
                if(wide){
                    Row(Modifier.fillMaxSize(),horizontalArrangement=Arrangement.spacedBy(gap)){
                        Column(Modifier.weight(.40f).fillMaxHeight().then(startSafe),verticalArrangement=Arrangement.spacedBy(gap)){
                            if(showStatus)statusStrip?.invoke(Modifier.fillMaxWidth())
                            navigation()
                            SportDial(speed,warning,false,Modifier.fillMaxWidth().weight(1f))
                            CompactJourney(native,Modifier.fillMaxWidth().height(44.dp))
                        }
                        Column(Modifier.weight(.60f).fillMaxHeight(),verticalArrangement=Arrangement.spacedBy(gap)){
                            map(Modifier.fillMaxWidth().weight(1.9f))
                            media(Modifier.fillMaxWidth().weight(1f).then(endSafe))
                        }
                    }
                }else{
                    Column(Modifier.fillMaxSize(),verticalArrangement=Arrangement.spacedBy(gap)){
                        if(showStatus)statusStrip?.invoke(Modifier.fillMaxWidth().then(bothSafe))
                        safeNavigation(bothSafe)
                        Row(Modifier.fillMaxWidth().then(bothSafe).height(if(short)100.dp else 146.dp),horizontalArrangement=Arrangement.spacedBy(gap)){
                            SportDial(speed,warning,false,Modifier.weight(1f).fillMaxHeight())
                            JourneyMetrics(native,Modifier.weight(1f).fillMaxHeight())
                        }
                        map(Modifier.fillMaxWidth().weight(1f))
                        media(Modifier.fillMaxWidth().then(bothSafe).height(miniHeight))
                    }
                }
            }
            VisualFamily.ORBITAL->{
                if(wide){
                    Row(Modifier.fillMaxSize(),horizontalArrangement=Arrangement.spacedBy(gap)){
                        Column(Modifier.weight(.46f).fillMaxHeight().then(startSafe),verticalArrangement=Arrangement.spacedBy(gap)){
                            if(showStatus)statusStrip?.invoke(Modifier.fillMaxWidth())
                            SportDial(speed,warning,true,Modifier.fillMaxWidth().weight(1.2f))
                            media(Modifier.fillMaxWidth().weight(1f))
                        }
                        Column(Modifier.weight(.54f).fillMaxHeight(),verticalArrangement=Arrangement.spacedBy(gap)){
                            safeNavigation(endSafe)
                            map(Modifier.fillMaxWidth().weight(1f))
                            CompactJourney(native,Modifier.fillMaxWidth().then(endSafe).height(44.dp))
                        }
                    }
                }else{
                    Column(Modifier.fillMaxSize(),verticalArrangement=Arrangement.spacedBy(gap)){
                        if(showStatus)statusStrip?.invoke(Modifier.fillMaxWidth().then(bothSafe))
                        SportDial(speed,warning,true,Modifier.fillMaxWidth().then(bothSafe).height(if(short)108.dp else minOf(height*.26f,186.dp)))
                        safeNavigation(bothSafe)
                        map(Modifier.fillMaxWidth().weight(1f))
                        CompactJourney(native,Modifier.fillMaxWidth().then(bothSafe).height(44.dp))
                        media(Modifier.fillMaxWidth().then(bothSafe).height(miniHeight))
                    }
                }
            }
            VisualFamily.TRACKLINE->{
                Column(Modifier.fillMaxSize(),verticalArrangement=Arrangement.spacedBy(gap)){
                    if(showStatus)statusStrip?.invoke(Modifier.fillMaxWidth().then(bothSafe))
                    if(wide){
                        Row(Modifier.fillMaxWidth().then(bothSafe).height(if(short)116.dp else 142.dp),horizontalArrangement=Arrangement.spacedBy(gap)){
                            SportDial(speed,warning,false,Modifier.weight(.20f).fillMaxHeight())
                            Column(Modifier.weight(.42f).fillMaxHeight(),verticalArrangement=Arrangement.spacedBy(2.dp)){
                                navigation()
                                CompactJourney(native,Modifier.fillMaxWidth().weight(1f))
                            }
                            media(Modifier.weight(.38f).fillMaxHeight())
                        }
                    }else{
                        Row(Modifier.fillMaxWidth().then(bothSafe).height(74.dp),horizontalArrangement=Arrangement.spacedBy(gap)){
                            SignatureSpeed(speed,warning,Modifier.weight(.30f).fillMaxHeight())
                            CompactJourney(native,Modifier.weight(.70f).fillMaxHeight())
                        }
                        safeNavigation(bothSafe)
                        media(Modifier.fillMaxWidth().then(bothSafe).height(miniHeight))
                    }
                    map(Modifier.fillMaxWidth().weight(1f))
                }
            }
            VisualFamily.AQUA->{
                if(wide){
                    Row(Modifier.fillMaxSize(),horizontalArrangement=Arrangement.spacedBy(gap)){
                        Column(Modifier.weight(.58f).fillMaxHeight(),verticalArrangement=Arrangement.spacedBy(gap)){
                            safeNavigation(startSafe)
                            map(Modifier.fillMaxWidth().weight(1f))
                        }
                        Column(Modifier.weight(.42f).fillMaxHeight().then(endSafe),verticalArrangement=Arrangement.spacedBy(gap)){
                            if(showStatus)statusStrip?.invoke(Modifier.fillMaxWidth())
                            Row(Modifier.fillMaxWidth().height(if(short)76.dp else minOf(height*.24f,128.dp)),horizontalArrangement=Arrangement.spacedBy(gap)){
                                SignatureSpeed(speed,warning,Modifier.weight(.36f).fillMaxHeight())
                                CompactJourney(native,Modifier.weight(.64f).fillMaxHeight())
                            }
                            if(showQuickRow)quickRow(Modifier)
                            else if(!short&&pinnedName!=null&&native.route==null)OutlinedButton(onClick=onPinned,modifier=Modifier.fillMaxWidth()){Text(pinnedName,maxLines=1,overflow=TextOverflow.Ellipsis)}
                            media(Modifier.fillMaxWidth().weight(1f))
                        }
                    }
                }else{
                    Column(Modifier.fillMaxSize(),verticalArrangement=Arrangement.spacedBy(gap)){
                        if(showStatus)statusStrip?.invoke(Modifier.fillMaxWidth().then(bothSafe))
                        safeNavigation(bothSafe)
                        map(Modifier.fillMaxWidth().weight(1f))
                        Row(Modifier.fillMaxWidth().then(bothSafe).height(76.dp),horizontalArrangement=Arrangement.spacedBy(gap)){
                            SignatureSpeed(speed,warning,Modifier.weight(.28f).fillMaxHeight())
                            CompactJourney(native,Modifier.weight(.72f).fillMaxHeight())
                        }
                        media(Modifier.fillMaxWidth().then(bothSafe).height(miniHeight))
                        if(!short&&pinnedName!=null&&native.route==null)OutlinedButton(onClick=onPinned,modifier=Modifier.fillMaxWidth()){Text(pinnedName,maxLines=1,overflow=TextOverflow.Ellipsis)}
                    }
                }
            }
        }
    }
}

@Composable private fun SportDial(speed:Float?,warning:Boolean,orbital:Boolean,modifier:Modifier=Modifier){
    val colors=MaterialTheme.colorScheme
    val dark=LocalLumaDark.current
    val accent=if(warning)colors.error else colors.primary
    val highlight=if(dark)lerp(accent,Color.White,.38f) else lerp(accent,Color(0xff14171a),.28f)
    val reading=speed?.takeIf{it.isFinite()&&it>=0f}
    val arc by animateFloatAsState((reading?:0f).div(180f).coerceIn(0f,1f),animationSpec=motionSpec(),label="Instrument arc")
    SignatureSurface(modifier){
        BoxWithConstraints(Modifier.fillMaxSize(),contentAlignment=Alignment.Center){
            val tileHeight=maxHeight
            val tileWidth=maxWidth
            Canvas(Modifier.fillMaxSize().padding(8.dp)){
                val d=size.minDimension*.82f
                val center=Offset(size.width/2,size.height/2)
                val r=d/2
                val top=Offset(center.x-r,center.y-r)
                val bounds=Size(d,d)
                val start=if(orbital)112f else 140f
                val sweep=if(orbital)316f else 260f
                drawArc(colors.outlineVariant,start,sweep,false,top,bounds,style=Stroke(if(orbital)3.dp.toPx() else 8.dp.toPx(),cap=StrokeCap.Round))
                if(reading!=null&&arc>0f){
                    val thickness=if(orbital)5.dp.toPx() else 8.dp.toPx()
                    drawArc(accent.copy(alpha=if(dark).14f else .10f),start,sweep*arc,false,top,bounds,style=Stroke(thickness+5.dp.toPx(),cap=StrokeCap.Round))
                    drawArc(brush=Brush.linearGradient(listOf(accent,highlight),start=Offset(0f,size.height),end=Offset(size.width,0f)),startAngle=start,sweepAngle=sweep*arc,useCenter=false,topLeft=top,size=bounds,style=Stroke(thickness,cap=StrokeCap.Round))
                }
                if(orbital){
                    drawCircle(colors.outlineVariant.copy(alpha=if(dark).65f else .80f),radius=r*.76f,center=center,style=Stroke(1.dp.toPx()))
                    drawArc(accent.copy(alpha=if(dark).25f else .20f),start,sweep,false,Offset(center.x-r*.91f,center.y-r*.91f),Size(d*.91f,d*.91f),style=Stroke(1.dp.toPx()))
                }
                if(r>=45.dp.toPx()&&reading!=null){
                    val angle=(start+sweep*arc)*Math.PI/180
                    val dx=cos(angle).toFloat();val dy=sin(angle).toFloat()
                    drawLine(accent,Offset(center.x+dx*r*.70f,center.y+dy*r*.70f),Offset(center.x+dx*r*.94f,center.y+dy*r*.94f),strokeWidth=2.5.dp.toPx(),cap=StrokeCap.Round)
                }
                for(i in 0..12){
                    val a=(start+sweep*i/12)*Math.PI/180
                    val inner=r*(if(i%3==0).77f else .84f)
                    val outer=r*.91f
                    drawLine(if(i%3==0)colors.onSurfaceVariant else colors.outline.copy(alpha=if(dark).7f else .85f),
                        Offset(center.x+cos(a).toFloat()*inner,center.y+sin(a).toFloat()*inner),
                        Offset(center.x+cos(a).toFloat()*outer,center.y+sin(a).toFloat()*outer),
                        strokeWidth=if(i%3==0)2.dp.toPx()else 1.dp.toPx())
                }
            }
            Column(horizontalAlignment=Alignment.CenterHorizontally){
                Text(reading?.roundToInt()?.toString()?:"—",style=if(minOf(tileHeight,tileWidth)>=130.dp)MaterialTheme.typography.displayLarge else MaterialTheme.typography.headlineMedium,fontWeight=FontWeight.SemiBold,color=if(warning)accent else colors.onSurface,maxLines=1)
                Text("km/h",style=MaterialTheme.typography.labelSmall,color=colors.onSurfaceVariant)
            }
        }
    }
}
