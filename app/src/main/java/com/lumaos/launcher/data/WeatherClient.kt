package com.lumaos.launcher.data
import com.lumaos.launcher.BuildConfig
import com.lumaos.launcher.core.*
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL

data class WeatherReading(val point:Coordinates,val temperature:Double,val code:Int,val receivedAt:Long,val visibilityM:Double?=null,val usAqi:Int?=null)
class WeatherClient {
    suspend fun current(point:Coordinates):WeatherReading=withContext(Dispatchers.IO){
        val grid=weatherGrid(point)
        val c=URL("https://api.open-meteo.com/v1/forecast?latitude=${grid.lat}&longitude=${grid.lon}&current=temperature_2m,weather_code,visibility&temperature_unit=celsius").openConnection() as HttpURLConnection
        val weather=try{
            c.connectTimeout=10000;c.readTimeout=12000;c.setRequestProperty("User-Agent","LumaOS/${BuildConfig.VERSION_NAME} (github.com/2022Brave/LumaOS)")
            require(c.responseCode==200)
            val raw=c.inputStream.bufferedReader().use{reader->
                val b=CharArray(2048);val out=StringBuilder()
                while(true){val n=reader.read(b);if(n<0)break;require(out.length+n<=64000);out.append(b,0,n)}
                out.toString()
            }
            val current=JSONObject(raw).getJSONObject("current")
            val t=current.getDouble("temperature_2m");require(t.isFinite()&&t in -100.0..80.0)
            WeatherReading(grid,t,current.getInt("weather_code"),System.currentTimeMillis(),current.optDouble("visibility").takeIf{it.isFinite()&&it>=0})
        }finally{c.disconnect()}
        // AQI is a separate optional model endpoint. A failed air-quality lookup must
        // never erase the valid forecast or delay the first weather display indefinitely.
        val aqi=runCatching{
            val air=URL("https://air-quality-api.open-meteo.com/v1/air-quality?latitude=${grid.lat}&longitude=${grid.lon}&current=us_aqi").openConnection() as HttpURLConnection
            try {
                air.connectTimeout=5000;air.readTimeout=5000
                require(air.responseCode==200)
                val raw=air.inputStream.bufferedReader().use{reader->
                    val buffer=CharArray(2048);val out=StringBuilder()
                    while(true){val n=reader.read(buffer);if(n<0)break;require(out.length+n<=64000);out.append(buffer,0,n)};out.toString()
                }
                JSONObject(raw).getJSONObject("current").optInt("us_aqi",-1).takeIf{it in 0..500}
            }finally{air.disconnect()}
        }.getOrNull()
        weather.copy(usAqi=aqi)
    }
}
