package com.lumaos.launcher.data

import android.content.Context
import com.lumaos.launcher.core.LocalTrip
import org.json.JSONArray
import org.json.JSONObject

/** Bounded private summaries; no coordinates, routes, cloud sync or ECU data. */
class LocalTripStore(context:Context){
    private val prefs=context.applicationContext.getSharedPreferences("local_trip_history_v1",Context.MODE_PRIVATE)
    fun entries():List<LocalTrip> = runCatching{
        val array=JSONArray(prefs.getString("summaries","[]"))
        require(array.length()<=100)
        List(array.length()){i->array.getJSONObject(i).let{
            LocalTrip(it.getString("id"),it.getLong("start"),it.getLong("moving"),it.getLong("crawl"),it.getLong("stop"),it.getLong("unknown"),it.getDouble("metres"))
        }}.filter{it.valid()}.distinctBy{it.id}
    }.getOrDefault(emptyList())
    fun save(entries:List<LocalTrip>){
        val array=JSONArray()
        entries.filter{it.valid()}.distinctBy{it.id}.take(100).forEach{t->
            array.put(JSONObject().put("id",t.id).put("start",t.startedAtMs).put("moving",t.movingMs).put("crawl",t.crawlingMs).put("stop",t.stoppedMs).put("unknown",t.unknownMs).put("metres",t.estimatedMetres))
        }
        prefs.edit().putString("summaries",array.toString()).apply()
    }
}
