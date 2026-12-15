package com.lumaos.launcher.data
import com.lumaos.launcher.core.*
import kotlinx.coroutines.*
import org.json.JSONArray
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder

// Development endpoints, subject to fair-use limits and provider approval before distribution.
class Routing {
    private class HttpFailure(val status:Int):Exception("Routing HTTP $status")
    suspend fun route(from:Coordinates,to:Destination):DrivingRoute=withContext(Dispatchers.IO){
        try{valhalla(from,to)}catch(e:CancellationException){throw e}catch(e:Exception){
            if(e is HttpFailure && e.status in 400..499)throw e
            osrm(from,to)
        }
    }
    private fun request(url:String):JSONObject{
        val c=URL(url).openConnection() as HttpURLConnection
        try{
            c.connectTimeout=12000;c.readTimeout=20000
            c.setRequestProperty("User-Agent","LumaOS/2.0-development (github.com/2022Brave/LumaOS)")
            c.setRequestProperty("Accept","application/json")
            val code=c.responseCode;if(code!=200)throw HttpFailure(code)
            val body=c.inputStream.bufferedReader().use{reader->
                val buffer=CharArray(8192);val result=StringBuilder()
                while(true){val n=reader.read(buffer);if(n<0)break;require(result.length+n<=12_000_000);result.append(buffer,0,n)}
                result.toString()
            }
            return JSONObject(body)
        }finally{c.disconnect()}
    }
    private fun valhalla(from:Coordinates,to:Destination):DrivingRoute{
        fun location(c:Coordinates)=JSONObject().put("lat",c.lat).put("lon",c.lon)
        val query=JSONObject().put("locations",JSONArray().put(location(from)).put(location(to.point)))
            .put("costing","auto").put("units","kilometers").put("shape_format","polyline6")
        val root=request("https://valhalla1.openstreetmap.de/route?json="+URLEncoder.encode(query.toString(),"UTF-8"))
        val trip=root.getJSONObject("trip")
        require(trip.optInt("status",0)==0)
        val legs=trip.getJSONArray("legs");require(legs.length()==1)
        val leg=legs.getJSONObject(0)
        val points=decodePolyline6(leg.getString("shape"))
        val maneuvers=leg.getJSONArray("maneuvers")
        val steps=(0 until maneuvers.length()).map{i->val m=maneuvers.getJSONObject(i);RouteStep(m.getInt("begin_shape_index"),m.optString("instruction").ifBlank{"Continue"},m.getDouble("time"))}
        val summary=trip.getJSONObject("summary")
        return DrivingRoute(to,points,steps,summary.getDouble("length")*1000,summary.getDouble("time"),"Valhalla")
    }
    private fun osrm(from:Coordinates,to:Destination):DrivingRoute{
        val root=request("https://routing.openstreetmap.de/routed-car/route/v1/driving/${from.lon},${from.lat};${to.point.lon},${to.point.lat}?steps=true&overview=full&geometries=geojson")
        require(root.getString("code")=="Ok")
        val r=root.getJSONArray("routes").getJSONObject(0)
        val legs=r.getJSONArray("legs");require(legs.length()==1)
        val stepsJson=legs.getJSONObject(0).getJSONArray("steps")
        val points=mutableListOf<Coordinates>();val steps=mutableListOf<RouteStep>()
        for(i in 0 until stepsJson.length()){
            val s=stepsJson.getJSONObject(i);val coords=s.getJSONObject("geometry").getJSONArray("coordinates")
            if(coords.length()==0)continue
            val segment=(0 until coords.length()).map{j->val c=coords.getJSONArray(j);Coordinates(c.getDouble(1),c.getDouble(0))}
            val start=if(points.lastOrNull()==segment.first())points.lastIndex else points.size
            val maneuver=s.getJSONObject("maneuver");val type=maneuver.optString("type");val modifier=maneuver.optString("modifier")
            val instruction=when(type){"depart"->"Start driving";"arrive"->"Arrive at destination";"roundabout","rotary"->"At roundabout, take exit ${maneuver.optInt("exit",1)}";"turn"->"Turn $modifier";"merge"->"Merge $modifier";"fork"->"Keep $modifier";"on ramp","off ramp"->"Take ramp $modifier";else->"Continue $modifier"}
            steps.add(RouteStep(start,(instruction+" "+s.optString("name")).trim(),s.getDouble("duration")))
            points.addAll(if(start<points.size)segment.drop(1) else segment)
            require(points.size<=300000)
        }
        return DrivingRoute(to,points,steps,r.getDouble("distance"),r.getDouble("duration"),"OSRM")
    }
}
