package com.lumaos.launcher.core

import kotlin.math.roundToLong

/** Integrate actual timestamped speed (km/h) and fuel-rate (L/h) samples.
 * Never integrate across stale gaps or derive fuel from fuel-level percentage. */
class JourneyMeter(private val started: Long, private val maxGap: Long = 8000L) {
    private class Series {
        var first: Long? = null
        var last: Long? = null
        var previous=0.0
        var integral=0.0
        var gap=false
        fun add(time: Long, value: Double, maxGap: Long) {
            if (!value.isFinite() || value < 0) { gap=true; return }
            val old=last
            if(old==null){first=time;last=time;previous=value;return}
            if(time<=old)return
            if(time-old>maxGap)gap=true
            else integral+=(value+previous)*0.5*(time-old)/3600000.0
            last=time;previous=value
        }
        fun covered(start:Long,end:Long,limit:Long):Boolean {
            val f=first?:return false;val l=last?:return false
            return !gap&&l>f&&f-start in 0..limit&&end-l in 0..limit
        }
    }
    private val speed=Series()
    private val fuel=Series()
    fun speed(time:Long,kph:Double){if(time>=started)speed.add(time,kph,maxGap)}
    fun fuel(time:Long,litresPerHour:Double){if(time>=started)fuel.add(time,litresPerHour,maxGap)}
    data class Result(val distanceMetres:Long,val fuelMillilitres:Long?)
    fun finish(ended:Long):Result? {
        if(!speed.covered(started,ended,maxGap))return null
        val metres=(speed.integral*1000).roundToLong()
        // Require aligned fuel/speed observation windows. If uncertain, show unknown.
        val measuredFuel=if(fuel.covered(started,ended,maxGap)&&
            kotlin.math.abs(fuel.first!!-speed.first!!)<=2000&&kotlin.math.abs(fuel.last!!-speed.last!!)<=2000)
            (fuel.integral*1000).roundToLong() else null
        return Result(metres,measuredFuel)
    }
}
