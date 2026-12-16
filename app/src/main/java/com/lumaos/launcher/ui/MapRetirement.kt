package com.lumaos.launcher.ui

import android.os.Handler
import android.os.Looper
import org.maplibre.android.maps.MapView

/** Composition and AndroidView disposal can occur in either order. Retire only once
 * both are complete, then enqueue native destruction outside the Compose apply pass. */
internal class MapRetirement(private val view:MapView){
    private var retired=false
    private var released=false
    private var scheduled=false
    fun retire(){retired=true;finish()}
    fun release(){released=true;finish()}
    private fun finish(){
        if(!retired||!released||scheduled)return
        scheduled=true
        Handler(Looper.getMainLooper()).post{view.onDestroy()}
    }
}
