package com.lumaos.launcher.core

enum class PerformanceMode(val label:String){ECO("Eco"),BALANCED("Balanced"),PERFORMANCE("Performance"),ULTRA("Ultra"),ADAPTIVE("Adaptive")}
data class DeviceBudget(val memoryMb:Long,val lowRam:Boolean,val powerSave:Boolean,val thermal:Int,val refreshRates:List<Float>,val systemAnimations:Boolean=true,val reportedThermal:Int?=thermal,val currentRefreshHz:Float?=null,val memoryPressure:Boolean=false)
data class MotionBudget(val level:Int,val refreshHz:Float){
    val durationMs:Int get()=when(level){0->0;1->140;2->240;else->420}
    val continuous:Boolean get()=level>=3
}
/** Only request a seamless rate on capable multi-rate displays. */
fun refreshHint(api:Int, device:DeviceBudget, budget:MotionBudget):Float? {
    if(api<31 || device.lowRam || device.memoryMb<=4096L || device.memoryPressure || device.reportedThermal==null || !device.systemAnimations) return null
    val rates=device.refreshRates.filter { it.isFinite() && it>0f }
    if(rates.none { it<=60.1f } || rates.none { it>=89f }) return null
    if(device.powerSave || device.thermal>=2 || budget.level==0) return null
    return budget.refreshHz.takeIf { it>=89f && it in rates }
}

object PerformancePolicy{
    fun select(mode:PerformanceMode,motion:MotionMode,device:DeviceBudget,stationary:Boolean):MotionBudget{
        val constrained=device.lowRam||device.memoryMb<=4096L||device.memoryPressure||device.reportedThermal==null||device.powerSave||device.thermal>=3
        val limit=when{
            device.thermal>=2->60f
            constrained||mode==PerformanceMode.ECO||mode==PerformanceMode.BALANCED->60f
            mode==PerformanceMode.PERFORMANCE->120f
            else->Float.POSITIVE_INFINITY
        }
        val rates=device.refreshRates.filter{it.isFinite()&&it>0}
        val refresh=rates.filter{it<=limit+0.1f}.maxOrNull()?:rates.minOrNull()?:60f
        val requested=when(motion){MotionMode.MINIMAL->0;MotionMode.FLUID->1;MotionMode.EXPRESSIVE->2;MotionMode.CINEMATIC->3;MotionMode.ADAPTIVE->if(constrained)1 else 3}
        val cap=when{
            !device.systemAnimations||device.thermal>=4||mode==PerformanceMode.ECO->0
            device.thermal>=2->1
            constrained->1
            !stationary->1
            mode==PerformanceMode.BALANCED->2
            else->3
        }
        return MotionBudget(minOf(requested,cap),refresh)
    }
}

/** Escalate immediately, but recover only after continuous cooling. No wall-clock dependency. */
class ThermalRecovery(private val recoveryMs:Long=30000L){
    private var effective:Int?=null
    private var coolerSince:Long?=null
    private var candidate:Int?=null
    fun update(reported:Int,nowMs:Long):Int{
        val current=effective
        if(current==null||reported>=current){
            effective=reported;coolerSince=null;candidate=null
        }else{
            val since=coolerSince
            if(since==null||candidate!=reported||nowMs<since){
                coolerSince=nowMs;candidate=reported
            }else if(nowMs-since>=recoveryMs){
                effective=reported;coolerSince=null;candidate=null
            }
        }
        return requireNotNull(effective)
    }
    /** Sensor unavailable: retain any previous thermal constraint and reset recovery. */
    fun unavailable():Int{interrupt();return effective?:0}
    /** A gap in observation does not count as continuous cooling. */
    fun interrupt(){coolerSince=null;candidate=null}
}

/** Keep camera easing separate from shell transitions. Active navigation can use
 * one short native camera animation without re-enabling expensive UI effects. */
fun mapCameraMotionLevel(budget:MotionBudget):Int=budget.level.coerceIn(0,1)

/** Fast input feedback, slower restrained release; constrained paths snap. */
fun controlFeedbackDuration(decorativeAllowed:Boolean,pressed:Boolean):Int =
    if(!decorativeAllowed)0 else if(pressed)90 else 180
