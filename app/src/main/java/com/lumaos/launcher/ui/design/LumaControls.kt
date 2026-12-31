package com.lumaos.launcher.ui.design

import androidx.compose.animation.core.animateFloatAsState
import com.lumaos.launcher.ui.interactionMotionAllowed
import com.lumaos.launcher.ui.feedbackSpec
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp

/** Theme-native labeled controls. Native semantics keep keyboard, touch & accessibility input intact. */
@Composable fun LumaAction(label:String,onClick:()->Unit,modifier:Modifier=Modifier,enabled:Boolean=true,primary:Boolean=false){
    LumaButton(onClick,label,modifier.heightIn(min=56.dp),enabled,primary){
        Text(label,Modifier.padding(horizontal=12.dp,vertical=8.dp),style=MaterialTheme.typography.labelLarge)
    }
}

@Composable fun LumaChoice(label:String,selected:Boolean,onClick:()->Unit,modifier:Modifier=Modifier,enabled:Boolean=true){
    val t=lumaTokens();val c=t.colors.scheme
    val target=if(selected)1f else 0f
    val focus=if(enabled&&interactionMotionAllowed())animateFloatAsState(target,feedbackSpec(selected),label="Choice selection").value.coerceIn(0f,1f)else target
    val shape=when(t.materials.kind){
        MaterialKind.VFD->t.shapes.control
        MaterialKind.TONAL->RoundedCornerShape((12f+12f*focus).dp)
        MaterialKind.GLASS->RoundedCornerShape(28.dp)
    }
    val fill=when{
        !enabled->c.surfaceContainerLow
        t.materials.kind==MaterialKind.TONAL->lerp(c.surfaceContainerLow,c.primary,focus)
        else->lerp(c.surfaceContainerLow,lerp(c.surface,c.primary,.20f),focus)
    }
    val ink=when{
        !enabled->c.onSurface.copy(alpha=.45f)
        t.materials.kind==MaterialKind.TONAL&&focus>=.5f->c.onPrimary
        selected->c.primary
        else->c.onSurface
    }
    val rim=when(t.materials.kind){
        MaterialKind.VFD->Modifier.border(1.dp,c.primary.copy(alpha=if(selected).85f else .32f),shape)
        MaterialKind.TONAL->Modifier
        MaterialKind.GLASS->Modifier.border(1.dp,Brush.verticalGradient(listOf(c.onSurface.copy(alpha=.32f),c.primary.copy(alpha=if(selected).7f else .16f))),shape)
    }
    Row(modifier.heightIn(min=52.dp).clip(shape).background(fill).then(rim)
        .selectable(selected=selected,enabled=enabled,role=Role.RadioButton,onClick=onClick)
        .padding(horizontal=12.dp,vertical=8.dp),verticalAlignment=Alignment.CenterVertically,
        horizontalArrangement=Arrangement.spacedBy(8.dp)){
        Canvas(Modifier.size(14.dp)){
            val radius=size.minDimension/2f
            if(t.materials.kind==MaterialKind.VFD){
                drawRect(ink.copy(alpha=.75f),style=androidx.compose.ui.graphics.drawscope.Stroke(1.dp.toPx()))
                if(selected)drawRect(ink,Offset(3.dp.toPx(),3.dp.toPx()),Size(size.width-6.dp.toPx(),size.height-6.dp.toPx()))
            }else{
                drawCircle(ink.copy(alpha=.7f),radius-1.dp.toPx(),style=androidx.compose.ui.graphics.drawscope.Stroke(1.5.dp.toPx()))
                if(selected)drawCircle(ink,radius*.53f)
            }
        }
        Text(label,color=ink,style=MaterialTheme.typography.labelLarge)
    }
}

@Composable fun LumaToggle(label:String,checked:Boolean,onCheckedChange:(Boolean)->Unit,modifier:Modifier=Modifier,enabled:Boolean=true){
    val t=lumaTokens();val c=t.colors.scheme
    val track=if(t.materials.kind==MaterialKind.VFD)t.shapes.control else RoundedCornerShape(28.dp)
    val knob=if(t.materials.kind==MaterialKind.VFD)t.shapes.control else CircleShape
    val active=if(checked&&enabled)c.primary else c.outline
    val target=if(checked)1f else 0f
    val position=if(enabled&&interactionMotionAllowed())animateFloatAsState(target,feedbackSpec(checked),label="Switch thumb").value.coerceIn(0f,1f) else target
    Row(modifier.heightIn(min=56.dp).toggleable(checked,enabled=enabled,role=Role.Switch,onValueChange=onCheckedChange),
        verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(12.dp)){
        Text(label,Modifier.weight(1f),style=MaterialTheme.typography.bodyLarge,color=if(enabled)c.onSurface else c.onSurfaceVariant)
        Box(Modifier.size(width=78.dp,height=38.dp).clip(track)
            .background(if(checked)lerp(c.surface,c.primary,.3f)else c.surfaceContainerLow)
            .border(1.dp,active.copy(alpha=if(enabled).75f else .3f),track)
            .padding(4.dp)){
            Box(Modifier.align(Alignment.CenterStart).offset(x=(40f*position).dp)
                .size(30.dp).background(active,knob),contentAlignment=Alignment.Center){
                if(t.materials.kind==MaterialKind.VFD)Text(if(checked)"I" else "O",color=if(checked)c.onPrimary else c.background,style=MaterialTheme.typography.labelLarge)
            }
        }
    }
}

/** Native Slider still owns drag/value semantics. Track and thumb are painted by the active language.
 * No per-frame GPU effects, allocation-heavy shaders or nonfunctional custom gestures. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable fun LumaSlider(value:Float,onValueChange:(Float)->Unit,valueRange:ClosedFloatingPointRange<Float>,
    label:String,modifier:Modifier=Modifier,enabled:Boolean=true,
    interactionSource:MutableInteractionSource=remember{MutableInteractionSource()}){
    val t=lumaTokens();val c=t.colors.scheme
    val rtl=LocalLayoutDirection.current==LayoutDirection.Rtl
    val active=if(enabled)c.primary else c.onSurfaceVariant.copy(alpha=.45f)
    val inactive=c.outlineVariant
    Slider(value=value,onValueChange=onValueChange,valueRange=valueRange,enabled=enabled,
        interactionSource=interactionSource,modifier=modifier.heightIn(min=56.dp).semantics{contentDescription=label},
        thumb={
            val shape=if(t.materials.kind==MaterialKind.VFD)t.shapes.control else RoundedCornerShape(20.dp)
            val width=when(t.materials.kind){MaterialKind.VFD->14.dp;MaterialKind.TONAL->18.dp;MaterialKind.GLASS->28.dp}
            val height=when(t.materials.kind){MaterialKind.VFD->30.dp;MaterialKind.TONAL->40.dp;MaterialKind.GLASS->28.dp}
            Box(Modifier.size(width,height).clip(shape).background(active)
                .then(if(t.materials.kind==MaterialKind.GLASS)Modifier.border(1.dp,c.onSurface.copy(alpha=.7f),shape)else Modifier))
        },
        track={state->
            val span=(valueRange.endInclusive-valueRange.start).takeIf{it>0f}?:1f
            val amount=((state.value-valueRange.start)/span).coerceIn(0f,1f)
            Canvas(Modifier.fillMaxWidth().height(if(t.materials.kind==MaterialKind.TONAL)24.dp else 18.dp)){
                if(t.materials.kind==MaterialKind.VFD){
                    val cells=20;val gap=2.dp.toPx();val cell=(size.width-(cells-1)*gap)/cells
                    if(cell>0)for(i in 0 until cells){
                        val slot=if(rtl)cells-1-i else i
                        val tone=if((i+1).toFloat()/cells<=amount+.001f)active else inactive
                        drawRect(tone,Offset(slot*(cell+gap),0f),Size(cell,size.height))
                    }
                }else{
                    val radius=CornerRadius(size.height/2)
                    drawRoundRect(inactive.copy(alpha=if(t.materials.kind==MaterialKind.GLASS).65f else 1f),cornerRadius=radius)
                    val w=size.width*amount
                    if(w>0f){
                        val left=if(rtl)size.width-w else 0f
                        val corner=CornerRadius(minOf(size.height/2,w/2))
                        if(t.materials.kind==MaterialKind.GLASS){
                            drawRoundRect(Brush.verticalGradient(listOf(lerp(active,Color.White,.30f),active,active.copy(alpha=.65f))),
                                topLeft=Offset(left,0f),size=Size(w,size.height),cornerRadius=corner)
                            drawLine(c.onSurface.copy(alpha=.55f),Offset(left+minOf(w*.15f,4.dp.toPx()),2.dp.toPx()),Offset(left+w-minOf(w*.15f,4.dp.toPx()),2.dp.toPx()),strokeWidth=1.dp.toPx())
                        }else drawRoundRect(active,Offset(left,0f),Size(w,size.height),cornerRadius=corner)
                    }
                }
            }
        })
}
