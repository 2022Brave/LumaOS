package com.lumaos.launcher.data

import com.lumaos.launcher.BuildConfig
import com.lumaos.launcher.core.*
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder

class Photon {
    suspend fun search(query:String,bias:Coordinates?,osmTag:String?=null,country:String?=null):List<Destination> = withContext(Dispatchers.IO){
        require(query.trim().length>=3)
        val q=URLEncoder.encode(query.trim(),"UTF-8")
        val loc=bias?.let{"&lat=${it.lat}&lon=${it.lon}&zoom=9&location_bias_scale=0.35"}?:""
        val region=country?.takeIf(::validSearchCountry)?.let{"&countrycode="+it.lowercase(java.util.Locale.ROOT)}?:""
        val filter=osmTag?.let{"&osm_tag="+URLEncoder.encode(it,"UTF-8")}?:""
        val connection=URL("https://photon.komoot.io/api/?q=$q&limit=15$loc$filter$region").openConnection() as HttpURLConnection
        try {
            connection.connectTimeout=10000;connection.readTimeout=12000
            connection.setRequestProperty("User-Agent","LumaOS/${BuildConfig.VERSION_NAME} (github.com/2022Brave/LumaOS)")
            if(connection.responseCode!=200) error("Search service unavailable (${connection.responseCode})")
            val raw=connection.inputStream.bufferedReader().use{reader->
                val buf=CharArray(4096);val out=StringBuilder()
                while(true){val n=reader.read(buf);if(n<0)break;require(out.length+n<=1_000_000);out.append(buf,0,n)}
                out.toString()
            }
            val features=JSONObject(raw).getJSONArray("features")
            buildList {
                for(i in 0 until features.length()){
                    val f=features.optJSONObject(i)?:continue
                    val p=f.optJSONObject("properties")?:continue
                    val c=f.optJSONObject("geometry")?.optJSONArray("coordinates")?:continue
                    if(c.length()<2)continue
                    val point=runCatching{Coordinates(c.getDouble(1),c.getDouble(0))}.getOrNull()?:continue
                    val name=p.optString("name").ifBlank{p.optString("street")}
                    if(name.isBlank())continue
                    val address=listOf("housenumber","street","district","city","state","country").map{p.optString(it)}.filter{it.isNotBlank()&&it!=name}.distinct().joinToString(", ")
                    add(Destination(name,address,point))
                }
            }.distinctBy{it.point}.let{if(osmTag==null)rankSearchResults(query,it,bias)else it}
        }finally{connection.disconnect()}
    }
}
