package com.lumaos.launcher.core
enum class CockpitLayout(val label:String){SPLIT("Split"),MAP("Maps"),MUSIC("Music"),INSTRUMENTS("Instruments")}
enum class VisualFamily(val label:String,val description:String){
    SIGNATURE("Emerald Signature","Balanced map, guidance and media"),
    CRIMSON("Crimson Sport","Performance-oriented instrument and navigation panels"),
    HORIZON("Horizon","Full-height map with floating information islands"),
    ORBITAL("Orbital","Radial instrument-focused cockpit"),
    TRACKLINE("Trackline","Horizontal information band above a large map"),
    AQUA("Aqua Bento","Modular map-first information tiles"),
    MONOLITH("Monolith","Continuous navigation canvas and integrated instrument console"),
    CONTINUUM("Continuum","Panoramic map with a joined information rail"),
    MERIDIAN("Meridian","Driver-focused instrument and media columns around a central map"),
    ATLAS("Atlas","Panoramic navigation with a full-width guidance rail and dedicated music panel"),
    APEX("Apex","Full-height music console alongside map, speed and journey information")
}
enum class MusicStyle(val label:String){EXPRESSIVE("Expressive"),IMMERSIVE("Immersive"),VINYL("Vinyl"),BENTO("Modular Bento"),MINIMAL("AMOLED Minimal"),PULSE("Pulse")}
enum class DockSide(val label:String){LEFT("Left"),RIGHT("Right"),BOTTOM("Bottom")}
enum class MotionMode(val label:String){MINIMAL("Minimal"),FLUID("Fluid"),EXPRESSIVE("Expressive"),CINEMATIC("Cinematic"),ADAPTIVE("Adaptive")}
enum class CockpitPreset(val label:String){CITY("City"),HIGHWAY("Highway"),NIGHT("Night"),ROAD_TRIP("Road trip"),PERSONAL("Personal")}
data class CockpitConfig(val layout:CockpitLayout=CockpitLayout.SPLIT,val music:MusicStyle=MusicStyle.BENTO,val dock:DockSide=DockSide.LEFT,val mapFirst:Boolean=true,val mapFraction:Float=0.64f,val motion:MotionMode=MotionMode.ADAPTIVE,val family:VisualFamily=VisualFamily.SIGNATURE){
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
// Only visual preferences may be edited after explicit parked confirmation with no active guidance.
// A missing GPS fix is not evidence of parking; never use this for install, factory or diagnostic actions.
fun visualSetupAllowed(fix:Fix?,now:Long,navigating:Boolean,confirmed:Boolean):Boolean{
    if(navigating||!confirmed)return false
    if(fix?.usable(now)==true){val speed=fix.speedKmh;if(speed!=null&&(!speed.isFinite()||speed>1f||speed<0f))return false}
    return true
}
data class MediaClock(val position:Long,val duration:Long,val observedAt:Long,val playing:Boolean,val rate:Float){
    fun positionAt(now:Long):Long?{
        if(position<0||duration<=0)return null
        val delta=(now-observedAt).coerceIn(0,300000)
        val estimate=position.toDouble()+if(playing&&rate.isFinite())delta*rate.toDouble() else 0.0
        return estimate.coerceIn(0.0,duration.toDouble()).toLong()
    }
}
