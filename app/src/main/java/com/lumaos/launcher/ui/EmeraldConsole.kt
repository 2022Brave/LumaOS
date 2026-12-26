package com.lumaos.launcher.ui

import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp

import androidx.compose.foundation.shape.CircleShape
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import com.lumaos.launcher.core.Fix
import kotlin.math.roundToInt

@Composable
internal fun CockpitStatusStrip(
    info:DashboardInfo,
    fix:Fix?,
    onControls:()->Unit,
    modifier:Modifier=Modifier,
    wifiActive:Boolean?=null,
    btConnected:Boolean=false
){
    val c=MaterialTheme.colorScheme
    val dark=LocalLumaDark.current
    val gpsReady=fix!=null
    val gpsColor=if(gpsReady)c.primary else lerp(c.onSurfaceVariant,Color(0xffffb13b),if(dark).65f else .45f)
    Row(
        modifier.fillMaxWidth().padding(horizontal=6.dp,vertical=2.dp),
        verticalAlignment=Alignment.CenterVertically,
        horizontalArrangement=Arrangement.spacedBy(8.dp)
    ){
        Text(
            info.clock.ifBlank{"--:--"},
            style=MaterialTheme.typography.titleMedium,
            fontWeight=FontWeight.SemiBold,
            color=c.onSurface,
            maxLines=1
        )
        if(info.date.isNotBlank()){
            Text(
                info.date,
                style=MaterialTheme.typography.labelSmall,
                color=c.onSurfaceVariant,
                maxLines=1,
                overflow=TextOverflow.Ellipsis,
                modifier=Modifier.weight(1f,fill=false)
            )
        }
        Spacer(Modifier.weight(1f))
        info.weather?.takeIf{it.isNotBlank()&&it!="Weather unavailable"}?.let{w->
            Text(
                w.substringBefore(" · "),
                style=MaterialTheme.typography.labelSmall,
                color=c.onSurface,
                maxLines=1
            )
        }
        if(wifiActive==true){
            Box(
                Modifier.clip(RoundedCornerShape(8.dp))
                    .background(c.primary.copy(alpha=if(dark).18f else .12f))
                    .padding(horizontal=6.dp,vertical=2.dp)
            ){
                Text("Wi‑Fi",style=MaterialTheme.typography.labelSmall,color=c.primary,maxLines=1)
            }
        }
        if(btConnected){
            Box(
                Modifier.clip(RoundedCornerShape(8.dp))
                    .background(c.primary.copy(alpha=if(dark).18f else .12f))
                    .padding(horizontal=6.dp,vertical=2.dp)
            ){
                Text("BT",style=MaterialTheme.typography.labelSmall,color=c.primary,maxLines=1)
            }
        }
        Row(verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(4.dp)){
            Box(Modifier.size(7.dp).clip(CircleShape).background(gpsColor))
            Text(
                fix?.let{"±${it.accuracyM.roundToInt()}m"}?:"GPS",
                style=MaterialTheme.typography.labelSmall,
                color=c.onSurfaceVariant,
                maxLines=1
            )
        }
        Box(
            Modifier.size(30.dp).clip(RoundedCornerShape(9.dp))
                .background(c.surfaceContainerHigh.copy(alpha=if(dark).72f else .92f))
                .clickable(role=Role.Button,onClickLabel="Control centre",onClick=onControls)
                .semantics{contentDescription="Control centre"},
            contentAlignment=Alignment.Center
        ){
            Text("≡",style=MaterialTheme.typography.titleMedium,color=c.onSurface)
        }
    }
}

@Composable
internal fun DestinationStrip(onSearch:()->Unit,title:String="Where to?"){
    val c=MaterialTheme.colorScheme
    val dark=LocalLumaDark.current
    val retro=LocalRetro.current
    val shape=instrumentShape(1,retro)
    BoxWithConstraints(Modifier.fillMaxWidth().heightIn(min=58.dp).testTag("destination-strip")
        .clip(shape).drawWithCache {
            val tint=if(retro)Brush.horizontalGradient(listOf(c.surfaceContainerLow,c.surfaceContainerLow)) else Brush.linearGradient(listOf(
                lerp(c.surfaceContainerHigh,c.primary,if(dark).20f else .10f),
                lerp(c.surfaceContainer,c.primary,if(dark).07f else .04f),
                if(dark)lerp(c.surfaceContainer,Color.Black,.10f) else c.surfaceContainerLowest
            ))
            val rim=Brush.horizontalGradient(listOf(c.primary.copy(alpha=if(dark).90f else .65f),c.onSurface.copy(alpha=if(dark).20f else .12f),c.primary.copy(alpha=.12f)))
            onDrawBehind {
                drawRect(tint)
                if(!retro)drawLine(rim,Offset.Zero,Offset(size.width,0f),1.75.dp.toPx())
            }
        }.border(0.75.dp,if(retro)c.primary.copy(alpha=.65f) else c.outlineVariant.copy(alpha=if(dark).45f else .65f),shape)
        .clickable(role=Role.Button,onClickLabel="Search",onClick=onSearch),
        contentAlignment=Alignment.CenterStart){
        val roomy=maxWidth>=340.dp
        Row(Modifier.fillMaxWidth().padding(horizontal=12.dp,vertical=8.dp),
            verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(10.dp)){
            Canvas(Modifier.size(38.dp)){
                val w=size.width
                drawCircle(c.primary)
                drawCircle(c.onPrimary,w*.17f,Offset(w*.45f,w*.45f),style=Stroke(2.5.dp.toPx()))
                drawLine(c.onPrimary,Offset(w*.58f,w*.58f),Offset(w*.72f,w*.72f),2.5.dp.toPx(),StrokeCap.Round)
            }
            Text(title,Modifier.weight(1f),style=if(roomy)MaterialTheme.typography.titleLarge else MaterialTheme.typography.titleMedium,
                fontWeight=FontWeight.SemiBold,color=c.onSurface,maxLines=1,overflow=TextOverflow.Ellipsis)
            if(roomy)Text("Search",style=MaterialTheme.typography.labelLarge,color=c.primary)
        }
    }
}

/** Dual segmented scales leave the number readable on narrow portrait tiles in dark and day modes. */
@Composable
internal fun SpeedWings(accent:Color,track:Color,fraction:Float){
    val dark=LocalLumaDark.current
    Box(Modifier.fillMaxSize().drawWithCache {
        val halo=Brush.radialGradient(listOf(accent.copy(alpha=if(dark).18f else .11f),Color.Transparent),
            center=Offset(size.width*.5f,size.height*.78f),radius=(size.width*.56f).coerceAtLeast(1f))
        val chrome=if(dark)lerp(accent,Color.White,.48f) else lerp(accent,Color(0xff14171a),.32f)
        val span=(size.width/2-62.dp.toPx()).coerceAtLeast(0f)
        val count=(span/7.dp.toPx()).toInt().coerceIn(1,24)
        val pitch=span/count
        onDrawBehind {
            drawRect(halo)
            if(span>=20.dp.toPx()){
                for(i in 0 until count){
                    val x=62.dp.toPx()+(i+.5f)*pitch
                    val half=size.height*(.20f-.11f*i/count)
                    val lit=(fraction*count-i).coerceIn(0f,1f)
                    val color=lerp(track,if(i%4==0)chrome else accent,lit)
                    for(side in -1..1 step 2){
                        val start=center+Offset(side*x,half)
                        val end=center+Offset(side*(x+pitch*.4f),-half)
                        drawLine(color,start,end,pitch*.50f,StrokeCap.Round)
                    }
                }
            }
        }
    })
}
