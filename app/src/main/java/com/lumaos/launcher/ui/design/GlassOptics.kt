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
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.Outline
import androidx.compose.ui.draw.CacheDrawScope
import androidx.compose.ui.unit.dp
import com.lumaos.launcher.core.GlassEdgeGeometry
import com.lumaos.launcher.core.glassEdgeGeometry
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
/** Only an app-owned dark/light stage may reveal its background. */
internal val LocalOwnedGlassBackdrop=staticCompositionLocalOf{false}
/** Derive a uniform circular radius from the same clipped Compose shape, in pixels.
 * Unsupported asymmetric outlines intentionally use the static material. */
internal fun CacheDrawScope.opticalEdge(shape:Shape?):GlassEdgeGeometry? {
    val radius=if(shape==null)0f else when(val outline=shape.createOutline(size,layoutDirection,this)){
        is Outline.Rectangle->0f
        is Outline.Rounded->{
            val r=outline.roundRect
            val first=r.topLeftCornerRadius
            if(first.x!=first.y||first!=r.topRightCornerRadius||first!=r.bottomLeftCornerRadius||first!=r.bottomRightCornerRadius)return null
            first.x
        }
        else->return null
    }
    return glassEdgeGeometry(size.width,size.height,radius,24.dp.toPx())
}

internal const val GLASS_EDGE_PROFILE = """
uniform float cornerRadius;
uniform float edgeBand;
// Rounded rectangle in physical pixels: aspect ratio does not stretch the lens.
float3 edgeProfile(float2 p,float2 extent) {
    float2 q = p - extent * 0.5;
    float2 d = abs(q) - extent * 0.5 + cornerRadius;
    float2 outside = max(d,float2(0.0));
    float len = length(outside);
    float sd = len + min(max(d.x,d.y),0.0) - cornerRadius;
    float2 normal = len>0.001 ? sign(q)*outside/len :
        (d.x>d.y ? float2(sign(q.x),0.0) : float2(0.0,sign(q.y)));
    return float3(normal,smoothstep(-max(edgeBand,0.001),0.0,sd));
}
"""
internal const val LUMA_GLASS_FIELD_SHADER = """
uniform float2 viewport;
uniform float2 panelOrigin;
uniform float2 extent;
uniform float3 baseTone;
uniform float3 accent;
uniform float glow;
uniform float panelAmount; // 'refract' is a built-in AGSL function.
""" + GLASS_EDGE_PROFILE + """
float3 ambient(float2 p) {
    float2 uv = p / viewport;
    float2 a = uv - float2(0.16, 0.16);
    float2 b = uv - float2(0.84, 0.86);
    float ca = exp(-dot(a,a)*5.5);
    float cb = exp(-dot(b,b)*9.0);
    float3 secondary = mix(accent, accent.brg, 0.40);
    return baseTone + (accent*ca*0.10 + secondary*cb*0.055)*glow;
}
half4 main(float2 p) {
    float2 root = panelOrigin + p;
    float grain = (fract(sin(dot(floor(root),float2(12.9898,78.233)))*43758.5453)-0.5)*0.006;
    // Root has no lens: one ambient-field sample instead of panel sampling.
    if (panelAmount < 0.5) {
        return half4(half3(clamp(ambient(root)+grain,0.0,1.0)),1.0);
    }
    float3 profile = edgeProfile(p,extent);
    float2 axis = profile.xy;
    float edge = profile.z;
    float2 v = root - axis * edgeBand * 0.66 * edge * edge;
    float2 spread = axis * min(3.0,edgeBand*0.12) * edge;
    float3 redSide = ambient(v+spread);
    float3 center = ambient(v);
    float3 blueSide = ambient(v-spread);
    float3 lens = mix((redSide+center*2.0+blueSide)*0.25,
        float3(redSide.r,center.g,blueSide.b),edge*0.45);
    float light = max(0.0,dot(axis,float2(-0.40,-0.85)));
    float glint = pow(edge,4.0)*(0.025 + light*0.15);
    float3 glass = mix(lens,baseTone,0.12)+float3(glint - edge*edge*0.012);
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
    fun brush(field:GlassField,origin:Offset,width:Float,height:Float,panel:Boolean,edge:GlassEdgeGeometry):ShaderBrush?{
        if(failed||field.size.width<=0||field.size.height<=0||!origin.x.isFinite()||!origin.y.isFinite()||!field.origin.x.isFinite()||!field.origin.y.isFinite())return null
        return runCatching{
            val effect=shader?:RuntimeShader(LUMA_GLASS_FIELD_SHADER).also{shader=it}
            effect.setFloatUniform("viewport",field.size.width.toFloat(),field.size.height.toFloat())
            effect.setFloatUniform("panelOrigin",origin.x-field.origin.x,origin.y-field.origin.y)
            effect.setFloatUniform("extent",width,height)
            effect.setFloatUniform("cornerRadius",edge.radius)
            effect.setFloatUniform("edgeBand",edge.band)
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

@Composable internal fun Modifier.glassFieldOptics(field:GlassField?, panel:Boolean,shape:Shape?=null):Modifier {
    if(field==null||Build.VERSION.SDK_INT<33||!glassQualityEnabled())return this
    val cache=remember{GlassOpticsCache()}
    var origin by remember(field.origin){mutableStateOf(field.origin)}
    return this.onGloballyPositioned{origin=it.positionInRoot()}.drawWithCache{
        val edge=opticalEdge(shape)
        val brush=if(Build.VERSION.SDK_INT>=33&&edge!=null&&glassFieldAllowed(size.width.toInt(),size.height.toInt(),panel))
            cache.brush(field,origin,size.width,size.height,panel,edge) else null
        onDrawBehind{if(brush!=null)drawRect(brush)}
    }
}
