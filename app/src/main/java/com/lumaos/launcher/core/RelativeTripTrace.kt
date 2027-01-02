package com.lumaos.launcher.core

import kotlin.math.*

/** Historical relative path only, never an absolute location, map or navigation instruction. */
data class TripTracePoint(val elapsedMs:Long,val eastM:Double,val northM:Double,val breakBefore:Boolean)
data class TripTrace(val points:List<TripTracePoint>,val truncated:Boolean){
    fun valid()=points.size in 2..512&&points.first().breakBefore&&points.first().elapsedMs==0L&&
        points.all{it.elapsedMs in 0..43_200_000L&&it.eastM.isFinite()&&it.northM.isFinite()&&abs(it.eastM)<=4_000_000&&abs(it.northM)<=4_000_000}&&
        points.zipWithNext().all{(a,b)->b.elapsedMs>a.elapsedMs}
}

/** Samples only explicitly supplied positions. Drops absolute origin at finish.
 * A signal gap or implausible jump begins a new disconnected segment. */
internal class RelativeTraceCapture{
    private var origin:Coordinates?=null
    private var started=0L
    private var previous:TripSpeedSample?=null
    private var split=true
    private var capped=false
    private val points=mutableListOf<TripTracePoint>()
    fun reset(){origin=null;started=0;previous=null;split=true;capped=false;points.clear()}
    fun accept(sample:TripSpeedSample){
        val point=sample.point
        if(point==null){split=true;previous=null;return}
        val old=previous
        if(old!=null){
            val dt=sample.elapsedMs-old.elapsedMs
            if(dt<=0)return
            val maxMetres=max(old.speedKmh,sample.speedKmh)/3.6*dt/1000.0+old.accuracyM+sample.accuracyM+20.0
            if(dt>5000L||old.point==null||distance(old.point,point)>maxMetres)split=true
        }
        previous=sample
        if(origin==null){origin=point;started=sample.elapsedMs}
        val first=origin?:return
        val elapsed=sample.elapsedMs-started
        if(!split&&points.lastOrNull()?.let{elapsed-it.elapsedMs<5000L}==true)return
        if(points.size>=512){capped=true;return}
        val dLon=((point.lon-first.lon+540.0)%360.0)-180.0
        val east=dLon*111195.0*cos(Math.toRadians(first.lat))
        val north=(point.lat-first.lat)*111195.0
        if(!east.isFinite()||!north.isFinite()||abs(east)>4_000_000||abs(north)>4_000_000){split=true;capped=true;return}
        points+=TripTracePoint(elapsed,east,north,split)
        split=false
    }
    fun finish():TripTrace?=TripTrace(points.toList(),capped).takeIf{it.valid()}
}

/** Limit persistence to ten most recent summaries' traces, preserve older summary totals. */
fun boundedLocalTrips(history:List<LocalTrip>):List<LocalTrip> =
    history.filter{it.valid()}.distinctBy{it.id}.take(100).mapIndexed{i,t->
        if(i>=10||t.trace?.valid()!=true)t.copy(trace=null) else t
    }
