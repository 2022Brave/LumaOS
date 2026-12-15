package com.lumaos.launcher.ui
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.unit.dp

/** Cached-by-composition tonal treatment, no blur or framebuffer sampling. */
@Composable
fun SignatureSurface(modifier:Modifier=Modifier,content: @Composable BoxScope.() -> Unit){
    val c=MaterialTheme.colorScheme
    val shape=RoundedCornerShape(22.dp)
    val level=LocalMotionBudget.current.level
    val fill=remember(c,level){Brush.verticalGradient(listOf(lerp(c.surface,c.primary,if(level>=2).10f else .035f),c.surface))}
    val rim=remember(c,level){Brush.verticalGradient(listOf(lerp(c.outlineVariant,c.primary,if(level>=2).38f else .12f),c.outlineVariant.copy(alpha=.36f)))}
    Box(modifier.clip(shape).background(fill).border(1.dp,rim,shape),content=content)
}
