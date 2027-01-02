package com.lumaos.launcher
import android.os.Bundle
import androidx.activity.ComponentActivity
/** Open navigation is not linked in the isolated Google SDK variant. */
class OpenNavigationActivity:ComponentActivity(){
    override fun onCreate(savedInstanceState:Bundle?){super.onCreate(savedInstanceState);finish()}
}

/** Disabled in the manifest for stable and keyless Google preview variants. */
class OpenNavigationService:android.app.Service(){
    override fun onBind(intent:android.content.Intent?):android.os.IBinder?=null
    override fun onStartCommand(intent:android.content.Intent?,flags:Int,startId:Int):Int{stopSelf();return START_NOT_STICKY}
}
