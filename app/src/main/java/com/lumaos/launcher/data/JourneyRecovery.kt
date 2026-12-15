package com.lumaos.launcher.data
import android.content.Context
import com.lumaos.launcher.core.*
import org.json.JSONObject

/** Only destination is retained; stale route and progress must never resume automatically. */
class JourneyRecovery(context:Context){
    private val prefs=context.getSharedPreferences("luma_journey",Context.MODE_PRIVATE)
    fun read():Destination?=runCatching{
        val raw=prefs.getString("destination",null)?:return@runCatching null
        val j=JSONObject(raw)
        Destination(j.getString("name"),j.optString("address"),Coordinates(j.getDouble("lat"),j.getDouble("lon")))
    }.getOrNull()
    fun save(d:Destination):Boolean=prefs.edit().putString("destination",JSONObject().put("name",d.name).put("address",d.address).put("lat",d.point.lat).put("lon",d.point.lon).toString()).commit()
    fun clear():Boolean=prefs.edit().remove("destination").commit()
}
