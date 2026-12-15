package com.lumaos.launcher.core
import kotlin.math.ceil
data class FrameStats(val count:Int,val medianMs:Double,val p95Ms:Double,val worstMs:Double,val droppedReports:Int){
    companion object{
        fun from(samples:List<Double>,dropped:Int):FrameStats?{
            val values=samples.filter{it.isFinite()&&it>0}.sorted()
            if(values.isEmpty())return null
            fun quantile(q:Double)=values[(ceil(values.size*q).toInt()-1).coerceIn(values.indices)]
            return FrameStats(values.size,quantile(.5),quantile(.95),values.last(),dropped.coerceAtLeast(0))
        }
    }
}
