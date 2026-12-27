package com.lumaos.launcher

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.location.Location
import android.location.LocationListener
import android.location.LocationManager
import android.os.Bundle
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
    private val registered=mutableSetOf<String>()
    private val observations=mutableMapOf<String,ProviderObservation>()
    private val courseHistory=mutableMapOf<String,CourseHistory>()
    private val diagnosticState=MutableStateFlow(GpsDiagnostics())
    val diagnostics=diagnosticState.asStateFlow()
    private val providers=listOf(LocationManager.GPS_PROVIDER,LocationManager.NETWORK_PROVIDER,"fused")
    fun start(){
        if(running){
            refresh()
            if(state.value==null)register()
            return
        }
        register()
    }
    private fun register(){
        val fine=app.checkSelfPermission(Manifest.permission.ACCESS_FINE_LOCATION)==PackageManager.PERMISSION_GRANTED
        val coarse=app.checkSelfPermission(Manifest.permission.ACCESS_COARSE_LOCATION)==PackageManager.PERMISSION_GRANTED
        if(!fine&&!coarse){stop();return}
        if(!fine){arbitration.remove(LocationManager.GPS_PROVIDER);courseHistory.remove(LocationManager.GPS_PROVIDER)}
        val previous=registered.toSet()
        val eligible=providers.filterTo(mutableSetOf()){provider->
            provider in manager?.allProviders.orEmpty()&&(provider!=LocationManager.GPS_PROVIDER||fine)
        }
        val successful=mutableSetOf<String>()
        for(provider in eligible){
            if(manager!=null&&runCatching{manager.requestLocationUpdates(provider,1000L,0f,this,Looper.getMainLooper())}.isSuccess)successful.add(provider)
        }
        // A recovery re-registration can fail transiently while the existing listener
        // remains valid. Do not disable those callbacks or manufacture a GPS outage.
        val prevRegistered=registered.sorted()
        registered.clear()
        registered.addAll(retainedProviderRegistrations(previous,eligible,successful))
        (previous-registered).forEach{arbitration.remove(it);courseHistory.remove(it)}
        val nextRegistered=registered.sorted()
        if(nextRegistered!=prevRegistered)EventLog.record("GPS","providers=${nextRegistered.joinToString(",").ifBlank{"none"}}")
        running=registered.isNotEmpty()
        if(running)seedFreshLocation() else {arbitration.clear();publish(SystemClock.elapsedRealtime())}
    }
    private fun seedFreshLocation(){
        // Last-known positions are accepted only through the same elapsed-time/accuracy validation
        // as live updates. Prefer the most recent precise provider measurement, never a fabricated fix.
        val candidates=providers
            .filter{it in registered}
            .mapNotNull{provider->runCatching{if(manager?.isProviderEnabled(provider)==true)manager.getLastKnownLocation(provider)else null}.getOrNull()}
            .filter{it.hasAccuracy()&&it.accuracy.isFinite()&&it.accuracy in 0f..50f&&SystemClock.elapsedRealtime()-it.elapsedRealtimeNanos/1_000_000L in 0..10000L}
            .sortedByDescending{it.elapsedRealtimeNanos}
        candidates.forEach{acceptLocation(it,publishAfter=false)}
        publish(SystemClock.elapsedRealtime())
    }
    private var lastHasFix:Boolean?=null
    private fun publish(now:Long){
        val best=arbitration.bestSample(now)
        val hasFix=best?.second!=null
        if(lastHasFix!=hasFix){
            lastHasFix=hasFix
            EventLog.record("GPS",if(hasFix)"fix_ok provider=${best?.first} acc=${best?.second?.accuracyM?.toInt()}m" else "fix_lost")
        }
        state.value=best?.second
        diagnosticState.value=GpsDiagnostics(running,
            app.checkSelfPermission(Manifest.permission.ACCESS_FINE_LOCATION)==PackageManager.PERMISSION_GRANTED,
            runCatching{manager?.isLocationEnabled==true}.getOrDefault(false),registered.sorted(),best?.first,
            best?.second?.let{now-it.receivedAtMs},best?.second?.accuracyM,
            vehicleMarkerHeading(best?.second)!=null,observations.values.sortedBy{it.name},now)
    }
    fun stop(){running=false;arbitration.clear();registered.clear();courseHistory.clear();observations.clear();runCatching{manager?.removeUpdates(this)};publish(SystemClock.elapsedRealtime())}
    fun refresh(now:Long=SystemClock.elapsedRealtime()){
        // Expire stale samples and choose the best remaining real provider measurement.
        if(running){
            val permitted=app.checkSelfPermission(Manifest.permission.ACCESS_FINE_LOCATION)==PackageManager.PERMISSION_GRANTED||
                app.checkSelfPermission(Manifest.permission.ACCESS_COARSE_LOCATION)==PackageManager.PERMISSION_GRANTED
            if(!permitted){stop();return}
            if(runCatching{manager?.isLocationEnabled==false}.getOrDefault(false)){arbitration.clear();courseHistory.clear()}
            publish(now)
        } else publish(now)
    }
    fun recover(){
        // Re-request existing provider listeners in place; avoid tearing down the working
        // provider when a tunnel or weak signal briefly interrupts another one.
        register()
    }
    // API 28 LocationListener still requires this callback. Provider status alone is not a fix.
    @Suppress("DEPRECATION")
    override fun onStatusChanged(provider:String?,status:Int,extras:Bundle?){}

    override fun onProviderEnabled(provider:String){
        if(running){register();refresh()}
    }
    override fun onLocationChanged(location:Location)=acceptLocation(location,publishAfter=true)
    private fun acceptLocation(location:Location,publishAfter:Boolean){
        if(!running)return
        val provider=location.provider?:return
        if(provider !in registered)return
        if(provider==LocationManager.GPS_PROVIDER&&app.checkSelfPermission(Manifest.permission.ACCESS_FINE_LOCATION)!=PackageManager.PERMISSION_GRANTED)return
        if(runCatching{manager?.isProviderEnabled(provider)==false}.getOrDefault(false))return
        val now=SystemClock.elapsedRealtime()
        val time=location.elapsedRealtimeNanos/1_000_000L
        val accuracy=location.accuracy.takeIf{location.hasAccuracy()&&it.isFinite()&&it>=0}
        val reason=when{
            now-time !in 0..10000L->"Stale or invalid timestamp"
            accuracy==null->"No horizontal accuracy"
            accuracy>50f->"Accuracy worse than 50 m"
            else->"Usable"
        }
        if(observations[provider]?.measuredAt?.let{time<it}!=true)
            observations[provider]=ProviderObservation(provider,accuracy,time,reason)
        if(reason!="Usable"){if(publishAfter)publish(now);return}
        val point=runCatching{Coordinates(location.latitude,location.longitude)}.getOrNull()?:return
        val speed=location.speed.takeIf{location.hasSpeed()&&it.isFinite()&&it>=0}?.times(3.6f)
        val rawBearing=location.bearing.takeIf{location.hasBearing()&&it.isFinite()&&location.hasBearingAccuracy()&&location.bearingAccuracyDegrees in 0f..35f}
        val raw=Fix(point,requireNotNull(accuracy),speed,time,rawBearing)
        val history=courseHistory.getOrPut(provider){CourseHistory()}
        val fix=history.accept(raw)
        arbitration.offer(provider,fix,now)
        if(publishAfter)publish(now)
    }
    override fun onProviderDisabled(provider:String){
        arbitration.remove(provider);courseHistory.remove(provider)
        observations[provider]=ProviderObservation(provider,null,SystemClock.elapsedRealtime(),"Provider disabled")
        publish(SystemClock.elapsedRealtime());seedFreshLocation()
    }
}
