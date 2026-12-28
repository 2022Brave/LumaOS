package com.lumaos.launcher.core

import kotlin.math.max

/**
 * Immutable display-only partition of the provider's original route. The full
 * subdued line and intact upcoming chunks share one static GeoJSON source.
 * Only the intersected chunk is cut as confirmed progress advances.
 * No simplification or synthetic route geometry feeds back into guidance.
 */
class RouteRenderPlan(val route:DrivingRoute, private val maxEdges:Int=128, private val targetChunkCount:Int=2000, checkCancelled:()->Unit={}){
    init{require(maxEdges in 1..4096&&targetChunkCount in 1..2000)}
    data class Chunk(val first:Int,val last:Int,val startM:Double,val endM:Double)
    data class Cut(val firstCompleteChunk:Int,val partial:List<Coordinates>)

    val chunks:List<Chunk> = buildList{
        // Bound both feature count and dynamic vertex count, even for sparse or
        // unusually long routes. Each adjacent feature shares its endpoint.
        val targetM=max(500.0,route.lengthM/targetChunkCount.toDouble())
        var first=0
        for(i in 1 until route.points.size){
            if(i%256==0)checkCancelled()
            if(i-first>=maxEdges||route.cumulative[i]-route.cumulative[first]>=targetM||i==route.points.lastIndex){
                add(Chunk(first,i,route.cumulative[first],route.cumulative[i]))
                first=i
            }
        }
    }

    fun cut(fromM:Double):Cut{
        if(!fromM.isFinite()||fromM<=0.0)return Cut(0,emptyList())
        if(fromM>=route.lengthM)return Cut(chunks.size,emptyList())
        // First chunk whose end is strictly beyond the cut. Zero-length pieces
        // and exact boundaries cannot leave a travelled chunk highlighted.
        var lo=0;var hi=chunks.size
        while(lo<hi){
            val mid=(lo+hi)/2
            if(chunks[mid].endM<=fromM)lo=mid+1 else hi=mid
        }
        val index=lo
        val chunk=chunks[index]
        if(fromM<=chunk.startM)return Cut(index,emptyList())
        // At most maxEdges edges: interpolate only the one intersected segment,
        // handling duplicate vertices and the antimeridian.
        lo=chunk.first;hi=chunk.last
        while(lo+1<hi){
            val mid=(lo+hi)/2
            if(route.cumulative[mid]<=fromM)lo=mid else hi=mid
        }
        val start=route.points[lo]
        val end=route.points[hi]
        val t=((fromM-route.cumulative[lo])/(route.cumulative[hi]-route.cumulative[lo])).coerceIn(0.0,1.0)
        val cut=if(t==0.0)start else Coordinates(
            start.lat+(end.lat-start.lat)*t,
            ((start.lon+wrappedLongitudeDelta(start.lon,end.lon)*t+540)%360)-180
        )
        return Cut(index+1,buildList{add(cut);addAll(route.points.subList(hi,chunk.last+1))})
    }
}

/** Coordinates are validated finite numbers. Stream directly into a builder
 * rather than allocating several JSON objects/arrays for every vertex. */
private fun StringBuilder.lineFeature(points:List<Coordinates>,chunk:Int?){
    append("{\"type\":\"Feature\",\"properties\":{")
    if(chunk!=null)append("\"chunk\":").append(chunk)
    append("},\"geometry\":{\"type\":\"LineString\",\"coordinates\":[")
    points.forEachIndexed{index,p->
        if(index>0)append(',')
        append('[').append(p.lon).append(',').append(p.lat).append(']')
    }
    append("]}}")
}
const val EMPTY_ROUTE_GEOJSON="{\"type\":\"FeatureCollection\",\"features\":[]}"
fun RouteRenderPlan.staticGeoJson(checkCancelled:()->Unit={}):String=buildString{
    append("{\"type\":\"FeatureCollection\",\"features\":[")
    chunks.forEachIndexed{index,chunk->
        checkCancelled()
        if(index>0)append(',')
        lineFeature(route.points.subList(chunk.first,chunk.last+1),index)
    }
    append("]}")
}
fun partialRouteGeoJson(points:List<Coordinates>):String=if(points.size<2)EMPTY_ROUTE_GEOJSON else buildString{
    append("{\"type\":\"FeatureCollection\",\"features\":[")
    lineFeature(points,null)
    append("]}")
}
