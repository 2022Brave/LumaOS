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
/** Retain a measured course briefly across one missing callback, but never
 * indefinitely while moving or through GPS/accuracy loss. Stationary vehicles
 * keep their last known orientation without inventing a new heading. */
class HeadingTracking(private val movingGraceMs:Long=4000L,private val blendAmount:Double=.70){
    private var previous:Double?=null
    private var measuredAt:Long?=null
    fun reset(){previous=null;measuredAt=null}
    fun update(fix:Fix?):Double?{
        if(fix==null||!fix.accuracyM.isFinite()||fix.accuracyM !in 0f..25f){reset();return null}
        val measured=vehicleMarkerHeading(fix)
        if(measured!=null){
            val next=previous?.let{blendHeading(it,measured,blendAmount)}?:measured
            previous=next;measuredAt=fix.receivedAtMs
            return next
        }
        val stationary=fix.speedKmh?.let{it.isFinite()&&it in 0f..3f}==true
        if(stationary)return previous
        val last=measuredAt
        if(previous!=null&&last!=null&&fix.receivedAtMs-last in 0L..movingGraceMs)return previous
        reset();return null
    }
}

class MapTracking{
    private var previous:CameraTarget?=null
    private val headingTracking=HeadingTracking(blendAmount=.65)
    fun reset(){previous=null;headingTracking.reset()}
    fun update(fix:Fix?,headingUp:Boolean,force:Boolean=false):CameraTarget?{
        if(fix==null){reset();return null}
        val old=previous
        val reliablePosition=fix.accuracyM.isFinite()&&fix.accuracyM in 0f..25f
        // A weak position cannot rotate the camera. Keep the prior view while
        // the marker becomes neutral; valid moving fixes still expire stale course.
        val heading=if(reliablePosition)headingTracking.update(fix) else null
        val bearing=when{
            !headingUp->0.0
            !reliablePosition->old?.bearing?:0.0
            else->heading?:0.0
        }
        val stationary=fix.speedKmh?.let{it.isFinite()&&it in 0f..3f}==true
        val point=if(old!=null&&stationary&&distance(old.point,fix.point)<=min(12.0,max(4.0,fix.accuracyM.toDouble()*.55)))old.point else fix.point
        val next=CameraTarget(point,bearing)
        // Accumulate tiny camera changes against the last dispatched target rather
        // than repeatedly submitting near-identical native camera transactions.
        if(!force&&old!=null&&distance(old.point,next.point)<1.25&&angularDifference(old.bearing,next.bearing)<1.5)return null
        previous=next
        return next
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
enum class ManoeuvreGlyph{LEFT,RIGHT,SLIGHT_LEFT,SLIGHT_RIGHT,SHARP_LEFT,SHARP_RIGHT,STRAIGHT,UTURN,ROUNDABOUT,ARRIVAL,UNKNOWN}
/** Conservative English-only presentation hint. Unrecognized instructions retain text only. */
fun manoeuvreGlyph(instruction:String):ManoeuvreGlyph{
    // Provider notification titles sometimes prepend an explicit manoeuvre distance.
    // Strip only a recognized distance prefix; do not infer direction from a road name.
    val s=instruction.trim().lowercase(java.util.Locale.ROOT)
        .replaceFirst(Regex("""^(?:in\s+)?\d+(?:[.,]\d+)?\s*(?:kilometers|kilometres|meters|metres|km|mi|ft|m)\s*[,·:–—-]?\s+"""),"")
    return when{
        s.startsWith("arrive")||s.startsWith("you have arrived")->ManoeuvreGlyph.ARRIVAL
        s.startsWith("make a u-turn")||s.startsWith("u-turn")||s.startsWith("make a u turn")||s.startsWith("take a u-turn")->ManoeuvreGlyph.UTURN
        s.startsWith("at the roundabout")||s.startsWith("at roundabout")||s.startsWith("enter the roundabout")||s.startsWith("exit the roundabout")->ManoeuvreGlyph.ROUNDABOUT
        Regex("^(turn |take the (?:ramp|exit) |keep |stay |bear |merge )?sharp left\\b").containsMatchIn(s)->ManoeuvreGlyph.SHARP_LEFT
        Regex("^(turn |take the (?:ramp|exit) |keep |stay |bear |merge )?sharp right\\b").containsMatchIn(s)->ManoeuvreGlyph.SHARP_RIGHT
        Regex("^(turn |take the (?:ramp|exit) |keep |stay |bear |merge )?slight(?:ly)? left\\b").containsMatchIn(s)->ManoeuvreGlyph.SLIGHT_LEFT
        Regex("^(turn |take the (?:ramp|exit) |keep |stay |bear |merge )?slight(?:ly)? right\\b").containsMatchIn(s)->ManoeuvreGlyph.SLIGHT_RIGHT
        Regex("^(turn|keep|stay|bear|merge|slight|take the (?:ramp|exit)) left\\b").containsMatchIn(s)->ManoeuvreGlyph.LEFT
        Regex("^(turn|keep|stay|bear|merge|slight|take the (?:ramp|exit)) right\\b").containsMatchIn(s)->ManoeuvreGlyph.RIGHT
        s.startsWith("continue straight")||s.startsWith("go straight")||s.startsWith("head straight")||s.startsWith("take the flyover straight")->ManoeuvreGlyph.STRAIGHT
        else->ManoeuvreGlyph.UNKNOWN
    }
}

/** Gentle, bounded camera zoom adjustment from measured speed; respects user zoom baseline. */
fun speedAwareZoom(baseZoom:Double,speedKmh:Float?):Double{
    if(!baseZoom.isFinite())return 15.5
    val clamped=baseZoom.coerceIn(11.0,19.0)
    val speed=speedKmh?.takeIf{it.isFinite()&&it>=0f}?:return clamped
    val delta=when{
        speed>=100f->-1.2
        speed>=80f->-0.8
        speed>=60f->-0.4
        else->0.0
    }
    return (clamped+delta).coerceIn(12.5,19.0)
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

/** Camera framing only: the GPS marker and route coordinates remain at their measured positions. */
fun forwardCameraPoint(target:CameraTarget,fix:Fix?,headingUp:Boolean,zoom:Double,viewportHeightPx:Int):Coordinates{
    val bearing=vehicleMarkerHeading(fix)?:return target.point
    if(!headingUp||!zoom.isFinite()||zoom<12.0||viewportHeightPx<160)return target.point
    val metersPerPixel=156543.03392*cos(Math.toRadians(target.point.lat))/2.0.pow(zoom.coerceIn(12.0,22.0))
    val ahead=(metersPerPixel*viewportHeightPx*.17).coerceIn(0.0,150.0)
    return offsetPoint(target.point,bearing,ahead)
}
/** Style identifiers vary between OpenFreeMap releases. Only recolor actual road line layers. */
fun readableRoadColor(id:String):String?{
    val name=id.lowercase(java.util.Locale.ROOT)
    if(!listOf("highway","road","street","motorway","transportation").any{name.contains(it)})return null
    if(listOf("label","name","rail","path","pedestrian","cycle","track","construction","ferry").any{name.contains(it)})return null
    if(name.contains("casing")||name.contains("outline"))return "#29343D"
    return if(listOf("motorway","trunk","primary","major").any{name.contains(it)})"#8B969E" else "#58666F"
}

/** Presentation-only stationary jitter filter. Loss of a valid fix clears immediately. */
class MarkerTracking{
    private var previous:Coordinates?=null
    fun update(fix:Fix?):Coordinates?{
        if(fix==null){previous=null;return null}
        val stationary=fix.speedKmh?.let{it.isFinite()&&it in 0f..3f}==true
        val old=previous
        val next=if(old!=null&&stationary&&distance(old,fix.point)<=min(8.0,max(2.0,fix.accuracyM.toDouble()*.35)))old else fix.point
        previous=next
        return next
    }
}

/** Existing provider text layers only. Do not force collision overlap or invent names. */
fun readableLabelColor(id:String):String?{
    val name=id.lowercase(java.util.Locale.ROOT)
    if(listOf("water","shield","housenumber","house_number").any{name.contains(it)})return null
    return when{
        listOf("road","street","highway","transportation","motorway").any{name.contains(it)}->"#E1E8ED"
        listOf("place","poi","landmark","park").any{name.contains(it)}->"#C4D0D8"
        else->null
    }
}
