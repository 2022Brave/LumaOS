package com.lumaos.launcher.data
import android.content.Context
import android.content.SharedPreferences
import com.lumaos.launcher.core.*
import org.json.JSONObject

/** A destination and its route preferences, never stale geometry or a GPS fix.
 *  Legacy records without preferences use the user's current preferences. */
data class RecoveryRecord(val destination:Destination,val options:RouteOptions?)
class JourneyRecovery(private val prefs:SharedPreferences){
    constructor(context:Context):this(context.getSharedPreferences("luma_journey",Context.MODE_PRIVATE))
    fun read():RecoveryRecord?=runCatching{
        val raw=prefs.getString("destination",null)?:return@runCatching null
        val j=JSONObject(raw)
        val destination=Destination(j.getString("name"),j.optString("address"),Coordinates(j.getDouble("lat"),j.getDouble("lon")))
        val options=if(j.has("avoidTolls")&&j.has("avoidHighways"))
            RouteOptions(j.getBoolean("avoidTolls"),j.getBoolean("avoidHighways")) else null
        RecoveryRecord(destination,options)
    }.getOrNull()
    fun save(d:Destination,options:RouteOptions):Boolean=prefs.edit().putString("destination",
        JSONObject().put("name",d.name).put("address",d.address).put("lat",d.point.lat).put("lon",d.point.lon)
            .put("avoidTolls",options.avoidTolls).put("avoidHighways",options.avoidHighways).toString()).commit()
    fun clear():Boolean=prefs.edit().remove("destination").commit()
}
