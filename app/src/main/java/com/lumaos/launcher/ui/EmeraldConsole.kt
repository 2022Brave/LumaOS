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

@Composable
internal fun DestinationStrip(onSearch:()->Unit,title:String="Where to?"){
    val c=MaterialTheme.colorScheme
    val shape=RoundedCornerShape(20.dp)
    BoxWithConstraints(Modifier.fillMaxWidth().heightIn(min=64.dp).testTag("destination-strip")
        .clip(shape).drawWithCache {
            val tint=Brush.linearGradient(listOf(lerp(c.surface,c.primary,.24f),
                lerp(c.surface,c.primary,.08f),c.surfaceContainer))
            val rim=Brush.horizontalGradient(listOf(c.primary,c.onSurface.copy(alpha=.24f),c.primary.copy(alpha=.1f)))
            onDrawBehind {
                drawRect(tint)
                drawLine(rim,Offset.Zero,Offset(size.width,0f),2.dp.toPx())
            }
        }.clickable(role=Role.Button,onClickLabel="Search",onClick=onSearch),
        contentAlignment=Alignment.CenterStart){
        val roomy=maxWidth>=340.dp
        Row(Modifier.fillMaxWidth().padding(horizontal=12.dp,vertical=8.dp),
            verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(10.dp)){
            Canvas(Modifier.size(40.dp)){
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

/** Dual segmented scales leave the number readable on narrow portrait tiles. */
@Composable
internal fun SpeedWings(accent:Color,track:Color,fraction:Float){
    Box(Modifier.fillMaxSize().drawWithCache {
        val halo=Brush.radialGradient(listOf(accent.copy(alpha=.16f),Color.Transparent),
            center=Offset(size.width*.5f,size.height*.8f),radius=(size.width*.54f).coerceAtLeast(1f))
        val chrome=lerp(accent,Color.White,.48f)
        val span=(size.width/2-62.dp.toPx()).coerceAtLeast(0f)
        val count=(span/7.dp.toPx()).toInt().coerceIn(1,24)
        val pitch=span/count
        onDrawBehind {
            drawRect(halo)
            if(span>=20.dp.toPx()){
                for(i in 0 until count){
                    val x=62.dp.toPx()+(i+.5f)*pitch
                    val half=size.height*(.18f-.11f*i/count)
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
