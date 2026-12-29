package com.lumaos.launcher.ui.design

import android.graphics.RuntimeShader
import android.os.Build
import androidx.annotation.RequiresApi
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ShaderBrush
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.unit.IntSize
import com.lumaos.launcher.core.glassFieldAllowed
import com.lumaos.launcher.ui.LocalOpticalLevel
import com.lumaos.launcher.ui.LocalV4DecorativeMotion

/** Both layers evaluate the same owned ambient field in root coordinates. No live map
 * readback, sibling capture or animation loop. Actual artwork retains its separate RenderEffect. */
@Immutable internal data class GlassField(val origin:Offset,val size:IntSize,val base:Color,val accent:Color,val glow:Float)
internal val LocalGlassField=staticCompositionLocalOf<GlassField?>{null}
private const val FIELD = """
uniform float2 viewport;
uniform float2 panelOrigin;
uniform float2 extent;
uniform float3 baseTone;
uniform float3 accent;
uniform float glow;
uniform float refract;
float3 ambient(float2 p) {
    float2 uv = p / viewport;
    float2 a = uv - float2(0.16, 0.16);
    float2 b = uv - float2(0.84, 0.86);
    float ca = exp(-dot(a,a)*5.5);
    float cb = exp(-dot(b,b)*9.0);
    float3 secondary = mix(accent, accent.brg, 0.40);
    return baseTone + (accent*ca*0.22 + secondary*cb*0.16)*glow;
}
half4 main(float2 p) {
    float2 q = p / extent * 2.0 - 1.0;
    float edge = smoothstep(0.58,1.12,max(abs(q.x),abs(q.y)));
    float span = min(extent.x,extent.y);
    float2 root = panelOrigin + p;
    float2 bend = q * span * (0.015 + edge*0.065) * refract;
    float2 v = root - bend;
    float3 base = ambient(root);
    float radius = 5.0 * refract;
    float3 lens = (ambient(v)*2.0 + ambient(v+float2(radius,0.0)) +
        ambient(v-float2(radius,0.0)) + ambient(v+float2(0.0,radius)) +
        ambient(v-float2(0.0,radius)))/6.0;
    float top = (1.0-smoothstep(0.0,0.18,p.y/extent.y)) * (1.0-p.x/extent.x*0.55);
    float glint = (top*0.080 + edge*0.018)*refract;
    float grain = (fract(sin(dot(floor(root),float2(12.9898,78.233)))*43758.5453)-0.5)*0.006;
    float3 glass = mix(lens,baseTone+accent*0.10,0.46)+float3(glint);
    return half4(half3(clamp(mix(base,glass,refract)+grain,0.0,1.0)),1.0);
}
"""
@RequiresApi(33)
private fun opticsBrush(field:GlassField, origin:Offset, width:Float,height:Float,panel:Boolean):ShaderBrush?=runCatching{
    val shader=RuntimeShader(FIELD)
    shader.setFloatUniform("viewport",field.size.width.toFloat(),field.size.height.toFloat())
    shader.setFloatUniform("panelOrigin",origin.x-field.origin.x,origin.y-field.origin.y)
    shader.setFloatUniform("extent",width,height)
    shader.setFloatUniform("baseTone",field.base.red,field.base.green,field.base.blue)
    shader.setFloatUniform("accent",field.accent.red,field.accent.green,field.accent.blue)
    shader.setFloatUniform("glow",field.glow)
    shader.setFloatUniform("refract",if(panel)1f else 0f)
    ShaderBrush(shader)
}.getOrNull()

@Composable internal fun glassQualityEnabled():Boolean =
    Build.VERSION.SDK_INT>=33 && LocalOpticalLevel.current>=2 &&
        LocalV4DecorativeMotion.current && LocalView.current.isHardwareAccelerated

@Composable internal fun Modifier.glassFieldOptics(field:GlassField?, panel:Boolean):Modifier {
    if(field==null||!glassQualityEnabled())return this
    var origin by remember{mutableStateOf(field.origin)}
    return this.onGloballyPositioned{origin=it.positionInRoot()}.drawWithCache{
        val brush=if(Build.VERSION.SDK_INT>=33&&glassFieldAllowed(size.width.toInt(),size.height.toInt(),panel))
            opticsBrush(field,origin,size.width,size.height,panel) else null
        onDrawBehind{if(brush!=null)drawRect(brush)}
    }
}
