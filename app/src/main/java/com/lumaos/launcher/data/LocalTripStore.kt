package com.lumaos.launcher.data

import android.content.Context
import com.lumaos.launcher.core.*
import org.json.JSONArray
import org.json.JSONObject

/** Bounded private summaries and optional relative traces; no absolute coordinates or cloud sync. */
class LocalTripStore(context:Context){
    private val prefs=context.applicationContext.getSharedPreferences("local_trip_history_v1",Context.MODE_PRIVATE)
    fun entries():List<LocalTrip> = runCatching{
        val array=JSONArray(prefs.getString("summaries","[]"))
        require(array.length()<=100)
        List(array.length()){i->array.getJSONObject(i).let{
            LocalTrip(it.getString("id"),it.getLong("start"),it.getLong("moving"),it.getLong("crawl"),it.getLong("stop"),it.getLong("unknown"),it.getDouble("metres"),readTrace(it),readMotion(it))
        }}.let(::boundedLocalTrips)
    }.getOrDefault(emptyList())
    private fun readTrace(entry:JSONObject):TripTrace?=runCatching{
        val trace=entry.optJSONObject("relativeTrace")?:return null
        val p=trace.getJSONArray("points")
        require(p.length() in 2..512)
        TripTrace(List(p.length()){i->p.getJSONArray(i).let{TripTracePoint(it.getLong(0),it.getDouble(1),it.getDouble(2),it.getBoolean(3))}},trace.optBoolean("partial",false)).takeIf{it.valid()}
    }.getOrNull()
    private fun readMotion(entry:JSONObject):RoadMotionSummary?=runCatching{
        val m=entry.optJSONObject("motionSummary")?:return null
        RoadMotionSummary(m.getLong("observed"),m.getDouble("rms"),m.getDouble("peak"),m.getInt("impulses"),m.getDouble("baseline")).takeIf{it.valid()}
    }.getOrNull()
    fun save(entries:List<LocalTrip>){
        val array=JSONArray()
        boundedLocalTrips(entries).forEach{t->
            val entry=JSONObject().put("id",t.id).put("start",t.startedAtMs).put("moving",t.movingMs).put("crawl",t.crawlingMs).put("stop",t.stoppedMs).put("unknown",t.unknownMs).put("metres",t.estimatedMetres)
            t.trace?.let{trace->
                val points=JSONArray();trace.points.forEach{p->points.put(JSONArray().put(p.elapsedMs).put(p.eastM).put(p.northM).put(p.breakBefore))}
                entry.put("relativeTrace",JSONObject().put("points",points).put("partial",trace.truncated))
            }
            t.motion?.takeIf{it.valid()}?.let{m->entry.put("motionSummary",JSONObject().put("observed",m.observedMs).put("rms",m.rmsMps2).put("peak",m.peakMps2).put("impulses",m.impulses).put("baseline",m.baselineRmsMps2))}
            array.put(entry)
        }
        prefs.edit().putString("summaries",array.toString()).apply()
    }
}
