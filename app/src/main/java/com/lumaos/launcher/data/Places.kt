package com.lumaos.launcher.data

import android.content.Context
import androidx.room.*
import com.lumaos.launcher.core.*
import kotlinx.coroutines.flow.Flow
import org.json.JSONArray
import org.json.JSONObject
import java.util.UUID

@Entity(tableName="places", indices=[Index(value=["lat","lon"], unique=true)])
data class SavedPlace(
    @PrimaryKey val id: String = UUID.randomUUID().toString(),
    val name: String, val address: String, val lat: Double, val lon: Double,
    val category: String = "Personal", val icon: String = "bookmark",
    val pinned: Boolean = false, val createdAt: Long = System.currentTimeMillis()
) {
    fun destination()=Destination(name,address,Coordinates(lat,lon))
}
@Dao interface PlaceDao {
    @Query("SELECT * FROM places ORDER BY pinned DESC, name COLLATE NOCASE, id") fun observe(): Flow<List<SavedPlace>>
    @Query("SELECT * FROM places ORDER BY id") suspend fun all():List<SavedPlace>
    @Query("SELECT * FROM places WHERE lat=:lat AND lon=:lon LIMIT 1") suspend fun find(lat:Double,lon:Double):SavedPlace?
    @Insert(onConflict=OnConflictStrategy.IGNORE) suspend fun insert(place:SavedPlace):Long
    @Update(onConflict=OnConflictStrategy.ABORT) suspend fun update(place:SavedPlace):Int
    @Delete suspend fun delete(place:SavedPlace)
}
@Database(entities=[SavedPlace::class],version=1,exportSchema=true)
abstract class LumaDatabase:RoomDatabase(){
    abstract fun places():PlaceDao
    companion object {
        @Volatile private var instance:LumaDatabase?=null
        fun get(context:Context):LumaDatabase=instance?:synchronized(this){
            instance?:Room.databaseBuilder(context.applicationContext,LumaDatabase::class.java,"luma-places.db").build().also{instance=it}
        }
    }
}
class PlaceRepository(private val context:Context) {
    private val db=LumaDatabase.get(context)
    val places=db.places().observe()
    suspend fun save(d:Destination, name:String, category:String):Boolean {
        require(name.isNotBlank())
        val p=SavedPlace(name=name.trim(),address=d.address,lat=d.point.lat,lon=d.point.lon,category=category.trim().ifBlank{"Personal"})
        return db.places().insert(p)!=-1L
    }
    suspend fun rename(p:SavedPlace,name:String,category:String){require(name.isNotBlank());db.places().update(p.copy(name=name.trim(),category=category.trim().ifBlank{"Personal"}))}
    suspend fun pin(p:SavedPlace){db.places().update(p.copy(pinned=!p.pinned))}
    suspend fun remove(p:SavedPlace){db.places().delete(p)}
    suspend fun exportJson():String=PlaceBackup.encode(db.places().all())
    suspend fun importJson(raw:String):Pair<Int,Int>{
        val records=PlaceBackup.decode(raw)
        return db.withTransaction{
            var added=0
            for(p in records)if(db.places().insert(p)!=-1L)added++
            added to records.size-added
        }
    }
    suspend fun migrateLegacy(){
        val marker=context.getSharedPreferences("luma_migrations",Context.MODE_PRIVATE)
        if(marker.getBoolean("places_v1_imported",false))return
        val old=context.getSharedPreferences("launcher",Context.MODE_PRIVATE)
        val records=mutableListOf<Pair<JSONObject,String?>>()
        for(key in listOf("nav_home","nav_work")){
            val raw=old.getString(key,null)
            if(!raw.isNullOrBlank()) runCatching{JSONObject(raw)}.getOrNull()?.let{records.add(it to if(key=="nav_home")"Home" else "Work")}
        }
        val list=runCatching{JSONArray(old.getString("nav_favs","[]"))}.getOrNull()
        if(list!=null) for(i in 0 until list.length()) list.optJSONObject(i)?.let{records.add(it to null)}
        db.withTransaction{
            for((obj,label) in records){
                val point=runCatching{Coordinates(obj.optDouble("la",Double.NaN),obj.optDouble("lo",Double.NaN))}.getOrNull()?:continue
                val name=label?:obj.optString("n")
                if(name.isBlank())continue
                val id=UUID.nameUUIDFromBytes(("legacy:"+point.lat+":"+point.lon).toByteArray(Charsets.UTF_8)).toString()
                db.places().insert(SavedPlace(id=id,name=name,address=obj.optString("s"),lat=point.lat,lon=point.lon,pinned=label!=null))
            }
        }
        check(marker.edit().putBoolean("places_v1_imported",true).commit())
        // Never delete or overwrite old records. No destructive Room migration.
    }
}
