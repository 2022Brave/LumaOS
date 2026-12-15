package com.lumaos.launcher.ui
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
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
    val top=lerp(c.surface,c.primary,0.065f)
    val edge=lerp(c.outlineVariant,c.primary,0.23f)
    Box(modifier.clip(shape).background(Brush.verticalGradient(listOf(top,c.surface))).border(1.dp,Brush.verticalGradient(listOf(edge,c.outlineVariant.copy(alpha=.40f))),shape),content=content)
}
