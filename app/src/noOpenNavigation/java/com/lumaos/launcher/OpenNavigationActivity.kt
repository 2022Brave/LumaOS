package com.lumaos.launcher
import android.os.Bundle
import androidx.activity.ComponentActivity
/** Open navigation is not linked in the isolated Google SDK variant. */
class OpenNavigationActivity:ComponentActivity(){
    override fun onCreate(savedInstanceState:Bundle?){super.onCreate(savedInstanceState);finish()}
}
