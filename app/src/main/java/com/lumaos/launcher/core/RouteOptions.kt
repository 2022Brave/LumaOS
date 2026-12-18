package com.lumaos.launcher.core
import kotlin.math.*

data class RouteOptions(val avoidTolls:Boolean=false,val avoidHighways:Boolean=false)
enum class PitKind(val label:String,val query:String,val tag:String){
    FUEL("Fuel","fuel station","amenity:fuel"),
    COFFEE("Coffee","cafe","amenity:cafe"),
    FOOD("Food","restaurant","amenity:restaurant"),
    PARKING("Parking","parking","amenity:parking")
}
data class PitCandidate(val destination:Destination,val aheadM:Double,val straightLineFromRouteM:Double)
object PitSearch {
    private const val MAX_OFFSET_M=4000.0
    private const val LOOK_AHEAD_M=30000.0

    /** Bias a nearby upcoming point, not a point hours away on a long journey. */
    fun anchor(route:DrivingRoute,along:Double):Coordinates {
        val start=along.takeIf{it.isFinite()}?.coerceIn(0.0,route.lengthM)?:0.0
        val target=start+min(5000.0,(route.lengthM-start)/3.0)
        if(target>=route.lengthM)return route.points.last()
        val i=segmentAt(route,target)
        val a=route.points[i];val b=route.points[i+1]
        val span=route.cumulative[i+1]-route.cumulative[i]
        if(span<=0.0)return a
        val t=((target-route.cumulative[i])/span).coerceIn(0.0,1.0)
        return Coordinates(a.lat+(b.lat-a.lat)*t,((a.lon+wrappedLongitudeDelta(a.lon,b.lon)*t+540)%360)-180)
    }
    private fun segmentAt(route:DrivingRoute,metres:Double):Int{
        val i=route.cumulative.binarySearch(metres)
        return (if(i>=0)i else -i-2).coerceIn(0,route.points.lastIndex-1)
    }

    /** Inspect nearby passed geometry as well, so a place behind the car isn't
     *  mislabeled as ahead merely because it is close to the beginning of the
     *  remaining line. Bound the scan for lengthy highway trips. */
    fun rank(route:DrivingRoute,along:Double,candidates:List<Destination>):List<PitCandidate>{
        if(!along.isFinite()||along>=route.lengthM)return emptyList()
        val start=along.coerceAtLeast(0.0)
        val from=(start-MAX_OFFSET_M).coerceAtLeast(0.0)
        val end=min(route.lengthM,start+LOOK_AHEAD_M)
        val first=segmentAt(route,from)
        return candidates.mapNotNull{d->
            val scale=111195.0*cos(Math.toRadians(d.point.lat))
            var best=Double.POSITIVE_INFINITY;var at=0.0
            for(i in first until route.points.lastIndex){
                if(route.cumulative[i]>end)break
                val a=route.points[i];val b=route.points[i+1]
                val ax=wrappedLongitudeDelta(d.point.lon,a.lon)*scale;val ay=(a.lat-d.point.lat)*111195
                val dx=wrappedLongitudeDelta(a.lon,b.lon)*scale;val dy=(b.lat-a.lat)*111195
                val length=route.cumulative[i+1]-route.cumulative[i]
                if(length<0.01)continue
                // Do not clip a projection to "ahead": that would admit a place
                // which is actually behind the progress point on this segment.
                val t=(-(ax*dx+ay*dy)/(dx*dx+dy*dy).coerceAtLeast(1e-9)).coerceIn(0.0,1.0)
                val cross=hypot(ax+dx*t,ay+dy*t)
                if(cross<best){best=cross;at=route.cumulative[i]+t*length}
            }
            if(best<=MAX_OFFSET_M && at in start..end)PitCandidate(d,at-start,best) else null
        }.distinctBy{it.destination.point}.sortedBy{it.straightLineFromRouteM+it.aheadM*0.10}.take(10)
    }

    /** Rebase displayed distances as the vehicle moves; never offer a passed result. */
    fun advance(candidates:List<PitCandidate>,travelledM:Double):List<PitCandidate>{
        if(!travelledM.isFinite()||travelledM<0.0)return emptyList()
        if(travelledM==0.0)return candidates
        return candidates.mapNotNull{candidate->
            val ahead=candidate.aheadM-travelledM
            if(ahead>=0.0)candidate.copy(aheadM=ahead)else null
        }
    }
}
