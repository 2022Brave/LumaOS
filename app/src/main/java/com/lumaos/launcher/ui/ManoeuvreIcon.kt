package com.lumaos.launcher.ui
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.size
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.dp
import com.lumaos.launcher.core.ManoeuvreGlyph

@Composable internal fun ManoeuvreIcon(kind:ManoeuvreGlyph){
    val accent=MaterialTheme.colorScheme.primary
    val dark=LocalLumaDark.current
    Canvas(Modifier.size(40.dp)){
        val w=size.width;val h=size.height
        val halo=accent.copy(alpha=if(dark).20f else .14f)
        val fg=4.dp.toPx()
        val bg=7.5.dp.toPx()
        fun path(vararg p:Float){
            val line=Path().apply{moveTo(p[0]*w,p[1]*h);for(i in 2 until p.size step 2)lineTo(p[i]*w,p[i+1]*h)}
            drawPath(line,halo,style=Stroke(bg,cap=StrokeCap.Round,join=StrokeJoin.Round))
            drawPath(line,accent,style=Stroke(fg,cap=StrokeCap.Round,join=StrokeJoin.Round))
        }
        when(kind){
            ManoeuvreGlyph.LEFT->{path(.66f,.88f,.66f,.36f,.18f,.36f);path(.38f,.15f,.18f,.36f,.38f,.57f)}
            ManoeuvreGlyph.RIGHT->{path(.34f,.88f,.34f,.36f,.82f,.36f);path(.62f,.15f,.82f,.36f,.62f,.57f)}
            ManoeuvreGlyph.SLIGHT_LEFT->{path(.63f,.88f,.63f,.56f,.20f,.16f);path(.20f,.44f,.20f,.16f,.47f,.16f)}
            ManoeuvreGlyph.SLIGHT_RIGHT->{path(.37f,.88f,.37f,.56f,.80f,.16f);path(.53f,.16f,.80f,.16f,.80f,.44f)}
            ManoeuvreGlyph.SHARP_LEFT->{path(.70f,.90f,.70f,.21f,.19f,.68f);path(.19f,.40f,.19f,.68f,.47f,.68f)}
            ManoeuvreGlyph.SHARP_RIGHT->{path(.30f,.90f,.30f,.21f,.81f,.68f);path(.53f,.68f,.81f,.68f,.81f,.40f)}
            ManoeuvreGlyph.STRAIGHT->{path(.5f,.88f,.5f,.15f);path(.27f,.38f,.5f,.15f,.73f,.38f)}
            ManoeuvreGlyph.UTURN->{path(.75f,.86f,.75f,.30f,.63f,.16f,.37f,.16f,.25f,.30f,.25f,.77f);path(.09f,.58f,.25f,.77f,.41f,.58f)}
            ManoeuvreGlyph.ROUNDABOUT->{
                drawCircle(halo,w*.28f,style=Stroke(bg))
                drawCircle(accent,w*.28f,style=Stroke(fg))
                path(.5f,.78f,.5f,.93f)
                path(.71f,.16f,.85f,.32f,.64f,.36f)
            }
            ManoeuvreGlyph.ARRIVAL->{
                path(.26f,.90f,.26f,.13f)
                val flag=Path().apply{moveTo(.28f*w,.14f*h);lineTo(.82f*w,.14f*h);lineTo(.66f*w,.35f*h);lineTo(.82f*w,.55f*h);lineTo(.28f*w,.55f*h);close()}
                drawPath(flag,accent)
            }
            ManoeuvreGlyph.UNKNOWN->Unit
        }
    }
}
