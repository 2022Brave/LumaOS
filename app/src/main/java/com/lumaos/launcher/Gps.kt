package com.lumaos.launcher

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.location.Location
import android.location.LocationListener
import android.location.LocationManager
import android.os.Looper
import android.os.SystemClock
import com.lumaos.launcher.core.*
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow

class Gps(context:Context):LocationListener {
    private val app=context.applicationContext
    private val manager=app.getSystemService(LocationManager::class.java)
    private val state=MutableStateFlow<Fix?>(null)
    val fixes=state.asStateFlow()
    private var running=false
    private var sourceProvider:String?=null
    fun start(){
        if(running)return
        stop()
        val fine=app.checkSelfPermission(Manifest.permission.ACCESS_FINE_LOCATION)==PackageManager.PERMISSION_GRANTED
        val coarse=app.checkSelfPermission(Manifest.permission.ACCESS_COARSE_LOCATION)==PackageManager.PERMISSION_GRANTED
        if(!fine&&!coarse)return
        var registered=false
        for(provider in listOf(LocationManager.GPS_PROVIDER,LocationManager.NETWORK_PROVIDER)){
            if(provider==LocationManager.GPS_PROVIDER&&!fine)continue
            if(manager!=null&&runCatching{manager.requestLocationUpdates(provider,1000L,0f,this,Looper.getMainLooper())}.isSuccess)registered=true
        }
        running=registered
    }
    fun stop(){running=false;sourceProvider=null;runCatching{manager?.removeUpdates(this)};state.value=null}
    fun recover(){stop();start()}
    override fun onLocationChanged(location:Location){
        val point=runCatching{Coordinates(location.latitude,location.longitude)}.getOrNull()?:return
        if(!running||!location.hasAccuracy()||!location.accuracy.isFinite()||location.accuracy<0)return
        val time=location.elapsedRealtimeNanos/1_000_000L
        val now=SystemClock.elapsedRealtime()
        if(now-time !in 0..10000L)return
        val current=state.value
        if(current!=null&&(time<=current.receivedAtMs||(current.usable(now)&&location.accuracy>current.accuracyM*2)))return
        sourceProvider=location.provider
        state.value=Fix(point,location.accuracy,location.speed.takeIf{location.hasSpeed()&&it.isFinite()&&it>=0}?.times(3.6f),time,location.bearing.takeIf{location.hasBearing()&&it.isFinite()&&location.hasBearingAccuracy()&&location.bearingAccuracyDegrees<=35f})
    }
    override fun onProviderDisabled(provider:String){if(provider==sourceProvider){sourceProvider=null;state.value=null}}
}
