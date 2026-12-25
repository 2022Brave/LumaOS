package com.lumaos.launcher
import android.content.pm.ActivityInfo
import android.os.Build
import android.os.Bundle
import android.util.Base64
import androidx.test.core.app.ActivityScenario
import androidx.test.platform.app.InstrumentationRegistry
import org.junit.Test
import java.io.ByteArrayOutputStream

class AVisualFixtureTest {
    @Test fun compareIdleCockpit(){
        if(Build.VERSION.SDK_INT!=28 || Build.HARDWARE !in setOf("ranchu","goldfish")) return
        val inst=InstrumentationRegistry.getInstrumentation()
        val ctx=inst.targetContext
        ctx.getSharedPreferences("luma_ui",0).edit().putBoolean("startup_animation",false)
            .putBoolean("immersive_restored_208",true).putBoolean("auto_immersive",false)
            .putString("theme_mode","DARK").putInt("palette",0).commit()
        ctx.getSharedPreferences("luma_cockpit",0).edit().putString("dock","RIGHT")
            .putString("family","SIGNATURE").putString("layout","SPLIT").commit()
        ActivityScenario.launch(MainActivity::class.java).use { scenario ->
            for (orientation in listOf(ActivityInfo.SCREEN_ORIENTATION_LANDSCAPE,ActivityInfo.SCREEN_ORIENTATION_PORTRAIT)){
                scenario.onActivity { it.requestedOrientation=orientation }
                Thread.sleep(4500)
                inst.waitForIdleSync()
                scenario.onActivity { check(it.hasWindowFocus()) }
                val bitmap=checkNotNull(inst.uiAutomation.takeScreenshot())
                val output=ByteArrayOutputStream()
                bitmap.compress(android.graphics.Bitmap.CompressFormat.JPEG,90,output)
                bitmap.recycle()
                Base64.encodeToString(output.toByteArray(),Base64.NO_WRAP).chunked(2500).forEachIndexed { i,chunk ->
                    inst.sendStatus(2,Bundle().apply { putString("idleFrame","$orientation-$i-$chunk") })
                }
            }
        }
    }
}
