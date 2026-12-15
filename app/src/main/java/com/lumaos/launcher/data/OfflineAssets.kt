package com.lumaos.launcher.data
import android.content.Context
import android.net.Uri
import android.util.AtomicFile
import com.lumaos.launcher.core.*
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import org.json.JSONArray
import org.json.JSONObject
import java.io.File

data class OfflineState(val mapPath:String?=null,val mapEnabled:Boolean=false,val graphReady:Boolean=false,val graphEnabled:Boolean=false)
class OfflineAssets private constructor(context:Context){
    private val app=context.applicationContext
    private val prefs=app.getSharedPreferences("luma_offline",0)
    private val directory=File(app.filesDir,"offline").apply{mkdirs()}
    private val mapFile=File(directory,"region.pmtiles")
    private val graphFile=AtomicFile(File(directory,"roads.json"))
    private val _state=MutableStateFlow(OfflineState(mapFile.takeIf{it.exists()}?.absolutePath,prefs.getBoolean("map",false)&&mapFile.exists(),graphFile.baseFile.exists(),prefs.getBoolean("graph",false)&&graphFile.baseFile.exists()))
    val state=_state.asStateFlow()
    @Volatile private var cached:OfflineGraph?=null
    fun useMap(enabled:Boolean){val s=_state.value;val use=enabled&&s.mapPath!=null;prefs.edit().putBoolean("map",use).apply();_state.value=s.copy(mapEnabled=use)}
    fun useGraph(enabled:Boolean){val s=_state.value;val use=enabled&&s.graphReady;prefs.edit().putBoolean("graph",use).apply();_state.value=s.copy(graphEnabled=use)}
    suspend fun importMap(uri:Uri)=withContext(Dispatchers.IO){
        require(!_state.value.mapEnabled){"Disable offline map before replacing it"}
        val temp=File(directory,"map.part");temp.delete()
        try{
            val input=requireNotNull(app.contentResolver.openInputStream(uri))
            input.use{source->temp.outputStream().use{out->
                val buffer=ByteArray(65536);var bytes=0L
                while(true){val n=source.read(buffer);if(n<0)break;bytes+=n;require(bytes<=1_000_000_000L);out.write(buffer,0,n)}
            }}
            require(temp.length()>=127)
            val header=ByteArray(127);temp.inputStream().use{java.io.DataInputStream(it).readFully(header)}
            require(String(header,0,7,Charsets.US_ASCII)=="PMTiles"&&header[7].toInt()==3)
            require(header[99].toInt()==1){"Only PMTiles v3 MVT vector archives are supported"}
            // Rename within private filesystem; existing archive survives failed import.
            android.system.Os.rename(temp.absolutePath,mapFile.absolutePath)
            _state.value=_state.value.copy(mapPath=mapFile.absolutePath)
        }finally{temp.delete()}
    }
    suspend fun importGraph(uri:Uri)=withContext(Dispatchers.IO){
        require(!_state.value.graphEnabled){"Disable offline routing before replacing graph"}
        val raw=requireNotNull(app.contentResolver.openInputStream(uri)).bufferedReader().use{reader->
            val b=CharArray(8192);val out=StringBuilder()
            while(true){val n=reader.read(b);if(n<0)break;require(out.length+n<=16_000_000);out.append(b,0,n)}
            out.toString()
        }
        val graph=parse(raw)
        val stream=graphFile.startWrite()
        try{stream.write(raw.toByteArray(Charsets.UTF_8));graphFile.finishWrite(stream)}catch(e:Exception){graphFile.failWrite(stream);throw e}
        cached=graph;_state.value=_state.value.copy(graphReady=true)
    }
    suspend fun route(from:Coordinates,to:Destination,options:RouteOptions):DrivingRoute?=withContext(Dispatchers.Default){
        if(!_state.value.graphEnabled)return@withContext null
        val graph=cached?:withContext(Dispatchers.IO){parse(String(graphFile.readFully(),Charsets.UTF_8))}.also{cached=it}
        graph.route(from,to,options)
    }
    private fun parse(raw:String):OfflineGraph{
        require(raw.length<=16_000_000)
        val j=JSONObject(raw);require(j.getString("format")=="LumaOS directed roads"&&j.getInt("version")==1)
        val n=j.getJSONArray("nodes");val e=j.getJSONArray("edges");val t=j.getJSONArray("turns")
        require(n.length() in 2..50000&&e.length() in 1..120000&&t.length()==e.length())
        val nodes=(0 until n.length()).map{i->val a=n.getJSONArray(i);Coordinates(a.getDouble(0),a.getDouble(1))}
        val edges=(0 until e.length()).map{i->val a=e.getJSONObject(i);RoadEdge(a.getInt("from"),a.getInt("to"),a.getDouble("seconds"),a.optString("name").take(120),a.getBoolean("toll"),a.getBoolean("highway"),(a.opt("maxspeed_kmh") as? Number)?.toDouble()?.takeIf{it.isFinite()&&it in 5.0..200.0&&it%1.0==0.0}?.toInt())}
        var count=0
        val turns=(0 until t.length()).associateWith{i->
            val a=t.getJSONArray(i);count+=a.length();require(count<=500000)
            (0 until a.length()).map{a.getInt(it)}.toSet()
        }
        return OfflineGraph(nodes,edges,turns)
    }
    companion object{
        @Volatile private var instance:OfflineAssets?=null
        fun get(context:Context):OfflineAssets=instance?:synchronized(this){instance?:OfflineAssets(context).also{instance=it}}
    }
}
