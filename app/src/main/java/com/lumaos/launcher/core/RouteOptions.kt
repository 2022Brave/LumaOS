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
    fun anchor(route:DrivingRoute,along:Double):Coordinates {
        val target=along+(route.lengthM-along).coerceAtLeast(0.0)/3
        val i=route.cumulative.indexOfFirst{it>=target}.takeIf{it>=0}?:route.points.lastIndex
        return route.points[i]
    }
    fun rank(route:DrivingRoute,along:Double,candidates:List<Destination>):List<PitCandidate>{
        return candidates.mapNotNull{d->
            val scale=111195.0*cos(Math.toRadians(d.point.lat))
            var best=Double.POSITIVE_INFINITY;var at=0.0
            for(i in 0 until route.points.lastIndex){
                if(route.cumulative[i+1]<along)continue
                val a=route.points[i];val b=route.points[i+1]
                val ax=(a.lon-d.point.lon)*scale;val ay=(a.lat-d.point.lat)*111195
                val dx=(b.lon-a.lon)*scale;val dy=(b.lat-a.lat)*111195
                val length=route.cumulative[i+1]-route.cumulative[i]
                if(length<0.01)continue
                val lower=((along-route.cumulative[i])/length).coerceIn(0.0,1.0)
                val t=(-(ax*dx+ay*dy)/(dx*dx+dy*dy).coerceAtLeast(1e-9)).coerceIn(lower,1.0)
                val cross=hypot(ax+dx*t,ay+dy*t)
                if(cross<best){best=cross;at=route.cumulative[i]+t*length}
            }
            if(best<=4000 && at>=along)PitCandidate(d,at-along,best) else null
        }.distinctBy{it.destination.point}.sortedBy{it.straightLineFromRouteM+it.aheadM*0.10}.take(10)
    }
}
