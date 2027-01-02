package com.lumaos.launcher.core

import java.util.UUID

/** GPS speed-derived, not an odometer or verified vehicle identity. No coordinates retained. */
data class LocalTrip(val id:String,val startedAtMs:Long,val movingMs:Long,val crawlingMs:Long,
    val stoppedMs:Long,val unknownMs:Long,val estimatedMetres:Double,val trace:TripTrace?=null,val motion:RoadMotionSummary?=null){
    val durationMs get()=movingMs+crawlingMs+stoppedMs+unknownMs
    fun valid()=id.isNotBlank()&&startedAtMs>0&&listOf(movingMs,crawlingMs,stoppedMs,unknownMs).all{it in 0..43_200_000L}&&
        durationMs in 1..43_200_000L&&estimatedMetres.isFinite()&&estimatedMetres in 0.0..2_640_000.0
}
data class TripSpeedSample(val elapsedMs:Long,val speedKmh:Float,val accuracyM:Float,val point:Coordinates?=null)
data class LocalTripState(val armed:Boolean=false,val recording:Boolean=false,val history:List<LocalTrip> = emptyList(),val traceEnabled:Boolean=false)

/** Explicitly armed in memory; only unique, recent device-reported speed samples count.
 * Never bridges acquisition gaps or derives speed from location jitter. */
class LocalTripRecorder{
    private val traceCapture=RelativeTraceCapture()
    private var first:TripSpeedSample?=null
    private var last:TripSpeedSample?=null
    private var wallStart=0L
    private var evidence=0
    private var moving=0L
    private var crawling=0L
    private var stopped=0L
    private var unknown=0L
    private var metres=0.0
    private var stationarySince:Long?=null
    var recording=false
        private set

    private fun reset(){
        traceCapture.reset();first=null;last=null;wallStart=0;evidence=0;moving=0;crawling=0;stopped=0;unknown=0;metres=0.0;stationarySince=null;recording=false
    }
    private fun band(speed:Float)=when{speed<2f->0;speed<15f->1;else->2}

    fun observe(sample:TripSpeedSample?,now:Long,wall:Long):LocalTrip?{
        val previous=last
        if(previous!=null&&recording&&(now-previous.elapsedMs>=120_000L||now-(first?.elapsedMs?:now)>=43_200_000L))return finish()
        val s=sample?.takeIf{it.elapsedMs>=0&&now-it.elapsedMs in 0..3000L&&it.accuracyM.isFinite()&&it.accuracyM in 0f..15f&&it.speedKmh.isFinite()&&it.speedKmh in 0f..220f}
            ?:return null
        if(previous!=null&&s.elapsedMs<=previous.elapsedMs)return null
        if(!recording&&(s.speedKmh<12f||previous!=null&&s.elapsedMs-previous.elapsedMs>5000L))reset()
        if(!recording&&s.speedKmh<12f)return null
        val prior=last
        if(prior==null){
            first=s;last=s;evidence=1
            traceCapture.accept(s)
            wallStart=wall-(now-s.elapsedMs)
            return null
        }
        val dt=s.elapsedMs-prior.elapsedMs
        if(dt>5000L){
            unknown+=dt;stationarySince=null
        }else{
            val a=band(prior.speedKmh);val b=band(s.speedKmh)
            when{
                a!=b->unknown+=dt
                a==0->stopped+=dt
                a==1->crawling+=dt
                else->moving+=dt
            }
            if(a!=0||b!=0)metres+=(prior.speedKmh.toDouble()+s.speedKmh.toDouble())/7.2*dt/1000.0
            if(a==0&&b==0){if(stationarySince==null)stationarySince=prior.elapsedMs}else stationarySince=null
        }
        traceCapture.accept(s)
        last=s;evidence++
        if(!recording&&evidence>=3&&s.elapsedMs-(first?.elapsedMs?:s.elapsedMs)>=5000L)recording=true
        if(recording&&stationarySince?.let{s.elapsedMs-it>=180_000L}==true)return finish()
        return null
    }

    /** No final fabricated interval: the end is the last accepted sample. */
    fun finish():LocalTrip?{
        val result=if(recording&&moving+crawling>=15_000L&&metres>=50.0)
            LocalTrip(UUID.randomUUID().toString(),wallStart,moving,crawling,stopped,unknown,metres,traceCapture.finish()).takeIf{it.valid()} else null
        reset()
        return result
    }
}
