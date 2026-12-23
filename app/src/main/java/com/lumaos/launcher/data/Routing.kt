package com.lumaos.launcher.data
import com.lumaos.launcher.BuildConfig
import com.lumaos.launcher.core.*
import kotlinx.coroutines.*
import org.json.JSONArray
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder

// Development endpoints, subject to fair-use limits and provider approval before distribution.
class Routing(private val offline:OfflineAssets?=null) {
    private class HttpFailure(val status:Int):Exception("Routing HTTP $status")
    suspend fun route(from:Coordinates,to:Destination,options:RouteOptions=RouteOptions()):DrivingRoute=routes(from,to,options,false).first()
    suspend fun routes(from:Coordinates,to:Destination,options:RouteOptions,alternatives:Boolean=true):List<DrivingRoute> = withContext(Dispatchers.IO){
        if(offline?.state?.value?.graphEnabled==true){
            return@withContext listOf(offline?.route(from,to,options)?:error("No route within imported graph"))
        }
        try{valhalla(from,to,options,alternatives)}catch(e:CancellationException){throw e}catch(e:Exception){
            currentCoroutineContext().ensureActive()
            if(e is HttpFailure && e.status in 400..499)throw e
            if(options.avoidTolls||options.avoidHighways)throw e // fallback profile cannot promise equivalent costing
            EventLog.record("ROUTE","fallback=osrm")
            osrm(from,to,alternatives)
        }
    }
    private suspend fun request(url:String):JSONObject{
        val callContext=currentCoroutineContext()
        callContext.ensureActive()
        val c=URL(url).openConnection() as HttpURLConnection
        try{
            c.connectTimeout=12000;c.readTimeout=20000
            c.setRequestProperty("User-Agent","LumaOS/${BuildConfig.VERSION_NAME} (github.com/2022Brave/LumaOS)")
            c.setRequestProperty("Accept","application/json")
            val code=c.responseCode
            callContext.ensureActive()
            if(code!=200)throw HttpFailure(code)
            val body=c.inputStream.bufferedReader().use{reader->
                val buffer=CharArray(8192);val result=StringBuilder()
                while(true){callContext.ensureActive();val n=reader.read(buffer);if(n<0)break;require(result.length+n<=12_000_000);result.append(buffer,0,n)}
                result.toString()
            }
            callContext.ensureActive()
            return JSONObject(body)
        }finally{c.disconnect()}
    }
    private suspend fun valhalla(from:Coordinates,to:Destination,options:RouteOptions,alternatives:Boolean):List<DrivingRoute>{
        fun location(c:Coordinates)=JSONObject().put("lat",c.lat).put("lon",c.lon)
        val query=JSONObject().put("locations",JSONArray().put(location(from)).put(location(to.point)))
            .put("costing","auto").put("units","kilometers").put("shape_format","polyline6")
            .put("alternates",if(alternatives)2 else 0)
            .put("costing_options",JSONObject().put("auto",JSONObject().apply{
                if(options.avoidTolls)put("use_tolls",0.0)
                if(options.avoidHighways)put("use_highways",0.0)
            }))
        val root=request("https://valhalla1.openstreetmap.de/route?json="+URLEncoder.encode(query.toString(),"UTF-8"))
        val results=mutableListOf(parseTrip(root.getJSONObject("trip"),to))
        val alt=root.optJSONArray("alternates")
        if(alt!=null)for(i in 0 until minOf(2,alt.length())){
            val trip=alt.optJSONObject(i)?.optJSONObject("trip")?:continue
            runCatching{parseTrip(trip,to)}.getOrNull()?.let{results.add(it)}
        }
        return results.distinctBy{it.points}
    }
    internal fun parseTrip(trip:JSONObject,to:Destination):DrivingRoute{
        require(trip.optInt("status",0)==0)
        val legs=trip.getJSONArray("legs");require(legs.length()==1)
        val leg=legs.getJSONObject(0)
        val points=decodePolyline6(leg.getString("shape"))
        val maneuvers=leg.getJSONArray("maneuvers")
        val steps=(0 until maneuvers.length()).map{i->
            val m=maneuvers.getJSONObject(i)
            // Valhalla street_names describes this manoeuvre's road segment; no
            // inferred highway class, reference or speed limit from instruction text.
            val names=m.optJSONArray("street_names")
            val name=names?.let{a->(0 until a.length()).firstNotNullOfOrNull{j->roadText(a.optString(j))}}
            val guidance=valhallaManoeuvre(m.optInt("type",-1).takeIf{it>=0},m.optString("instruction").takeUnless{m.isNull("instruction")}.orEmpty())
            RouteStep(m.getInt("begin_shape_index"),guidance.instruction,m.getDouble("time"),roadName=name,manoeuvre=guidance.glyph)
        }
        val summary=trip.getJSONObject("summary")
        return DrivingRoute(to,points,steps,summary.getDouble("length")*1000,summary.getDouble("time"),"Valhalla")
    }
    private suspend fun osrm(from:Coordinates,to:Destination,alternatives:Boolean):List<DrivingRoute>{
        val root=request("https://routing.openstreetmap.de/routed-car/route/v1/driving/${from.lon},${from.lat};${to.point.lon},${to.point.lat}?steps=true&overview=full&geometries=geojson&alternatives=${if(alternatives)2 else 0}")
        require(root.getString("code")=="Ok")
        val routes=root.getJSONArray("routes")
        require(routes.length()>0)
        val result=mutableListOf(parseOsrm(routes.getJSONObject(0),to))
        for(i in 1 until minOf(3,routes.length()))runCatching{parseOsrm(routes.getJSONObject(i),to)}.getOrNull()?.let{result.add(it)}
        return result.distinctBy{it.points}
    }
    internal fun parseOsrm(r:JSONObject,to:Destination):DrivingRoute{
        val legs=r.getJSONArray("legs");require(legs.length()==1)
        val stepsJson=legs.getJSONObject(0).getJSONArray("steps")
        val points=mutableListOf<Coordinates>();val steps=mutableListOf<RouteStep>()
        for(i in 0 until stepsJson.length()){
            val s=stepsJson.getJSONObject(i);val coords=s.getJSONObject("geometry").getJSONArray("coordinates")
            if(coords.length()==0)continue
            val segment=(0 until coords.length()).map{j->val c=coords.getJSONArray(j);Coordinates(c.getDouble(1),c.getDouble(0))}
            val start=if(points.lastOrNull()==segment.first())points.lastIndex else points.size
            val maneuver=s.getJSONObject("maneuver")
            val name=roadText(s.optString("name").takeUnless{s.isNull("name")});val ref=roadText(s.optString("ref").takeUnless{s.isNull("ref")})
            val guidance=osrmManoeuvre(maneuver.optString("type"),maneuver.optString("modifier"),
                maneuver.optInt("exit",-1).takeIf{it>0},name?:ref)
            steps.add(RouteStep(start,guidance.instruction,s.getDouble("duration"),roadName=name,roadRef=ref,manoeuvre=guidance.glyph))
            points.addAll(if(start<points.size)segment.drop(1) else segment)
            require(points.size<=300000)
        }
        return DrivingRoute(to,points,steps,r.getDouble("distance"),r.getDouble("duration"),"OSRM")
    }
}
