package com.lumaos.launcher.ui.design

import android.graphics.Bitmap
import android.graphics.BitmapShader
import android.graphics.RuntimeShader
import android.graphics.Shader
import android.os.Build
import androidx.annotation.RequiresApi
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ShaderBrush
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.unit.IntSize
import com.lumaos.launcher.core.glassFieldAllowed
import com.lumaos.launcher.ui.LocalLumaDark

/** Optical input is owned album art only. The media stage draws the same bitmap
 * with ContentScale.Crop; the lens maps panel pixels back to that source.
 * No capture of Maps, text, other apps, private screens, or the framebuffer. */
internal data class OwnedArtworkField(val artwork:Bitmap,val origin:Offset,val size:IntSize)
internal val LocalOwnedArtwork=staticCompositionLocalOf<OwnedArtworkField?>{null}

@Composable internal fun ArtworkGlassStage(artwork:Bitmap?,modifier:Modifier,content:@Composable BoxScope.()->Unit){
    val enabled=artwork!=null&&!artwork.isRecycled&&artwork.width>0&&artwork.height>0&&LocalLumaDark.current&&glassQualityEnabled()
    var origin by remember{mutableStateOf(Offset.Zero)}
    var size by remember{mutableStateOf(IntSize.Zero)}
    val field=if(enabled&&artwork!=null&&size.width>0&&size.height>0)OwnedArtworkField(artwork,origin,size)else null
    Box(modifier.then(if(enabled)Modifier.onGloballyPositioned{origin=it.positionInRoot();size=it.size}else Modifier)){
        CompositionLocalProvider(LocalOwnedArtwork provides field){content()}
    }
}

internal const val ARTWORK_PANEL_LENS = """
uniform shader image;
uniform float2 viewport;
uniform float2 panelOffset;
uniform float2 extent;
uniform float2 bitmapExtent;
uniform float3 baseTone;
half4 main(float2 p) {
    float scale = max(viewport.x / bitmapExtent.x, viewport.y / bitmapExtent.y);
    float2 crop = (viewport - bitmapExtent * scale) * 0.5;
    // Rounded lens profile: bend mainly along the edge normal, not the whole image.
    float2 halfSize = extent * 0.5;
    float span = min(extent.x,extent.y);
    float radius = span * 0.28;
    float2 q = p - halfSize;
    float2 d = abs(q) - halfSize + radius;
    float2 outside = max(d,float2(0.0));
    float sd = length(outside) + min(max(d.x,d.y),0.0) - radius;
    float edge = smoothstep(-span*0.19,0.0,sd);
    float2 normal = length(outside)>0.001 ? sign(q)*outside/length(outside) :
        (d.x>d.y ? float2(sign(q.x),0.0) : float2(0.0,sign(q.y)));
    float2 ripple = normal*span*0.085*edge*edge;
    float2 uv = (panelOffset + p - ripple - crop) / scale;
    float2 lo = float2(0.5);
    float2 hi = bitmapExtent - lo;
    float2 dispersion = normal * edge * min(2.0,span*0.025) / scale;
    half4 center = image.eval(clamp(uv,lo,hi));
    half4 first = image.eval(clamp(uv+dispersion,lo,hi));
    half4 last = image.eval(clamp(uv-dispersion,lo,hi));
    half3 sampled = mix(center.rgb,half3(first.r,center.g,last.b),half(edge*0.45));
    // Dark stabilizing tint keeps the transport labels readable over bright art.
    half3 lens = mix(sampled,half3(baseTone),half(0.72));
    float gleam = edge*(0.018+max(0.0,dot(normal,float2(-0.35,-0.80)))*0.075);
    return half4(min(lens+half3(half(gleam)),half3(1.0)),1.0);
}
"""

@RequiresApi(33)
private class ArtworkPanelCache(private val bitmap:Bitmap){
    private var shader:RuntimeShader?=null
    private var brush:ShaderBrush?=null
    private var failed=false
    fun brush(field:OwnedArtworkField,origin:Offset,width:Float,height:Float,base:Color):ShaderBrush?{
        if(failed)return null
        return runCatching{
            val lens=shader?:RuntimeShader(ARTWORK_PANEL_LENS).also{
                it.setInputShader("image",BitmapShader(bitmap,Shader.TileMode.CLAMP,Shader.TileMode.CLAMP))
                shader=it
            }
            lens.setFloatUniform("viewport",field.size.width.toFloat(),field.size.height.toFloat())
            lens.setFloatUniform("panelOffset",origin.x-field.origin.x,origin.y-field.origin.y)
            lens.setFloatUniform("extent",width,height)
            lens.setFloatUniform("bitmapExtent",bitmap.width.toFloat(),bitmap.height.toFloat())
            lens.setFloatUniform("baseTone",base.red,base.green,base.blue)
            brush?:ShaderBrush(lens).also{brush=it}
        }.onFailure{failed=true;shader=null;brush=null}.getOrNull()
    }
}

@Composable internal fun Modifier.ownedArtworkOptics(field:OwnedArtworkField,base:Color):Modifier{
    if(Build.VERSION.SDK_INT<33||!glassQualityEnabled())return this
    val cache=remember(field.artwork){ArtworkPanelCache(field.artwork)}
    var origin by remember{mutableStateOf(field.origin)}
    return this.onGloballyPositioned{origin=it.positionInRoot()}.drawWithCache{
        val lens=if(glassFieldAllowed(size.width.toInt(),size.height.toInt(),true))
            cache.brush(field,origin,size.width,size.height,base)else null
        onDrawBehind{if(lens!=null)drawRect(lens)}
    }
}
