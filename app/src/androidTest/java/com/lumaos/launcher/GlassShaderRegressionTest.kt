package com.lumaos.launcher

import android.graphics.RuntimeShader
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.IntSize
import com.lumaos.launcher.ui.design.GlassField
import com.lumaos.launcher.ui.design.GlassOpticsCache
import org.junit.Assert.*
import com.lumaos.launcher.core.GlassEdgeGeometry
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.filters.SdkSuppress
import com.lumaos.launcher.ui.design.LUMA_GLASS_FIELD_SHADER
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
@SdkSuppress(minSdkVersion = 33)
class GlassShaderRegressionTest {
    @Test fun eachSurfaceOwnsAndReusesItsShaderBrush(){
        val field=GlassField(Offset.Zero,IntSize(1280,800),Color.Black,Color.Cyan,.8f)
        val cache=GlassOpticsCache()
        val brush=cache.brush(field,Offset.Zero,640f,360f,true,GlassEdgeGeometry(28f,24f))
        assertNotNull(brush)
        assertSame(brush,cache.brush(field,Offset(32f,16f),720f,360f,true,GlassEdgeGeometry(32f,24f)))
        val other=GlassOpticsCache().brush(field,Offset.Zero,640f,360f,true,GlassEdgeGeometry(28f,24f))
        assertNotNull(other)
        assertNotSame(brush,other)
    }
    @Test fun ownedArtworkShaderCompilesAndAcceptsRealBitmapInput(){
        val bitmap=android.graphics.Bitmap.createBitmap(12,8,android.graphics.Bitmap.Config.ARGB_8888)
        try{
            val shader=RuntimeShader(com.lumaos.launcher.ui.design.ARTWORK_PANEL_LENS)
            shader.setInputShader("image",android.graphics.BitmapShader(bitmap,android.graphics.Shader.TileMode.CLAMP,android.graphics.Shader.TileMode.CLAMP))
            shader.setFloatUniform("viewport",1280f,800f)
            shader.setFloatUniform("panelOffset",800f,80f)
            shader.setFloatUniform("cornerRadius",28f)
            shader.setFloatUniform("edgeBand",24f)
            shader.setFloatUniform("extent",420f,640f)
            shader.setFloatUniform("bitmapExtent",12f,8f)
            shader.setFloatUniform("baseTone",0.02f,0.02f,0.02f)
            assertNotNull(shader)
        }finally{bitmap.recycle()}
    }
    @Test fun ambientAndPanelShaderCompileAndAcceptUniforms(){
        for(panel in listOf(0f,1f)){
            val shader=RuntimeShader(LUMA_GLASS_FIELD_SHADER)
            shader.setFloatUniform("viewport",1280f,800f)
            shader.setFloatUniform("panelOrigin",24f,32f)
            shader.setFloatUniform("cornerRadius",28f)
            shader.setFloatUniform("edgeBand",24f)
            shader.setFloatUniform("extent",640f,360f)
            shader.setFloatUniform("baseTone",0.01f,0.02f,0.05f)
            shader.setFloatUniform("accent",0.2f,0.7f,1f)
            shader.setFloatUniform("glow",0.8f)
            shader.setFloatUniform("panelAmount",panel)
        }
    }
}
