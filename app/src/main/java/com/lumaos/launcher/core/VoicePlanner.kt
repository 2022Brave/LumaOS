package com.lumaos.launcher.core

/** One announcement per stage and maneuver. Only confirmed native guidance can speak. */
class VoicePlanner {
    private var step:Int?=null
    private var stage=0
    private var arrival=false
    fun reset(){step=null;stage=0;arrival=false}
    fun prompt(progress:Progress):String?{
        if(progress.gpsLost||progress.offRoute||progress.matchAmbiguous)return null
        if(progress.arrived){
            if(arrival)return null
            arrival=true
            return "You have arrived at your destination."
        }
        val i=progress.stepIndex?:return null
        val d=progress.turnDistanceM?:return null
        if(!d.isFinite()||d<0||progress.nextInstruction.isBlank())return null
        if(step!=i){step=i;stage=0}
        val nextStage=when{d<=35->3;d<=180->2;d<=650->1;else->0}
        if(nextStage<=stage)return null
        stage=nextStage
        val stepSize=if(d>=300.0)50.0 else 10.0
        val meters=(kotlin.math.round(d/stepSize)*stepSize).toInt().coerceAtLeast(10)
        return if(nextStage==3)progress.nextInstruction else "In $meters metres, ${progress.nextInstruction}"
    }
}
