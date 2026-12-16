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
