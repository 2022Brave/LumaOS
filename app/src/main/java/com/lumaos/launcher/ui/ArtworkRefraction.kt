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

// Optical quality is independent of decorative transition caps. Lite always receives level zero.
val LocalOpticalLevel=staticCompositionLocalOf{-1}
val LocalWaterDropMapOptics=staticCompositionLocalOf{false}
val LocalMapOpticalPixels=staticCompositionLocalOf{1_500_000L}

// Sample the actual image layer, never text or touch targets. A settled free-map
// snapshot may also be supplied, but never a live driving framebuffer.
private const val LENS = """
uniform shader artwork;
uniform float2 extent;
half4 main(float2 p) {
    float2 uv = p / extent;
    float2 q = uv - float2(0.5);
    float span = min(extent.x, extent.y);
    float2 centered = q * 2.0;
    float edge = length(centered);
    float rim = smoothstep(0.55, 1.25, edge);
    float belly = (1.0 - smoothstep(0.12, 1.20, edge)) * 0.022;
    // Gentle center magnification; stronger bending at the curved perimeter.
    float2 shift = q * span * (belly + rim * 0.065);
    float2 low = float2(0.5);
    float2 high = extent - low;
    float2 sampleAt = clamp(p - shift, low, high);
    half4 base = artwork.eval(sampleAt);
    float2 split = q * rim * min(2.4, span * 0.004);
    half4 red = artwork.eval(clamp(sampleAt - split, low, high));
    half4 blue = artwork.eval(clamp(sampleAt + split, low, high));
    half3 rgb = mix(base.rgb, half3(min(red.r, base.a), base.g, min(blue.b, base.a)), half(rim * 0.62));
    float top = (1.0 - smoothstep(0.0, 0.20, uv.y)) * (0.5 + 0.5 * (1.0 - uv.x));
    float caustic = smoothstep(0.72, 1.05, edge) * smoothstep(0.60, 1.0, uv.y) * 0.045;
    half gleam = half(top * 0.09 + caustic);
    return half4(min(half3(base.a), rgb + half3(gleam) * base.a), base.a);
}
"""

@RequiresApi(33)
private fun createLens(width:Int,height:Int):RenderEffect?=runCatching{
    val shader=RuntimeShader(LENS)
    shader.setFloatUniform("extent",width.toFloat(),height.toFloat())
    android.graphics.RenderEffect.createRuntimeShaderEffect(shader,"artwork").asComposeRenderEffect()
}.getOrNull()

@Composable internal fun Modifier.artworkRefraction(glassMusic:Boolean=false):Modifier{
    val optical=LocalOpticalLevel.current
    val level=if(optical>=0)optical else LocalMotionBudget.current.level
    val view=LocalView.current
    var dimensions by remember{mutableStateOf(IntSize.Zero)}
    val enabled=(glassMusic||LocalWaterDropMapOptics.current)&&artworkRefractionAllowed(Build.VERSION.SDK_INT,level,dimensions.width,dimensions.height,view.isHardwareAccelerated)
    val effect=remember(enabled,dimensions){
        if(enabled&&Build.VERSION.SDK_INT>=33)createLens(dimensions.width,dimensions.height) else null
    }
    return this.onSizeChanged{dimensions=it}.then(if(effect!=null)Modifier.graphicsLayer{renderEffect=effect;clip=true} else Modifier)
}
