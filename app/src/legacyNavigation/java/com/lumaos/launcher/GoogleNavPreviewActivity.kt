package com.lumaos.launcher
import android.os.Bundle
import androidx.activity.ComponentActivity
/** No SDK or entry point in the stable APK. */
class GoogleNavPreviewActivity:ComponentActivity(){
    override fun onCreate(savedInstanceState:Bundle?){super.onCreate(savedInstanceState);finish()}
}
