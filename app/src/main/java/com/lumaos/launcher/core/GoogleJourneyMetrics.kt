package com.lumaos.launcher.core

import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.ceil

/** Only provider-delivered estimates enter this model. Negative/missing values fail closed. */
data class GoogleJourneyMetrics private constructor(val meters:Int,val seconds:Int,val observedAtWallMs:Long) {
    fun distanceLabel():String=if(meters<1000)"$meters m" else String.format(Locale.getDefault(),"%.1f km",meters/1000.0)
    fun durationLabel():String {
        val minutes=ceil(seconds/60.0).toInt()
        return if(minutes<60)"$minutes min" else "${minutes/60} h ${minutes%60} min"
    }
    val estimatedArrivalWallMs:Long get()=observedAtWallMs+seconds*1000L
    fun arrivalLabel():String=SimpleDateFormat("HH:mm",Locale.getDefault()).format(Date(estimatedArrivalWallMs))
    companion object {
        fun from(meters:Int,seconds:Int,observedAtWallMs:Long=System.currentTimeMillis()):GoogleJourneyMetrics? =
            if(meters>=0&&seconds>=0&&seconds<=7*24*60*60)GoogleJourneyMetrics(meters,seconds,observedAtWallMs)else null
    }
}

/** Monotonic SDK fix age; cached, future or out-of-order fixes never renew freshness. */
internal class GoogleLocationFreshness {
    private var lastFixNanos:Long?=null
    fun observe(fixNanos:Long,nowNanos:Long):Boolean {
        if(fixNanos>0 && fixNanos<=nowNanos && fixNanos>(lastFixNanos?:0L))lastFixNanos=fixNanos
        return isRecent(nowNanos)
    }
    fun isRecent(nowNanos:Long):Boolean=lastFixNanos?.let{nowNanos>=it && nowNanos-it<=10_000_000_000L}?:false
    fun reset(){lastFixNanos=null}
}
