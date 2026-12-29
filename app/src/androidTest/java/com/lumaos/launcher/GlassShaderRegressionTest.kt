package com.lumaos.launcher

import android.graphics.RuntimeShader
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.filters.SdkSuppress
import com.lumaos.launcher.ui.design.LUMA_GLASS_FIELD_SHADER
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
@SdkSuppress(minSdkVersion = 33)
class GlassShaderRegressionTest {
    @Test fun ambientAndPanelShaderCompileAndAcceptUniforms(){
        for(panel in listOf(0f,1f)){
            val shader=RuntimeShader(LUMA_GLASS_FIELD_SHADER)
            shader.setFloatUniform("viewport",1280f,800f)
            shader.setFloatUniform("panelOrigin",24f,32f)
            shader.setFloatUniform("extent",640f,360f)
            shader.setFloatUniform("baseTone",0.01f,0.02f,0.05f)
            shader.setFloatUniform("accent",0.2f,0.7f,1f)
            shader.setFloatUniform("glow",0.8f)
            shader.setFloatUniform("panelAmount",panel)
        }
    }
}
