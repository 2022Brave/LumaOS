package com.lumaos.launcher.core

import kotlin.math.*

/** Only provider-supplied text is used. Bound and normalize it for driver-facing UI. */
fun roadText(raw:String?):String?=raw?.replace(Regex("[\\p{Cntrl}\\p{Cf}]")," ")?.replace(Regex("\\s+")," ")?.trim()?.take(80)?.takeIf{it.isNotBlank()}

/** Display only: cap native GeoJSON updates at 5 m intervals. The bright section must not begin behind the confirmed match. This does not advance navigation progress. */
fun routeRenderDistance(route:DrivingRoute?,progress:Progress?):Double{
    if(route==null||progress==null)return 0.0
    if(progress.arrived)return route.lengthM
    val along=progress.alongM.takeIf{it.isFinite()}?.coerceIn(0.0,route.lengthM)?:0.0
    if(along<=0.0||route.lengthM-along<=5.0)return along
    return (ceil(along/5.0)*5.0).coerceAtMost(route.lengthM)
}

/** Geometry of the remaining planned route. No location inference or change to navigation. */
fun remainingRoutePoints(route:DrivingRoute?,fromM:Double):List<Coordinates>{
    route?:return emptyList()
    if(!fromM.isFinite()||fromM<=0.0)return route.points
    if(fromM>=route.lengthM)return emptyList()
    val exact=route.cumulative.binarySearch(fromM)
    val i=(if(exact>=0)exact else -exact-2).coerceIn(0,route.points.lastIndex-1)
    val a=route.points[i];val b=route.points[i+1]
    val span=route.cumulative[i+1]-route.cumulative[i]
    if(span<=0.0)return route.points.subList(i,route.points.size)
    val t=((fromM-route.cumulative[i])/span).coerceIn(0.0,1.0)
    val delta=((b.lon-a.lon+540)%360)-180
    val cut=Coordinates(a.lat+(b.lat-a.lat)*t,((a.lon+delta*t+540)%360)-180)
    return buildList{add(cut);addAll(route.points.subList(i+1,route.points.size))}
}
