package com.lumaos.launcher.data
import com.lumaos.launcher.core.Coordinates
import org.json.JSONArray
import org.json.JSONObject
import java.util.UUID
data class LegacyImport(val records:List<SavedPlace>,val invalid:Int)
object LegacyPlaces{
    fun parse(home:String?,work:String?,favorites:String?):LegacyImport{
        val records=mutableListOf<SavedPlace>();var invalid=0
        fun add(obj:JSONObject,label:String?){
            val point=runCatching{Coordinates(obj.optDouble("la",Double.NaN),obj.optDouble("lo",Double.NaN))}.getOrNull()
            val name=label?:obj.optString("n").trim()
            if(point==null||name.isBlank()){invalid++;return}
            val id=UUID.nameUUIDFromBytes(("legacy:"+point.lat+":"+point.lon).toByteArray(Charsets.UTF_8)).toString()
            records.add(SavedPlace(id=id,name=name,address=obj.optString("s"),lat=point.lat,lon=point.lon,category=label?:"Personal",pinned=true))
        }
        listOf(home to "Home",work to "Work").forEach{(raw,label)->
            if(!raw.isNullOrBlank()){
                val obj=runCatching{JSONObject(raw)}.getOrNull()
                if(obj==null)invalid++ else add(obj,label)
            }
        }
        if(!favorites.isNullOrBlank()){
            val list=runCatching{JSONArray(favorites)}.getOrNull()
            if(list==null)invalid++ else for(i in 0 until list.length()){
                val obj=list.optJSONObject(i)
                if(obj==null)invalid++ else add(obj,null)
            }
        }
        return LegacyImport(records.distinctBy{it.lat to it.lon},invalid)
    }
}
