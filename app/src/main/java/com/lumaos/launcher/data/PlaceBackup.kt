package com.lumaos.launcher.data
import com.lumaos.launcher.core.Coordinates
import org.json.JSONArray
import org.json.JSONObject
import java.util.UUID
object PlaceBackup {
    const val MAX_CHARS=8_000_000
    fun encode(places:List<SavedPlace>):String{
        val records=JSONArray()
        for(p in places)records.put(JSONObject().put("id",p.id).put("name",p.name).put("address",p.address).put("lat",p.lat).put("lon",p.lon).put("category",p.category).put("icon",p.icon).put("pinned",p.pinned).put("createdAt",p.createdAt))
        return JSONObject().put("format","LumaOS Saved Places").put("version",1).put("places",records).toString(2)
    }
    fun decode(raw:String):List<SavedPlace>{
        require(raw.length<=MAX_CHARS)
        val j=JSONObject(raw);require(j.getString("format")=="LumaOS Saved Places"&&j.getInt("version")==1)
        val a=j.getJSONArray("places");require(a.length()<=20000)
        return (0 until a.length()).map{i->
            val o=a.getJSONObject(i);val point=Coordinates(o.getDouble("lat"),o.getDouble("lon"))
            val name=o.getString("name").trim();val address=o.getString("address");val category=o.getString("category")
            val icon=o.optString("icon","bookmark");val id=o.getString("id")
            require(name.isNotBlank()&&name.length<=250&&address.length<=2000&&category.length<=150&&icon.length<=80)
            require(UUID.fromString(id).toString().equals(id,true))
            SavedPlace(id,name,address,point.lat,point.lon,category,icon,o.getBoolean("pinned"),o.getLong("createdAt").also{require(it>=0)})
        }
    }
}
