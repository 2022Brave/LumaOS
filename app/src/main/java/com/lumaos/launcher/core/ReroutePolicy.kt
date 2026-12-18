package com.lumaos.launcher.core

import kotlin.math.max

/**
 * The first confirmed departure can recalculate immediately. Rate-limit repeat attempts
 * from their completion (including failed network calls) to protect routing endpoints.
 * This is independent of route-preview requests and uses elapsed realtime.
 */
class RerouteGate {
    private var nextEligibleMs=0L
    private var failures=0
    private var inFlight=false

    fun canRequest(progress:Progress,fix:Fix?,now:Long):Boolean=
        !inFlight&&now>=nextEligibleMs&&progress.offRoute&&!progress.arrived&&
            !progress.gpsLost&&!progress.matchAmbiguous&&(fix?.let{it.usable(now)&&it.accuracyM<=35f}==true)

    fun started(){inFlight=true}
    fun finished(now:Long,success:Boolean){
        inFlight=false
        failures=if(success)0 else (failures+1).coerceAtMost(3)
        val delay=if(success)15000L else 30000L*(1L shl (failures-1))
        nextEligibleMs=now+delay
    }
    fun reset(){nextEligibleMs=0L;failures=0;inFlight=false}
}

/**
 * A reroute is calculated from a real earlier GPS fix. Seed the tracker at that
 * measured position, then allow its existing bounded, confirmed gap recovery to
 * acquire the current position. The caller must publish only the current update.
 */
fun trackerForReroute(route:DrivingRoute,origin:Fix,requestedAt:Long,latest:Fix?,now:Long):RouteTracker{
    val fresh=latest?.takeIf{it.usable(now)}
    val initial=if(fresh!=null)distance(origin.point,fresh.point)+fresh.accuracyM+30.0 else 70.0
    return RouteTracker(route,initialForwardM=max(70.0,initial)).also{tracker->
        if(origin.usable(requestedAt))tracker.update(origin,requestedAt)
    }
}

/** Route choices age out without blocking automatic recalculation indefinitely. */
fun routePreviewExpired(origin:Coordinates,created:Long,fix:Fix?,now:Long):Boolean=
    now-created !in 0L..120000L || (fix?.takeIf{it.usable(now)}?.let{distance(it.point,origin)>150.0}==true)
