package com.lumaos.launcher.core

import kotlin.math.hypot

/** Measurements of retained, user-owned relative GPS samples, not a road graph,
 * Google route, odometer, geofence or confirmed road-condition observation. */
data class TraceSpatialSummary(val segmentCount:Int,val connectedPathMetres:Double?,val sampleCount:Int)

fun traceSpatialSummary(trace:TripTrace):TraceSpatialSummary?{
    if(!trace.valid())return null
    var path=0.0
    var connected=0
    for(i in 1 until trace.points.size){
        val p=trace.points[i]
        if(p.breakBefore)continue
        val previous=trace.points[i-1]
        path+=hypot(p.eastM-previous.eastM,p.northM-previous.northM)
        connected++
    }
    return TraceSpatialSummary(trace.points.count{it.breakBefore},path.takeIf{connected>0},trace.points.size)
}

/** Distance is in the trace's local metre coordinate system. Disconnected samples
 * still count if directly observed in the area; no gaps, duration or route are inferred. */
fun traceSamplesWithinRadius(trace:TripTrace,selected:Int,radiusMetres:Double):Int?{
    if(!trace.valid()||selected !in trace.points.indices||!radiusMetres.isFinite()||radiusMetres !in 1.0..5000.0)return null
    val centre=trace.points[selected]
    val radiusSquared=radiusMetres*radiusMetres
    return trace.points.count{p->
        val east=p.eastM-centre.eastM
        val north=p.northM-centre.northM
        east*east+north*north<=radiusSquared
    }
}
