package com.lumaos.launcher.data

import android.content.Context
import com.lumaos.launcher.core.Coordinates
import com.lumaos.launcher.core.Destination
import com.lumaos.launcher.core.RecentDestinationsPolicy
import org.json.JSONArray
import org.json.JSONObject

/** Lightweight SharedPreferences store for up to 10 user-selected recent destinations. */
class RecentDestinationsStore(context: Context) {
    private val prefs = context.getSharedPreferences("luma_recents", Context.MODE_PRIVATE)

    fun load(): List<Destination> {
        val raw = prefs.getString("items", null) ?: return emptyList()
        return runCatching {
            val arr = JSONArray(raw)
            buildList {
                for (i in 0 until minOf(arr.length(), RecentDestinationsPolicy.MAX_RECENTS)) {
                    val o = arr.optJSONObject(i) ?: continue
                    val name = o.optString("name").trim()
                    if (name.isBlank()) continue
                    val lat = o.optDouble("lat", Double.NaN)
                    val lon = o.optDouble("lon", Double.NaN)
                    val point = runCatching { Coordinates(lat, lon) }.getOrNull() ?: continue
                    add(Destination(name, o.optString("address").trim(), point))
                }
            }
        }.getOrDefault(emptyList())
    }

    fun record(destination: Destination): List<Destination> {
        val updated = RecentDestinationsPolicy.record(load(), destination)
        val arr = JSONArray()
        updated.forEach { d ->
            arr.put(
                JSONObject()
                    .put("name", d.name)
                    .put("address", d.address)
                    .put("lat", d.point.lat)
                    .put("lon", d.point.lon)
            )
        }
        prefs.edit().putString("items", arr.toString()).apply()
        return updated
    }

    fun clear(): List<Destination> {
        prefs.edit().remove("items").apply()
        return emptyList()
    }
}
