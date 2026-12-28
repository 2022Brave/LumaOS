package com.lumaos.launcher.core

import org.junit.Assert.*
import org.junit.Test

class RouteRenderPlanTest{
    private val start=Coordinates(30.0,78.0)
    private fun route(points:List<Coordinates>)=DrivingRoute(
        Destination("End","",points.last()),points,listOf(RouteStep(0,"Depart",500.0)),
        points.zipWithNext().sumOf{(a,b)->distance(a,b)}.coerceAtLeast(1.0),500.0,"fixture"
    )
    private fun dense(count:Int=4000)=route((0..count).map{offsetPoint(start,0.0,it*2.0)})

    @Test fun chunksCoverExactProviderGeometryAndBoundThePartialSource(){
        val r=dense();val plan=RouteRenderPlan(r)
        assertEquals(0,plan.chunks.first().first)
        assertEquals(r.points.lastIndex,plan.chunks.last().last)
        assertTrue(plan.chunks.zipWithNext().all{(a,b)->a.last==b.first})
        assertTrue(plan.chunks.all{it.last-it.first<=128})
        for(cut in listOf(1.0,500.0,1250.4,r.lengthM-1.0)){
            val result=plan.cut(cut)
            assertTrue(result.partial.size<=129)
            val points=buildList{
                addAll(result.partial)
                plan.chunks.drop(result.firstCompleteChunk).forEach{chunk->
                    val next=r.points.subList(chunk.first,chunk.last+1)
                    addAll(if(lastOrNull()==next.first())next.drop(1)else next)
                }
            }
            val expected=remainingRoutePoints(r,cut)
            assertEquals(expected.size,points.size)
            assertEquals(0.0,distance(expected.first(),points.first()),.01)
            assertEquals(expected.drop(1),points.drop(1))
            assertEquals(r.points.last(),points.last())
        }
    }
    @Test fun boundariesHideTravelledChunksWithoutAnEmptyGap(){
        val plan=RouteRenderPlan(dense())
        assertEquals(RouteRenderPlan.Cut(0,emptyList()),plan.cut(0.0))
        val first=plan.chunks.first()
        assertEquals(RouteRenderPlan.Cut(1,emptyList()),plan.cut(first.endM))
        val inside=plan.cut(first.endM-0.5)
        assertEquals(1,inside.firstCompleteChunk)
        assertEquals(plan.route.points[first.last],inside.partial.last())
        assertEquals(RouteRenderPlan.Cut(plan.chunks.size,emptyList()),plan.cut(plan.route.lengthM))
    }
    @Test fun sparseEdgesAndDuplicateVerticesStayValid(){
        val a=Coordinates(0.0,179.99);val b=Coordinates(0.0,-179.99)
        val r=route(listOf(a,a,b,b,Coordinates(0.01,-179.99)))
        val plan=RouteRenderPlan(r)
        val cut=plan.cut(r.cumulative[2]/2)
        assertEquals(2,cut.partial.size)
        assertTrue(kotlin.math.abs(cut.partial.first().lon)>179.999)
        assertEquals(b,cut.partial.last())
        val after=plan.cut(r.cumulative[2])
        assertTrue(after.partial.isEmpty())
        assertTrue(after.firstCompleteChunk<plan.chunks.size)
    }
    @Test fun oneStaticPayloadAndSmallHeadPayload(){
        val r=dense(20000);val plan=RouteRenderPlan(r)
        val static=plan.staticGeoJson()
        assertEquals(plan.chunks.size,Regex("\"chunk\":").findAll(static).count())
        val head=partialRouteGeoJson(plan.cut(41.0).partial)
        assertTrue(head.length<static.length/50)
        assertEquals(EMPTY_ROUTE_GEOJSON,partialRouteGeoJson(plan.cut(r.lengthM).partial))
        assertTrue(static.startsWith("{\"type\":\"FeatureCollection\",\"features\":["))
        assertTrue(static.endsWith("]}"))
    }
    @Test fun googleOverlayUsesBoundedStaticChunksAndPreservesEveryVertex(){
        val r=dense(20000)
        val plan=RouteRenderPlan(r,maxEdges=2048,targetChunkCount=48)
        assertTrue(plan.chunks.size<=60)
        assertTrue(plan.chunks.all{it.last-it.first<=2048})
        for(m in listOf(1.0,1234.0,10000.5,r.lengthM-1)){
            val cut=plan.cut(m)
            assertTrue(cut.partial.size<=2049)
            val actual=buildList{
                addAll(cut.partial)
                plan.chunks.drop(cut.firstCompleteChunk).forEach{chunk->
                    val tail=r.points.subList(chunk.first,chunk.last+1)
                    addAll(if(lastOrNull()==tail.first())tail.drop(1)else tail)
                }
            }
            val expected=remainingRoutePoints(r,m)
            assertEquals(expected.size,actual.size)
            assertEquals(0.0,distance(expected.first(),actual.first()),.01)
            assertEquals(expected.drop(1),actual.drop(1))
            assertEquals(r.points.last(),actual.last())
        }
    }
    @Test fun longStaticBuildCooperativelyCancels(){
        val r=dense()
        var checks=0
        try{
            RouteRenderPlan(r){if(++checks==2)throw IllegalStateException("Cancelled")}
            fail("Expected cancellation")
        }catch(e:IllegalStateException){assertEquals("Cancelled",e.message)}
        checks=0
        try{
            RouteRenderPlan(r).staticGeoJson{if(++checks==2)throw IllegalStateException("Cancelled")}
            fail("Expected cancellation")
        }catch(e:IllegalStateException){assertEquals("Cancelled",e.message)}
    }
}
