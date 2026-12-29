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
internal const val LUMA_GLASS_FIELD_SHADER = """
uniform float2 viewport;
uniform float2 panelOrigin;
uniform float2 extent;
uniform float3 baseTone;
uniform float3 accent;
uniform float glow;
uniform float panelAmount; // 'refract' is a built-in AGSL function.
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
    float2 root = panelOrigin + p;
    float grain = (fract(sin(dot(floor(root),float2(12.9898,78.233)))*43758.5453)-0.5)*0.006;
    // Root has no lens: one ambient-field sample instead of panel sampling.
    if (panelAmount < 0.5) {
        return half4(half3(clamp(ambient(root)+grain,0.0,1.0)),1.0);
    }
    float2 q = p / extent * 2.0 - 1.0;
    float edge = smoothstep(0.55,1.05,max(abs(q.x),abs(q.y)));
    float span = min(extent.x,extent.y);
    float2 bend = q * span * (0.012 + edge*0.09);
    float2 v = root - bend;
    // Directional spectral separation from the owned ambient field; three
    // taps only, not a readback or a full-screen offscreen blur.
    float2 axis = q / max(length(q),0.001);
    float2 spread = axis * (2.0 + 5.0*edge);
    float3 redSide = ambient(v+spread);
    float3 center = ambient(v);
    float3 blueSide = ambient(v-spread);
    float3 lens = mix((redSide+center*2.0+blueSide)*0.25,
        float3(redSide.r,center.g,blueSide.b),edge*0.65);
    float top = (1.0-smoothstep(0.0,0.18,p.y/extent.y)) * (1.0-p.x/extent.x*0.55);
    float glint = top*0.080 + edge*0.018;
    float3 glass = mix(lens,baseTone+accent*0.12,0.32)+float3(glint);
    return half4(half3(clamp(glass+grain,0.0,1.0)),1.0);
}
"""
/** Each draw node owns its shader and uniforms. Repositioning/resizing
 * updates parameters rather than recompiling AGSL. A failed node stays static. */
@RequiresApi(33)
internal class GlassOpticsCache{
    private var shader:RuntimeShader?=null
    private var cachedBrush:ShaderBrush?=null
    private var failed=false
    fun brush(field:GlassField,origin:Offset,width:Float,height:Float,panel:Boolean):ShaderBrush?{
        if(failed)return null
        return runCatching{
            val effect=shader?:RuntimeShader(LUMA_GLASS_FIELD_SHADER).also{shader=it}
            effect.setFloatUniform("viewport",field.size.width.toFloat(),field.size.height.toFloat())
            effect.setFloatUniform("panelOrigin",origin.x-field.origin.x,origin.y-field.origin.y)
            effect.setFloatUniform("extent",width,height)
            effect.setFloatUniform("baseTone",field.base.red,field.base.green,field.base.blue)
            effect.setFloatUniform("accent",field.accent.red,field.accent.green,field.accent.blue)
            effect.setFloatUniform("glow",field.glow)
            effect.setFloatUniform("panelAmount",if(panel)1f else 0f)
            cachedBrush?:ShaderBrush(effect).also{cachedBrush=it}
        }.onFailure{failed=true;shader=null;cachedBrush=null}.getOrNull()
    }
}

@Composable internal fun glassQualityEnabled():Boolean =
    Build.VERSION.SDK_INT>=33 && LocalOpticalLevel.current>=2 &&
        LocalV4DecorativeMotion.current && LocalView.current.isHardwareAccelerated

@Composable internal fun Modifier.glassFieldOptics(field:GlassField?, panel:Boolean):Modifier {
    if(field==null||Build.VERSION.SDK_INT<33||!glassQualityEnabled())return this
    val cache=remember{GlassOpticsCache()}
    var origin by remember(field.origin){mutableStateOf(field.origin)}
    return this.onGloballyPositioned{origin=it.positionInRoot()}.drawWithCache{
        val brush=if(Build.VERSION.SDK_INT>=33&&glassFieldAllowed(size.width.toInt(),size.height.toInt(),panel))
            cache.brush(field,origin,size.width,size.height,panel) else null
        onDrawBehind{if(brush!=null)drawRect(brush)}
    }
}
