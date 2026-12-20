package com.lumaos.launcher.core

data class EnergySample(val elapsedMs:Long,val chargeUah:Int?,val currentUa:Int?,val thermal:Int?,val batteryPercent:Int?)
data class EnergySummary(val seconds:Long,val chargeDeltaMah:Double?,val averageCurrentMa:Double?,val peakThermal:Int?,val samples:Int)
object EnergyStats{
    fun summarize(samples:List<EnergySample>):EnergySummary?{
        if(samples.size<2)return null
        val first=samples.first();val last=samples.last()
        val currents=samples.mapNotNull{it.currentUa}
        val charge=if(first.chargeUah!=null&&last.chargeUah!=null)(last.chargeUah.toLong()-first.chargeUah.toLong())/1000.0 else null
        return EnergySummary((last.elapsedMs-first.elapsedMs).coerceAtLeast(0)/1000,charge,currents.takeIf{it.isNotEmpty()}?.average()?.div(1000.0),samples.mapNotNull{it.thermal}.maxOrNull(),samples.size)
    }
}
