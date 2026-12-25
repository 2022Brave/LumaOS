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
                Thread.sleep(3000)
                scenario.onActivity { a ->
                    val w=a.window
                    w.addFlags(android.view.WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS)
                    if(orientation==ActivityInfo.SCREEN_ORIENTATION_LANDSCAPE)w.setLayout(1280,800)
                    else w.setLayout(800,1280)
                    val m=a.resources.displayMetrics
                    inst.sendStatus(2,Bundle().apply { putString("viewport","dpi="+m.densityDpi) })
                }
                Thread.sleep(6000)
                inst.waitForIdleSync()
                scenario.onActivity { check(it.hasWindowFocus()) }
                fun capture(label:Int){
                val latch=java.util.concurrent.CountDownLatch(1)
                lateinit var bitmap:android.graphics.Bitmap
                var result=-1
                scenario.onActivity { activity ->
                    val v=activity.window.decorView
                    bitmap=android.graphics.Bitmap.createBitmap(v.width,v.height,android.graphics.Bitmap.Config.ARGB_8888)
                    android.view.PixelCopy.request(activity.window,bitmap,{code->result=code;latch.countDown()},android.os.Handler(android.os.Looper.getMainLooper()))
                }
                check(latch.await(8,java.util.concurrent.TimeUnit.SECONDS)&&result==android.view.PixelCopy.SUCCESS)
                val output=ByteArrayOutputStream()
                bitmap.compress(android.graphics.Bitmap.CompressFormat.JPEG,90,output)
                bitmap.recycle()
                Base64.encodeToString(output.toByteArray(),Base64.NO_WRAP).chunked(2500).forEachIndexed { i,chunk ->
                    inst.sendStatus(2,Bundle().apply { putString("idleFrame","$label-$i-$chunk") })
                }
                }
                capture(orientation)
                try{
                    scenario.onActivity {
                        GuidanceBus.prefer(null)
                        GuidanceBus.snapshot(listOf(com.lumaos.launcher.core.NotificationSample(
                            "com.google.android.apps.maps","synthetic","navigation","navigation",true,false,
                            "180 m · Turn left","Arrive 13:56",1L)))
                    }
                    Thread.sleep(1300)
                    capture(orientation+2)
                }finally{scenario.onActivity{a->GuidanceBus.snapshot(emptyList());a.window.clearFlags(android.view.WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS);a.window.setLayout(-1,-1)}}
            }
        }
    }
}
