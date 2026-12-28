package com.lumaos.launcher.core

import kotlin.math.max

enum class RerouteAction { WAIT, REQUEST, PREEMPT_PREVIEW }

/**
 * The first confirmed departure can recalculate immediately. Rate-limit repeat attempts
 * from their completion (including failed network calls) to protect routing endpoints.
 * This is independent of route-preview requests and uses elapsed realtime.
 */
class RerouteGate {
    private var nextEligibleMs=0L
    private var failures=0
    private var inFlight=false
    private var rejoinAtMs:Long?=null

    fun canRequest(progress:Progress,fix:Fix?,now:Long):Boolean=
        !inFlight&&now>=nextEligibleMs&&progress.offRoute&&!progress.arrived&&
            !progress.gpsLost&&!progress.matchAmbiguous&&(fix?.let{it.usable(now)&&it.accuracyM<=35f}==true)

    /** A confirmed wrong turn takes priority over speculative route choices,
     * while a true in-flight reroute or unrelated request remains protected. */
    fun action(progress:Progress,fix:Fix?,now:Long,routeBusy:Boolean,previewPending:Boolean,requestActive:Boolean):RerouteAction{
        if(routeBusy||!canRequest(progress,fix,now))return RerouteAction.WAIT
        return when{
            previewPending->RerouteAction.PREEMPT_PREVIEW
            requestActive->RerouteAction.WAIT
            else->RerouteAction.REQUEST
        }
    }

    /** Two distinct, precise, confirmed matches are needed to abandon in-flight
     * work. A duplicate callback or uncertain/expired fix cannot cancel it. */
    fun confirmedRejoin(progress:Progress,fix:Fix?,now:Long):Boolean{
        if(!inFlight)return false
        if(progress.arrived&&confirmedRouteMatch(progress))return true // tracker already confirmed arrival across multiple fixes
        val measured=fix?.takeIf{it.usable(now)&&it.accuracyM<=25f}
        if(measured==null||!confirmedRouteMatch(progress)){
            rejoinAtMs=null;return false
        }
        val previous=rejoinAtMs
        val t=measured.receivedAtMs
        if(previous==null||t-previous>6000L){rejoinAtMs=t;return false}
        if(t<=previous||t-previous<800L)return false
        return true
    }

    fun started(){inFlight=true;rejoinAtMs=null}
    fun finished(now:Long,success:Boolean){
        inFlight=false
        rejoinAtMs=null
        failures=if(success)0 else (failures+1).coerceAtMost(3)
        val delay=if(success)15000L else 30000L*(1L shl (failures-1))
        nextEligibleMs=now+delay
    }
    /** GPS disappeared or the car moved beyond the fetched route. This is not a network failure. */
    fun obsolete(now:Long){inFlight=false;rejoinAtMs=null;nextEligibleMs=now+8000L}
    fun reset(){nextEligibleMs=0L;failures=0;inFlight=false;rejoinAtMs=null}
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

/** Guidance is meaningful only after a confirmed match, not merely after
 * offRoute becomes false during uncertainty or GPS loss. */
fun confirmedRouteMatch(progress:Progress):Boolean=
    !progress.gpsLost&&!progress.offRoute&&!progress.matchAmbiguous&&progress.remainingM!=null

/** A result from an earlier measured origin must not replace the live route
 * after GPS disappears or the location provider regresses to an older sample. */
fun freshRerouteFix(origin:Fix,latest:Fix?,now:Long):Fix?=
    latest?.takeIf{it.usable(now)&&it.receivedAtMs>=origin.receivedAtMs}

/** Only publish an automatic replacement if the CURRENT fix matches it.
 * A successful HTTP response alone is not evidence that its geometry is still usable. */
data class ReplacementRoute(val tracker:RouteTracker,val progress:Progress,val fix:Fix,val confirmedAt:Long)
fun confirmReplacement(tracker:RouteTracker,origin:Fix,latest:Fix?,now:Long):ReplacementRoute?{
    val fresh=freshRerouteFix(origin,latest,now)?:return null
    val progress=tracker.update(fresh,now)
    return if(confirmedRouteMatch(progress))ReplacementRoute(tracker,progress,fresh,now) else null
}
fun matchedReplacement(route:DrivingRoute,origin:Fix,requestedAt:Long,latest:Fix?,now:Long):ReplacementRoute?{
    val tracker=trackerForReroute(route,origin,requestedAt,latest,now)
    return confirmReplacement(tracker,origin,latest,now)
}
