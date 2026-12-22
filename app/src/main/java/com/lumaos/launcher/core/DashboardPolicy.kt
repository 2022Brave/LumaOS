package com.lumaos.launcher.core
import kotlin.math.round

data class DashboardSettings(val weather:Boolean=false,val speedCorrection:Int=0,val warning:Boolean=false,val warningKmh:Int=80,val sound:Boolean=false){
    fun sanitized()=copy(speedCorrection=speedCorrection.coerceIn(-10,10),warningKmh=warningKmh.coerceIn(20,160))
    // Display calibration only. Do not modify GPS, route matching or arrival speed.
    fun corrected(speed:Float?):Float?=speed?.takeIf{it.isFinite()&&it>=0}?.let{it*(1f+sanitized().speedCorrection/100f)}
}
data class OverspeedState(val active:Boolean=false,val beep:Boolean=false)
class OverspeedMonitor{
    private var active=false
    private var count=0
    private var lastFix:Long?=null
    private var lastBeep:Long?=null
    private var limit:Int?=null
    fun update(fix:Fix?,now:Long,settings:DashboardSettings):OverspeedState{
        val s=settings.sanitized()
        if(limit!=s.warningKmh){active=false;count=0;lastFix=null;limit=s.warningKmh}
        // Warning uses actual GPS speed, not display calibration.
        val speed=fix?.takeIf{it.usable(now)}?.speedKmh?.takeIf{it.isFinite()&&it>=0}
        if(!s.warning||speed==null){active=false;count=0;lastFix=null;return OverspeedState()}
        val time=fix!!.receivedAtMs
        if(lastFix!=null&&time<=lastFix!!)return OverspeedState(active)
        if(lastFix!=null&&time-lastFix!!>10000){active=false;count=0}
        lastFix=time
        if(speed>s.warningKmh){count++;if(count>=3&&!active){
            active=true
            val beep=s.sound&&(lastBeep==null||now-lastBeep!!>=30000)
            if(beep)lastBeep=now
            return OverspeedState(true,beep)
        }}else if(speed<=s.warningKmh-3){active=false;count=0}else if(!active)count=0
        return OverspeedState(active)
    }
}
fun weatherGrid(point:Coordinates)=Coordinates(round(point.lat*20)/20,round(point.lon*20)/20)
fun weatherLabel(code:Int)=when(code){
    0->"Clear";1,2->"Partly cloudy";3->"Overcast";45,48->"Fog";51,53,55,56,57->"Drizzle";61,63,65,66,67,80,81,82->"Rain";71,73,75,77,85,86->"Snow";95,96,99->"Thunderstorm";else->"Conditions unavailable"
}

val MAP_NIGHT_DIM_PRESETS=listOf(0,15,30,45)
fun sanitizeMapNightDim(percent:Int):Int=percent.coerceIn(0,50)
/** Dim only the dark basemap canvas while keeping markers, controls and daylight mode crisp. */
fun mapNightDimAlpha(percent:Int,dark:Boolean):Float=if(dark)sanitizeMapNightDim(percent)/100f else 0f

