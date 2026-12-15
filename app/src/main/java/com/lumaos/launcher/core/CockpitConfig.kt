package com.lumaos.launcher.core
enum class CockpitLayout(val label:String){SPLIT("Split"),MAP("Maps"),MUSIC("Music"),INSTRUMENTS("Instruments")}
enum class MusicStyle(val label:String){EXPRESSIVE("Expressive"),IMMERSIVE("Immersive"),VINYL("Vinyl"),BENTO("Modular Bento"),MINIMAL("AMOLED Minimal"),PULSE("Pulse")}
enum class DockSide(val label:String){LEFT("Left"),RIGHT("Right"),BOTTOM("Bottom")}
enum class MotionMode(val label:String){MINIMAL("Minimal"),FLUID("Fluid"),EXPRESSIVE("Expressive"),CINEMATIC("Cinematic"),ADAPTIVE("Adaptive")}
enum class CockpitPreset(val label:String){CITY("City"),HIGHWAY("Highway"),NIGHT("Night"),ROAD_TRIP("Road trip"),PERSONAL("Personal")}
data class CockpitConfig(val layout:CockpitLayout=CockpitLayout.SPLIT,val music:MusicStyle=MusicStyle.BENTO,val dock:DockSide=DockSide.LEFT,val mapFirst:Boolean=true,val mapFraction:Float=0.64f,val motion:MotionMode=MotionMode.ADAPTIVE){
    fun sanitized()=copy(mapFraction=if(mapFraction.isFinite())mapFraction.coerceIn(0.50f,0.73f) else 0.64f)
}
fun presetConfig(p:CockpitPreset,current:CockpitConfig):CockpitConfig=when(p){
    CockpitPreset.CITY->current.copy(layout=CockpitLayout.SPLIT,mapFraction=0.68f,music=MusicStyle.BENTO)
    CockpitPreset.HIGHWAY->current.copy(layout=CockpitLayout.INSTRUMENTS,music=MusicStyle.MINIMAL)
    CockpitPreset.NIGHT->current.copy(layout=CockpitLayout.SPLIT,mapFraction=0.68f,music=MusicStyle.MINIMAL,motion=MotionMode.MINIMAL)
    CockpitPreset.ROAD_TRIP->current.copy(layout=CockpitLayout.SPLIT,mapFraction=0.60f,music=MusicStyle.EXPRESSIVE)
    CockpitPreset.PERSONAL->current
}
fun canEditCockpit(fix:Fix?,now:Long):Boolean=fix?.usable(now)==true&&fix.speedKmh?.let{it.isFinite()&&it in 0f..1f}==true
data class MediaClock(val position:Long,val duration:Long,val observedAt:Long,val playing:Boolean,val rate:Float){
    fun positionAt(now:Long):Long?{
        if(position<0||duration<=0)return null
        val delta=(now-observedAt).coerceIn(0,300000)
        val estimate=position.toDouble()+if(playing&&rate.isFinite())delta*rate.toDouble() else 0.0
        return estimate.coerceIn(0.0,duration.toDouble()).toLong()
    }
}
