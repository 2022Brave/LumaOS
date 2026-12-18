package com.lumaos.launcher

import androidx.test.ext.junit.runners.AndroidJUnit4
import com.lumaos.launcher.core.*
import org.json.JSONObject
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class RouteGeoJsonTest{
    @Test fun chunkFeaturesAndPartialHeadAreValidGeoJson(){
        val start=Coordinates(28.5,77.3)
        val points=(0..300).map{offsetPoint(start,0.0,it*10.0)}
        val route=DrivingRoute(Destination("End","",points.last()),points,listOf(RouteStep(0,"Depart",100.0)),3000.0,100.0,"fixture")
        val plan=RouteRenderPlan(route)
        val data=JSONObject(plan.staticGeoJson())
        assertEquals("FeatureCollection",data.getString("type"))
        val features=data.getJSONArray("features")
        assertEquals(plan.chunks.size,features.length())
        for(i in 0 until features.length()){
            val feature=features.getJSONObject(i)
            assertEquals(i,feature.getJSONObject("properties").getInt("chunk"))
            val geometry=feature.getJSONObject("geometry")
            assertEquals("LineString",geometry.getString("type"))
            val vertices=geometry.getJSONArray("coordinates")
            val chunk=plan.chunks[i]
            assertEquals(chunk.last-chunk.first+1,vertices.length())
            assertEquals(points[chunk.first].lon,vertices.getJSONArray(0).getDouble(0),0.0)
            assertEquals(points[chunk.last].lat,vertices.getJSONArray(vertices.length()-1).getDouble(1),0.0)
        }
        val cut=plan.cut(35.0)
        val partial=JSONObject(partialRouteGeoJson(cut.partial)).getJSONArray("features").getJSONObject(0)
        assertFalse(partial.getJSONObject("properties").has("chunk"))
        assertEquals(cut.partial.size,partial.getJSONObject("geometry").getJSONArray("coordinates").length())
        assertEquals(0,JSONObject(partialRouteGeoJson(plan.cut(route.lengthM).partial)).getJSONArray("features").length())
    }
}
