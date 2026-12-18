package com.lumaos.launcher.ui

import android.graphics.RuntimeShader
import android.os.Build
import androidx.annotation.RequiresApi
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.RenderEffect
import androidx.compose.ui.graphics.asComposeRenderEffect
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.unit.IntSize
import com.lumaos.launcher.core.artworkRefractionAllowed

// The source is the actual artwork layer, never the map, text or playback controls.
private const val LENS = """
uniform shader artwork;
uniform float2 extent;
half4 main(float2 p) {
    float2 uv = p / extent;
    float2 q = uv - float2(0.5);
    float edge = max(abs(q.x), abs(q.y));
    float rim = smoothstep(0.30, 0.50, edge);
    float span = min(extent.x, extent.y);
    float2 shift = q * rim * 0.052 * span;
    float2 low = float2(0.5);
    float2 high = extent - low;
    float2 sampleAt = clamp(p - shift, low, high);
    half4 base = artwork.eval(sampleAt);
    // A restrained chromatic rim, only on the real artwork pixels.
    float2 split = q * rim * min(1.6, span * 0.003);
    half4 red = artwork.eval(clamp(sampleAt - split, low, high));
    half4 blue = artwork.eval(clamp(sampleAt + split, low, high));
    half3 rgb = half3(min(red.r, base.a), base.g, min(blue.b, base.a));
    return half4(mix(base.rgb, rgb, half(rim * 0.5)), base.a);
}
"""

@RequiresApi(33)
private fun createLens(width:Int,height:Int):RenderEffect?=runCatching{
    val shader=RuntimeShader(LENS)
    shader.setFloatUniform("extent",width.toFloat(),height.toFloat())
    android.graphics.RenderEffect.createRuntimeShaderEffect(shader,"artwork").asComposeRenderEffect()
}.getOrNull()

@Composable internal fun Modifier.artworkRefraction(glassMusic:Boolean=false):Modifier{
    val level=LocalMotionBudget.current.level
    val view=LocalView.current
    var dimensions by remember{mutableStateOf(IntSize.Zero)}
    val enabled=(glassMusic||LocalExperimentalMapEffects.current)&&artworkRefractionAllowed(Build.VERSION.SDK_INT,level,dimensions.width,dimensions.height,view.isHardwareAccelerated)
    val effect=remember(enabled,dimensions){
        if(enabled&&Build.VERSION.SDK_INT>=33)createLens(dimensions.width,dimensions.height) else null
    }
    return this.onSizeChanged{dimensions=it}.then(if(effect!=null)Modifier.graphicsLayer{renderEffect=effect;clip=true} else Modifier)
}
