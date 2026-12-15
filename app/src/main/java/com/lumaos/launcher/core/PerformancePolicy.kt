package com.lumaos.launcher.core

enum class PerformanceMode(val label:String){ECO("Eco"),BALANCED("Balanced"),PERFORMANCE("Performance"),ULTRA("Ultra"),ADAPTIVE("Adaptive")}
data class DeviceBudget(val memoryMb:Long,val lowRam:Boolean,val powerSave:Boolean,val thermal:Int,val refreshRates:List<Float>,val systemAnimations:Boolean=true)
data class MotionBudget(val level:Int,val refreshHz:Float){
    val durationMs:Int get()=when(level){0->0;1->140;2->240;else->420}
    val continuous:Boolean get()=level>=3
}
object PerformancePolicy{
    fun select(mode:PerformanceMode,motion:MotionMode,device:DeviceBudget,stationary:Boolean):MotionBudget{
        val constrained=device.lowRam||device.memoryMb in 1L..4096L||device.powerSave||device.thermal>=3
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
            !device.systemAnimations||device.thermal>=4->0
            device.thermal>=2->1
            constrained||mode==PerformanceMode.ECO->1
            !stationary->1
            mode==PerformanceMode.BALANCED->2
            else->3
        }
        return MotionBudget(minOf(requested,cap),refresh)
    }
}
