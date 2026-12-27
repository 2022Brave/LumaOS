package com.lumaos.launcher.core

import kotlin.math.*

/** Compute a course only from two precise real measurements from the same provider.
 * Never invent speed or extrapolate position, and never use stationary jitter as heading. */
fun measuredCourse(previous:Fix?,current:Fix):Float?{
    val old=previous?:return null
    val dt=(current.receivedAtMs-old.receivedAtMs)/1000.0
    if(dt !in 1.0..8.0||old.accuracyM !in 0f..15f||current.accuracyM !in 0f..15f)return null
    val speed=current.speedKmh?.takeIf{it.isFinite()&&it>=15f}?:return null
    val traveled=distance(old.point,current.point)
    val uncertainty=hypot(old.accuracyM.toDouble(),current.accuracyM.toDouble())
    if(traveled<max(12.0,uncertainty*2.0)||traveled>max(30.0,dt*(speed/3.6+12.0)+uncertainty*2.0))return null
    val a=Math.toRadians(old.point.lat);val b=Math.toRadians(current.point.lat)
    val lon=Math.toRadians(current.point.lon-old.point.lon)
    val angle=Math.toDegrees(atan2(sin(lon)*cos(b),cos(a)*sin(b)-sin(a)*cos(b)*cos(lon)))
    return ((angle+360)%360).toFloat()
}
data class ProviderObservation(val name:String,val accuracyM:Float?,val measuredAt:Long,val reason:String)
data class GpsDiagnostics(val running:Boolean=false,val precisePermission:Boolean=false,val locationEnabled:Boolean=false,
    val registered:List<String> = emptyList(),val selected:String?=null,val fixAgeMs:Long?=null,val accuracyM:Float?=null,
    val courseAvailable:Boolean=false,val observations:List<ProviderObservation> = emptyList(),val now:Long=0L)

/** A bounded per-provider window allows slow-but-real displacement to exceed noise.
 * Prefer the most recent qualifying baseline and never reuse a previous heading. */
class CourseHistory{
    private val recent=ArrayDeque<Fix>()
    fun accept(raw:Fix):Fix{
        val last=recent.lastOrNull()
        if(last!=null&&raw.receivedAtMs<=last.receivedAtMs)return raw
        while(recent.isNotEmpty()&&raw.receivedAtMs-recent.first().receivedAtMs>8000L)recent.removeFirst()
        if(raw.speedKmh?.let{it.isFinite()&&it>=15f}!=true)recent.clear()
        val course=raw.bearing?:recent.asReversed().firstNotNullOfOrNull{measuredCourse(it,raw)}
        recent.addLast(raw)
        while(recent.size>10)recent.removeFirst()
        return raw.copy(bearing=course)
    }
}


/** Preserve eligible listeners across a transient re-registration failure.
 * Providers that are no longer available or permitted are removed. */
fun retainedProviderRegistrations(previous:Set<String>,eligible:Set<String>,successful:Set<String>):Set<String> =
    previous.intersect(eligible)+successful.intersect(eligible)


/** Start recovery after a short acquisition window, then back off during outages.
 * A valid measurement resets the schedule; retries never extend a fix's lifetime. */
class GpsRecoverySchedule {
    private var nextAttempt:Long?=null
    private var attempts=0
    fun shouldRetry(active:Boolean,locationEnabled:Boolean,precisePermission:Boolean,hasFix:Boolean,now:Long):Boolean{
        if(!active||!locationEnabled||!precisePermission||hasFix){nextAttempt=null;attempts=0;return false}
        val due=nextAttempt
        if(due==null){nextAttempt=now+5000L;return false}
        if(now<due)return false
        attempts++
        nextAttempt=now+if(attempts==1)15000L else 30000L
        return true
    }
}
