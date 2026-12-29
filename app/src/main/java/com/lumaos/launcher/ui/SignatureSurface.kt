package com.lumaos.launcher.ui
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.unit.dp
import com.lumaos.launcher.ui.design.*

/** Joined panels use one continuous matte surface, without large clipped corners or shader layers. */
val LocalJoinedCockpit=compositionLocalOf{false}

/** Cached optical highlights. No framebuffer sampling or true refraction. */
@Composable
fun SignatureSurface(modifier:Modifier=Modifier,content: @Composable BoxScope.() -> Unit){
    val c=MaterialTheme.colorScheme
    val dark=LocalLumaDark.current
    if(LocalLumaV4.current){
        val t=lumaTokens()
        // Content sections use thin seams/tonal grouping, not another enclosing frame.
        val finish=when(t.materials.kind){
            MaterialKind.VFD->Modifier.drawWithCache{onDrawBehind{drawLine(c.primary.copy(alpha=.42f),Offset.Zero,Offset(size.width,0f),1.dp.toPx())}}
            MaterialKind.TONAL->Modifier.background(c.surfaceContainerLow,t.shapes.material.small)
            MaterialKind.GLASS->Modifier.background(Brush.verticalGradient(listOf(c.primary.copy(alpha=.065f),Color.Transparent)),t.shapes.material.medium)
                .drawWithCache{onDrawBehind{drawLine(c.onSurface.copy(alpha=.22f),Offset(0f,1f),Offset(size.width,1f),1.dp.toPx())}}
        }
        Box(modifier.then(finish)){CompositionLocalProvider(LocalContentColor provides c.onSurface){content()}}
        return
    }
    if(LocalRetro.current){
        val shape=instrumentShape(0,true)
        Box(modifier.clip(shape).background(c.surfaceContainerLow).border(1.dp,c.primary.copy(alpha=.42f),shape)){
            CompositionLocalProvider(LocalContentColor provides c.onSurface){content()}
        }
        return
    }
    if(LocalJoinedCockpit.current){
        val shape=RoundedCornerShape(10.dp)
        // A single inexpensive cached finish keeps neighboring panels visually joined.
        // Never sample the map framebuffer or add a live blur/offscreen composition.
        val fill=remember(c,dark){
            Brush.verticalGradient(
                listOf(
                    lerp(c.surfaceContainer,c.primary,if(dark).055f else .035f),
                    if(dark)lerp(c.surfaceContainer,Color.Black,.12f) else c.surfaceContainerLowest
                )
            )
        }
        val seam=remember(c,dark){
            if(dark)lerp(c.outlineVariant,c.primary,.12f).copy(alpha=.55f)
            else c.outlineVariant.copy(alpha=.70f)
        }
        Box(modifier.background(fill,shape).border(0.75.dp,seam,shape)){
            CompositionLocalProvider(LocalContentColor provides c.onSurface){content()}
        }
        return
    }
    val shape=MaterialTheme.shapes.large
    // Static finish must not change when GPS/thermal policy changes animation budget.
    val fill=remember(c,dark){
        if(dark)Brush.verticalGradient(listOf(lerp(c.surface,c.primary,.09f),lerp(c.surface,Color.Black,.14f)))
        else Brush.verticalGradient(listOf(c.surfaceContainerLowest,lerp(c.surfaceContainerLow,c.primary,.03f)))
    }
    val rim=remember(c,dark){
        if(dark)Brush.verticalGradient(listOf(lerp(c.outlineVariant,c.primary,.36f),c.outlineVariant.copy(alpha=.30f)))
        else Brush.verticalGradient(listOf(lerp(c.outlineVariant,c.primary,.24f),c.outlineVariant.copy(alpha=.60f)))
    }
    Box(modifier.clip(shape).background(fill).drawWithCache{
        val glintAlpha=if(dark).10f else .05f
        val topSheen=if(dark).08f else .04f
        val highlight=Brush.linearGradient(
            listOf(Color.White.copy(alpha=glintAlpha),Color.Transparent,Color.Transparent,c.primary.copy(alpha=if(dark).08f else .035f)),
            start=Offset.Zero,end=Offset(size.width,size.height)
        )
        val sheen=Brush.verticalGradient(listOf(Color.White.copy(alpha=topSheen),Color.Transparent),endY=(size.height*.32f).coerceAtLeast(1f))
        val inset=1.5.dp.toPx()
        onDrawBehind{
            drawRect(highlight)
            drawRect(sheen,size=Size(size.width,size.height*.32f))
            if(dark&&size.width>inset*2&&size.height>inset*2){
                drawRoundRect(
                    color=Color.White.copy(alpha=.04f),
                    topLeft=Offset(inset,inset),
                    size=Size(size.width-inset*2,size.height-inset*2),
                    cornerRadius=androidx.compose.ui.geometry.CornerRadius(18.5.dp.toPx()),
                    style=Stroke(0.75.dp.toPx())
                )
            }
        }
    }.border(0.75.dp,rim,shape)){CompositionLocalProvider(LocalContentColor provides c.onSurface){content()}}
}
