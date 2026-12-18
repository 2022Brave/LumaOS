package com.lumaos.launcher.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import com.lumaos.launcher.core.MusicStyle

/** Static previews are independent of the playing media session and device motion budget. */
@Composable fun MusicStylePicker(selected:MusicStyle,onSelect:(MusicStyle)->Unit){
    val c=MaterialTheme.colorScheme
    BoxWithConstraints(Modifier.fillMaxWidth()){
        val columns=if(maxWidth>=300.dp)2 else 1
        val previewHeight=if(maxWidth>=600.dp)152.dp else 108.dp
        Column(Modifier.widthIn(max=760.dp).fillMaxWidth().align(Alignment.TopCenter).selectableGroup(),verticalArrangement=Arrangement.spacedBy(12.dp)){
            Text("Player style",style=MaterialTheme.typography.titleLarge)
            MusicStyle.entries.chunked(columns).forEach{group->
                Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.spacedBy(10.dp)){
                    group.forEach{style->
                        val chosen=selected==style
                        val shape=RoundedCornerShape(20.dp)
                        Surface(
                            Modifier.weight(1f).testTag("music-style-"+style.name)
                                .border(if(chosen)2.dp else 1.dp,if(chosen)c.primary else c.outlineVariant,shape)
                                .selectable(chosen,role=Role.RadioButton,onClick={onSelect(style)}),
                            shape=shape,color=c.surfaceContainer
                        ){
                            Column(Modifier.padding(10.dp),verticalArrangement=Arrangement.spacedBy(8.dp)){
                                Canvas(Modifier.fillMaxWidth().height(previewHeight)){
                                    val w=size.width;val h=size.height
                                    val corner=CornerRadius(12.dp.toPx())
                                    val art=Brush.linearGradient(listOf(c.primary,c.tertiary,Color(0xff161c24)),start=Offset.Zero,end=Offset(w,h))
                                    drawRoundRect(art,cornerRadius=corner)
                                    drawRoundRect(Brush.verticalGradient(listOf(Color.Transparent,Color.Black.copy(alpha=.76f))),cornerRadius=corner)
                                    if(style==MusicStyle.LUMA_GLASS){
                                        val origin=Offset(w*.08f,h*.43f)
                                        val panel=Size(w*.84f,h*.49f)
                                        val radius=CornerRadius(10.dp.toPx())
                                        drawRoundRect(Brush.verticalGradient(listOf(Color.White.copy(alpha=.22f),Color.White.copy(alpha=.07f))),topLeft=origin,size=panel,cornerRadius=radius)
                                        drawRoundRect(Color.White.copy(alpha=.48f),topLeft=origin,size=panel,cornerRadius=radius,style=Stroke(1.dp.toPx()))
                                    }
                                    val start=w*.16f;val end=w*.84f
                                    drawLine(Color.White.copy(alpha=.94f),Offset(start,h*.55f),Offset(start+(end-start)*.66f,h*.55f),strokeWidth=3.dp.toPx())
                                    drawLine(Color.White.copy(alpha=.58f),Offset(start,h*.64f),Offset(start+(end-start)*.44f,h*.64f),strokeWidth=2.dp.toPx())
                                    drawLine(Color.White.copy(alpha=.30f),Offset(start,h*.70f),Offset(end,h*.70f),strokeWidth=2.dp.toPx())
                                    drawLine(Color.White,Offset(start,h*.70f),Offset(w*.50f,h*.70f),strokeWidth=2.dp.toPx())
                                    repeat(3){i->drawCircle(if(i==1)Color.White else Color.White.copy(alpha=.48f),h*(if(i==1).065f else .035f),Offset(start+(end-start)*(i+1)/4,h*.82f))}
                                }
                                Row(verticalAlignment=Alignment.CenterVertically){
                                    Text(style.label,Modifier.weight(1f),style=MaterialTheme.typography.titleSmall)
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
