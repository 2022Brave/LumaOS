package com.lumaos.launcher.core

import kotlin.math.*

enum class RoadMotionPhase { UNAVAILABLE, IDLE, CALIBRATING, READY, OBSERVING, FAILED }
data class RoadMotionState(val phase:RoadMotionPhase,val message:String)
data class RoadMotionSummary(val observedMs:Long,val rmsMps2:Double,val peakMps2:Double,val impulses:Int,val baselineRmsMps2:Double){
    fun valid()=observedMs in 10_000L..43_200_000L&&rmsMps2.isFinite()&&peakMps2.isFinite()&&baselineRmsMps2.isFinite()&&
        rmsMps2 in 0.0..100.0&&peakMps2 in rmsMps2..100.0&&baselineRmsMps2 in 0.0..0.5&&impulses in 0..100_000
}
data class LinearMotionSample(val atMs:Long,val x:Double,val y:Double,val z:Double){
    fun magnitude():Double?=sqrt(x*x+y*y+z*z).takeIf{it.isFinite()&&it in 0.0..100.0}
}

/** Mounted-device stationary noise check; not a vehicle-axis or sensor hardware calibration. */
class StationaryMotionCalibration{
    private var first:Long?=null
    private var previous:Long?=null
    private var count=0
    private var sumSquares=0.0
    private var peak=0.0
    private var broken=false
    fun accept(sample:LinearMotionSample){
        val value=sample.magnitude()?:return
        val prior=previous
        if(prior!=null){
            val dt=sample.atMs-prior
            if(dt<25)return
            if(dt>250)broken=true
        }
        if(first==null)first=sample.atMs
        previous=sample.atMs;count++;sumSquares+=value*value;peak=max(peak,value)
    }
    fun complete()=first?.let{start->(previous?:start)-start>=4000L}==true
    fun baseline():Double?{
        if(!complete()||broken||count<50||peak>1.5)return null
        return sqrt(sumSquares/count).takeIf{it<=0.5}
    }
}

/** Orientation-independent dynamic acceleration; impulses are possible disturbances, not potholes. */
class RoadMotionAccumulator(private val baseline:Double){
    private var previous:Long?=null
    private var lastValue=0.0
    private var observed=0L
    private var weightedSquares=0.0
    private var peak=0.0
    private var count=0
    private var highSince:Long?=null
    private var lastImpulse:Long?=null
    private var latched=false
    private val threshold=max(2.5,baseline*6.0)
    fun gap(){previous=null;highSince=null;latched=false}
    fun accept(sample:LinearMotionSample){
        val magnitude=sample.magnitude()?:run{gap();return}
        val prior=previous
        if(prior==null){previous=sample.atMs;lastValue=magnitude;return}
        val dt=sample.atMs-prior
        if(dt<25)return
        if(dt>250){gap();previous=sample.atMs;lastValue=magnitude;return}
        if(observed+dt>43_200_000L)return
        observed+=dt;weightedSquares+=(lastValue*lastValue+magnitude*magnitude)*0.5*dt
        peak=max(peak,max(lastValue,magnitude))
        previous=sample.atMs;lastValue=magnitude
        if(magnitude>=threshold){
            if(highSince==null)highSince=sample.atMs
            if(!latched&&sample.atMs-(highSince?:sample.atMs)>=40&&lastImpulse?.let{sample.atMs-it>=650L}!=false){
                count++;lastImpulse=sample.atMs;latched=true
            }
        }else if(magnitude<threshold*.55){highSince=null;latched=false}else highSince=null
    }
    fun summary():RoadMotionSummary?=if(observed>=10_000L)RoadMotionSummary(observed,sqrt(weightedSquares/observed).coerceAtMost(peak),peak,count,baseline).takeIf{it.valid()}else null
}
