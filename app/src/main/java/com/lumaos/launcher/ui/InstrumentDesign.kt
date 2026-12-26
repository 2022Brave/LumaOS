package com.lumaos.launcher.ui

import androidx.compose.foundation.shape.CutCornerShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.unit.dp

/** Native design tokens shared by the launcher tiles, app drawer, settings and map controls.
 * The retro finish is static: no CRT shader, animated noise, or bitmap overlays. */
internal data class InstrumentTone(val fill:Color,val ink:Color,val glyph:Color,val edge:Color)
internal fun instrumentShape(index:Int,retro:Boolean):Shape=if(retro){
    CutCornerShape(topStart=4.dp,topEnd=14.dp,bottomEnd=4.dp,bottomStart=14.dp)
}else when(index%3){
    0->RoundedCornerShape(topStart=32.dp,topEnd=16.dp,bottomEnd=32.dp,bottomStart=16.dp)
    1->RoundedCornerShape(28.dp)
    else->RoundedCornerShape(topStart=16.dp,topEnd=32.dp,bottomEnd=16.dp,bottomStart=32.dp)
}
@Composable internal fun instrumentTone(index:Int,retro:Boolean=LocalRetro.current):InstrumentTone{
    val c=MaterialTheme.colorScheme
    val monochrome=LocalMonochrome.current
    if(retro){
        return InstrumentTone(c.surfaceContainerLow,c.onSurface,c.primary,c.primary.copy(alpha=.72f))
    }
    // A related tonal family, not an imported theme or hard-coded OEM UI. On every fill
    // choose the higher-contrast white/black foreground, including daylight palettes.
    val hues=listOf(c.primary,Color(0xffedc18f),Color(0xff9cbde5),Color(0xffb4cba5),Color(0xffc8b5df),Color(0xffa8c9c4))
    val seed=if(monochrome)c.primary else lerp(hues[index%hues.size],c.primary,.24f)
    val fill=if(LocalLumaDark.current)lerp(seed,Color.White,.14f+if(monochrome)(index%3)*.12f else 0f) else lerp(seed,Color.White,.70f)
    val ink=if(fill.luminance()>.179f)Color(0xff000000) else Color.White
    return InstrumentTone(fill,ink,ink,ink.copy(alpha=.16f))
}

