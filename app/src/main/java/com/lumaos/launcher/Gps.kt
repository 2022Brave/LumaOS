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
    private val arbitration=FixArbitration()
    private val providers=listOf(LocationManager.GPS_PROVIDER,LocationManager.NETWORK_PROVIDER,"fused")
    fun start(){
        if(running)return
        register()
    }
    private fun register(){
        val fine=app.checkSelfPermission(Manifest.permission.ACCESS_FINE_LOCATION)==PackageManager.PERMISSION_GRANTED
        val coarse=app.checkSelfPermission(Manifest.permission.ACCESS_COARSE_LOCATION)==PackageManager.PERMISSION_GRANTED
        if(!fine&&!coarse){stop();return}
        var registered=false
        for(provider in providers.filter{it in manager?.allProviders.orEmpty()}){
            if(provider==LocationManager.GPS_PROVIDER&&!fine)continue
            if(manager!=null&&runCatching{manager.requestLocationUpdates(provider,1000L,0f,this,Looper.getMainLooper())}.isSuccess)registered=true
        }
        running=registered
        if(registered)seedFreshLocation() else {arbitration.clear();state.value=null}
    }
    private fun seedFreshLocation(){
        // Last-known positions are accepted only through the same elapsed-time/accuracy validation
        // as live updates. Prefer the most recent precise provider measurement, never a fabricated fix.
        val candidates=providers
            .mapNotNull{provider->runCatching{if(manager?.isProviderEnabled(provider)==true)manager.getLastKnownLocation(provider)else null}.getOrNull()}
            .filter{it.hasAccuracy()&&it.accuracy.isFinite()&&it.accuracy in 0f..50f&&SystemClock.elapsedRealtime()-it.elapsedRealtimeNanos/1_000_000L in 0..10000L}
            .sortedByDescending{it.elapsedRealtimeNanos}
        candidates.forEach(::onLocationChanged)
        state.value=arbitration.best(SystemClock.elapsedRealtime())
    }
    fun stop(){running=false;arbitration.clear();runCatching{manager?.removeUpdates(this)};state.value=null}
    fun refresh(now:Long=SystemClock.elapsedRealtime()){
        // Expire stale samples and choose the best remaining real provider measurement.
        if(running)state.value=arbitration.best(now)
    }
    fun recover(){
        // Re-request existing provider listeners in place; avoid tearing down the working
        // provider when a tunnel or weak signal briefly interrupts another one.
        register()
    }
    override fun onProviderEnabled(provider:String){
        if(running){register();refresh()}
    }
    override fun onLocationChanged(location:Location){
        val point=runCatching{Coordinates(location.latitude,location.longitude)}.getOrNull()?:return
        if(!running||!location.hasAccuracy()||!location.accuracy.isFinite()||location.accuracy<0)return
        val time=location.elapsedRealtimeNanos/1_000_000L
        val now=SystemClock.elapsedRealtime()
        if(now-time !in 0..10000L)return
        val provider=location.provider?:return
        val fix=Fix(point,location.accuracy,location.speed.takeIf{location.hasSpeed()&&it.isFinite()&&it>=0}?.times(3.6f),time,location.bearing.takeIf{location.hasBearing()&&it.isFinite()&&location.hasBearingAccuracy()&&location.bearingAccuracyDegrees<=35f})
        arbitration.offer(provider,fix,now)
        state.value=arbitration.best(now)
    }
    override fun onProviderDisabled(provider:String){arbitration.remove(provider);state.value=arbitration.best(SystemClock.elapsedRealtime());seedFreshLocation()}
}
