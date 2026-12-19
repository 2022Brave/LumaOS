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
    Canvas(Modifier.size(40.dp)){
        val w=size.width;val h=size.height
        fun path(vararg p:Float){val line=Path().apply{moveTo(p[0]*w,p[1]*h);for(i in 2 until p.size step 2)lineTo(p[i]*w,p[i+1]*h)}
            drawPath(line,accent,style=Stroke(3.dp.toPx(),cap=StrokeCap.Round,join=StrokeJoin.Round))}
        when(kind){
            ManoeuvreGlyph.LEFT->{path(.66f,.88f,.66f,.35f,.17f,.35f);path(.37f,.14f,.17f,.35f,.37f,.56f)}
            ManoeuvreGlyph.RIGHT->{path(.34f,.88f,.34f,.35f,.83f,.35f);path(.63f,.14f,.83f,.35f,.63f,.56f)}
            ManoeuvreGlyph.SLIGHT_LEFT->{path(.62f,.88f,.62f,.57f,.18f,.16f);path(.18f,.43f,.18f,.16f,.45f,.16f)}
            ManoeuvreGlyph.SLIGHT_RIGHT->{path(.38f,.88f,.38f,.57f,.82f,.16f);path(.55f,.16f,.82f,.16f,.82f,.43f)}
            ManoeuvreGlyph.SHARP_LEFT->{path(.70f,.90f,.70f,.20f,.18f,.68f);path(.18f,.40f,.18f,.68f,.46f,.68f)}
            ManoeuvreGlyph.SHARP_RIGHT->{path(.30f,.90f,.30f,.20f,.82f,.68f);path(.54f,.68f,.82f,.68f,.82f,.40f)}
            ManoeuvreGlyph.STRAIGHT->{path(.5f,.88f,.5f,.14f);path(.28f,.36f,.5f,.14f,.72f,.36f)}
            ManoeuvreGlyph.UTURN->{path(.76f,.85f,.76f,.30f,.64f,.15f,.36f,.15f,.24f,.30f,.24f,.78f);path(.07f,.59f,.24f,.78f,.41f,.59f)}
            ManoeuvreGlyph.ROUNDABOUT->{drawCircle(accent,w*.30f,style=Stroke(3.dp.toPx()));path(.5f,.80f,.5f,.94f);path(.72f,.15f,.84f,.33f,.62f,.35f)}
            ManoeuvreGlyph.ARRIVAL->{path(.25f,.9f,.25f,.12f,.8f,.12f,.64f,.36f,.8f,.56f,.25f,.56f)}
            ManoeuvreGlyph.UNKNOWN->Unit
        }
    }
}
