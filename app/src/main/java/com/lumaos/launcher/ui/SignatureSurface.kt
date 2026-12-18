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

/** Joined panels use one continuous matte surface, without large clipped corners or shader layers. */
val LocalJoinedCockpit=compositionLocalOf{false}

/** Cached optical highlights. No framebuffer sampling or true refraction. */
@Composable
fun SignatureSurface(modifier:Modifier=Modifier,content: @Composable BoxScope.() -> Unit){
    val c=MaterialTheme.colorScheme
    if(LocalJoinedCockpit.current){
        val shape=RoundedCornerShape(8.dp)
        // A single inexpensive cached finish keeps neighboring panels visually joined.
        // Never sample the map framebuffer or add a live blur/offscreen composition.
        val fill=remember(c){Brush.verticalGradient(listOf(lerp(c.surfaceContainer,c.primary,.045f),c.surfaceContainer))}
        val seam=remember(c){lerp(c.outlineVariant,c.surfaceContainer,.35f)}
        Box(modifier.background(fill,shape).border(0.5.dp,seam,shape)){
            CompositionLocalProvider(LocalContentColor provides c.onSurface){content()}
        }
        return
    }
    val shape=RoundedCornerShape(22.dp)
    // Static finish must not change when GPS/thermal policy changes animation budget.
    val level=2
    val fill=remember(c,level){Brush.verticalGradient(listOf(lerp(c.surface,c.primary,if(level>=2).10f else .035f),c.surface))}
    val rim=remember(c,level){Brush.verticalGradient(listOf(lerp(c.outlineVariant,c.primary,if(level>=2).38f else .12f),c.outlineVariant.copy(alpha=.36f)))}
    Box(modifier.clip(shape).background(fill).drawWithCache{
        val highlight=Brush.linearGradient(listOf(Color.White.copy(alpha=.12f),Color.Transparent,Color.Transparent,c.primary.copy(alpha=.09f)),start=Offset.Zero,end=Offset(size.width,size.height))
        val sheen=Brush.verticalGradient(listOf(Color.White.copy(alpha=.10f),Color.Transparent),endY=(size.height*.32f).coerceAtLeast(1f))
        val inset=2.dp.toPx()
        onDrawBehind{
            if(level>=2){
                drawRect(highlight)
                drawRect(sheen,size=Size(size.width,size.height*.32f))
                if(size.width>inset*2&&size.height>inset*2)drawRoundRect(color=Color.White.copy(alpha=.045f),topLeft=Offset(inset,inset),size=Size(size.width-inset*2,size.height-inset*2),cornerRadius=androidx.compose.ui.geometry.CornerRadius(20.dp.toPx()),style=Stroke(1.dp.toPx()))
            }
        }
    }.border(1.dp,rim,shape)){CompositionLocalProvider(LocalContentColor provides c.onSurface){content()}}
}
