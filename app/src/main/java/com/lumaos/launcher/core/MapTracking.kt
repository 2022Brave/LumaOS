package com.lumaos.launcher.core
import kotlin.math.*

/** Presentation-only policy. It never feeds back into GPS, routing, speed or ETA. */
data class CameraTarget(val point:Coordinates,val bearing:Double)
fun reliableHeading(fix:Fix?):Double?=fix?.bearing?.toDouble()?.takeIf{it.isFinite()&&(fix.speedKmh?:0f)>=15f}?.let{((it%360)+360)%360}
// Show a directional vehicle only when heading and position accuracy support it.
fun vehicleMarkerHeading(fix:Fix?):Double?=fix?.takeIf{it.accuracyM.isFinite()&&it.accuracyM in 0f..25f}?.let(::reliableHeading)
fun blendHeading(previous:Double,next:Double,amount:Double):Double{
    val delta=((next-previous+540)%360)-180
    return ((previous+delta*amount.coerceIn(0.0,1.0))%360+360)%360
}
class MapTracking{
    private var previous:CameraTarget?=null
    fun reset(){previous=null}
    fun update(fix:Fix?,headingUp:Boolean):CameraTarget?{
        if(fix==null){reset();return null}
        val old=previous
        val heading=reliableHeading(fix)
        val bearing=if(!headingUp)0.0 else if(heading!=null){if(old==null)heading else blendHeading(old.bearing,heading,.65)}else old?.bearing?:0.0
        val stationary=fix.speedKmh?.let{it.isFinite()&&it in 0f..3f}==true
        val point=if(old!=null&&stationary&&distance(old.point,fix.point)<=min(12.0,max(4.0,fix.accuracyM.toDouble()*.55)))old.point else fix.point
        val next=CameraTarget(point,bearing)
        previous=next
        return if(old==next)null else next
    }
}
/** Short geodesic offset for an actual heading indicator, not a projected future position. */
fun offsetPoint(point:Coordinates,heading:Double,meters:Double):Coordinates{
    val d=meters/6371000.0;val a=Math.toRadians(heading)
    val lat=Math.toRadians(point.lat);val lon=Math.toRadians(point.lon)
    val resultLat=asin((sin(lat)*cos(d)+cos(lat)*sin(d)*cos(a)).coerceIn(-1.0,1.0))
    val resultLon=lon+atan2(sin(a)*sin(d)*cos(lat),cos(d)-sin(lat)*sin(resultLat))
    return Coordinates(Math.toDegrees(resultLat),((Math.toDegrees(resultLon)+540)%360)-180)
}
enum class ManoeuvreGlyph{LEFT,RIGHT,STRAIGHT,UTURN,ROUNDABOUT,ARRIVAL,UNKNOWN}
/** Conservative English-only presentation hint. Unrecognized instructions retain text only. */
fun manoeuvreGlyph(instruction:String):ManoeuvreGlyph{
    val s=instruction.trim().lowercase(java.util.Locale.ROOT)
    return when{
        s.startsWith("arrive")||s.startsWith("you have arrived")->ManoeuvreGlyph.ARRIVAL
        s.startsWith("make a u-turn")||s.startsWith("u-turn")||s.startsWith("make a u turn")->ManoeuvreGlyph.UTURN
        s.startsWith("at the roundabout")||s.startsWith("at roundabout")||s.startsWith("enter the roundabout")->ManoeuvreGlyph.ROUNDABOUT
        Regex("^(turn|keep|bear|merge|slight) (slight |sharp )?left\\b").containsMatchIn(s)->ManoeuvreGlyph.LEFT
        Regex("^(turn|keep|bear|merge|slight) (slight |sharp )?right\\b").containsMatchIn(s)->ManoeuvreGlyph.RIGHT
        s.startsWith("continue straight")||s.startsWith("go straight")->ManoeuvreGlyph.STRAIGHT
        else->ManoeuvreGlyph.UNKNOWN
    }
}

/** Camera perspective only; independent from route guidance and GPS data. */
fun preferredMapTilt(perspective:Boolean):Double=if(perspective)45.0 else 0.0

/** In-memory viewport only. Never use this as a GPS fix or feed it into guidance. */
data class MapViewport(val point:Coordinates,val zoom:Double,val bearing:Double=0.0,val tilt:Double=0.0)
class MapViewportMemory{
    var last:MapViewport?=null
        private set
    fun remember(point:Coordinates,zoom:Double,bearing:Double,tilt:Double){
        // Ignore an uninitialized world camera; it must not erase a known street viewport.
        if(zoom.isFinite()&&zoom>=3.0&&zoom<=24.0&&bearing.isFinite()&&tilt.isFinite())
            last=MapViewport(point,zoom,bearing,tilt)
    }
    fun initial(fix:Fix?,route:DrivingRoute?):MapViewport?=
        last?:fix?.let{MapViewport(it.point,15.5)}?:route?.points?.firstOrNull()?.let{MapViewport(it,13.0)}
}
