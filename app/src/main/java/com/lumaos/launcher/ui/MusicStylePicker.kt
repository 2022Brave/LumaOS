package com.lumaos.launcher.ui

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import com.lumaos.launcher.core.MusicStyle

/** Schematic previews: no fake song metadata, no media session side effects. */
@Composable fun MusicStylePicker(selected:MusicStyle,onSelect:(MusicStyle)->Unit){
    val c=MaterialTheme.colorScheme
    BoxWithConstraints(Modifier.fillMaxWidth()){
        val columns=if(maxWidth>=600.dp)3 else if(maxWidth>=300.dp)2 else 1
        Column(Modifier.fillMaxWidth().selectableGroup(),verticalArrangement=Arrangement.spacedBy(8.dp)){
            Text("Player style",style=MaterialTheme.typography.titleLarge)
            MusicStyle.entries.chunked(columns).forEach{group->
                Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.spacedBy(8.dp)){
                    group.forEach{style->
                        val chosen=selected==style
                        // Animate selection color only; no remeasure or continuous preview loops.
                        val tone by animateColorAsState(if(chosen)c.primaryContainer else c.surfaceVariant,tween(180),label="Music style selection")
                        Surface(Modifier.weight(1f).selectable(chosen,role=Role.RadioButton,onClick={onSelect(style)}),shape=RoundedCornerShape(14.dp),color=tone){
                            Column(Modifier.padding(8.dp),verticalArrangement=Arrangement.spacedBy(5.dp)){
                                Canvas(Modifier.fillMaxWidth().height(76.dp)){
                                    val w=size.width;val h=size.height
                                    val dark=Color(0xff10151a)
                                    drawRoundRect(dark,cornerRadius=CornerRadius(9.dp.toPx()))
                                    val art=Brush.linearGradient(listOf(c.primary.copy(alpha=.8f),c.tertiary.copy(alpha=.4f),dark))
                                    when(style){
                                        MusicStyle.IMMERSIVE->drawRoundRect(art,cornerRadius=CornerRadius(8.dp.toPx()))
                                        MusicStyle.VINYL->{drawCircle(c.primary.copy(alpha=.55f),h*.40f,Offset(w*.28f,h*.50f));drawCircle(dark,h*.26f,Offset(w*.28f,h*.50f));drawCircle(c.primary,h*.07f,Offset(w*.28f,h*.50f))}
                                        MusicStyle.MINIMAL->Unit
                                        else->drawRoundRect(art,topLeft=Offset(w*.05f,h*.12f),size=Size(w*.36f,h*.76f),cornerRadius=CornerRadius(6.dp.toPx()))
                                    }
                                    val start=if(style==MusicStyle.MINIMAL||style==MusicStyle.IMMERSIVE)w*.13f else w*.49f
                                    val end=w*.92f
                                    drawLine(Color.White.copy(alpha=.85f),Offset(start,h*.27f),Offset(end,h*.27f),strokeWidth=3.dp.toPx())
                                    drawLine(Color.White.copy(alpha=.40f),Offset(start,h*.39f),Offset(start+(end-start)*.72f,h*.39f),strokeWidth=2.dp.toPx())
                                    if(style==MusicStyle.PULSE||style==MusicStyle.EXPRESSIVE){
                                        for(i in 0..12){val x=start+(end-start)*i/12;val amp=h*(.035f+(i%4)*.018f);drawLine(c.primary,Offset(x,h*.55f-amp),Offset(x,h*.55f+amp),strokeWidth=2.dp.toPx())}
                                    }else drawLine(c.primary,Offset(start,h*.55f),Offset(end,h*.55f),strokeWidth=2.dp.toPx())
                                    repeat(3){i->drawCircle(if(i==1)c.primary else Color.White.copy(alpha=.6f),h*(if(i==1).075f else .04f),Offset(start+(end-start)*(i+1)/4,h*.78f))}
                                }
                                Row(verticalAlignment=Alignment.CenterVertically){
                                    Text(style.label,Modifier.weight(1f),style=MaterialTheme.typography.labelLarge)
                                    if(chosen)Text("✓",color=c.primary)
                                }
                            }
                        }
                    }
                    repeat(columns-group.size){Spacer(Modifier.weight(1f))}
                }
            }
        }
    }
}
