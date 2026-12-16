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
        register()
    }
    private fun register(){
        val fine=app.checkSelfPermission(Manifest.permission.ACCESS_FINE_LOCATION)==PackageManager.PERMISSION_GRANTED
        val coarse=app.checkSelfPermission(Manifest.permission.ACCESS_COARSE_LOCATION)==PackageManager.PERMISSION_GRANTED
        if(!fine&&!coarse){state.value=null;sourceProvider=null;return}
        var registered=false
        for(provider in listOf(LocationManager.GPS_PROVIDER,LocationManager.NETWORK_PROVIDER)){
            if(provider==LocationManager.GPS_PROVIDER&&!fine)continue
            if(manager!=null&&runCatching{manager.requestLocationUpdates(provider,1000L,0f,this,Looper.getMainLooper())}.isSuccess)registered=true
        }
        running=registered
        if(registered)seedFreshLocation()
    }
    private fun seedFreshLocation(){
        // Last-known positions are accepted only through the same elapsed-time/accuracy validation
        // as live updates. Prefer the most recent precise provider measurement, never a fabricated fix.
        val candidates=listOf(LocationManager.GPS_PROVIDER,LocationManager.NETWORK_PROVIDER)
            .mapNotNull{provider->runCatching{if(manager?.isProviderEnabled(provider)==true)manager.getLastKnownLocation(provider)else null}.getOrNull()}
            .filter{it.hasAccuracy()&&it.accuracy.isFinite()&&it.accuracy in 0f..50f&&SystemClock.elapsedRealtime()-it.elapsedRealtimeNanos/1_000_000L in 0..10000L}
            .sortedByDescending{it.elapsedRealtimeNanos}
        candidates.firstOrNull()?.let(::onLocationChanged)
    }
    fun stop(){running=false;sourceProvider=null;runCatching{manager?.removeUpdates(this)};state.value=null}
    fun recover(){
        // Re-register the listeners without clearing a measurement; strict freshness still applies.
        running=false;runCatching{manager?.removeUpdates(this)};register()
    }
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
    override fun onProviderDisabled(provider:String){if(provider==sourceProvider){sourceProvider=null;state.value=null;seedFreshLocation()}}
}
