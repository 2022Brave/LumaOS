package com.lumaos.launcher.data

import com.lumaos.launcher.core.*
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.net.HttpURLConnection
import java.net.URI

/** Only user-requested redirects, HTTPS and known Google Maps hosts; never browse arbitrary URLs. */
suspend fun resolveSharedMap(raw:String):String?=withContext(Dispatchers.IO){
    var current=mapsShareUri(raw)?:return@withContext null
    repeat(5){
        if(!isShortMapsShare(current)){
            sharedMapsSearch(current.toString())?.let{return@withContext it}
            // An opaque Google URL can redirect to a canonical Maps URL.
        }
        val c=current.toURL().openConnection() as HttpURLConnection
        try{
            c.instanceFollowRedirects=false;c.connectTimeout=5000;c.readTimeout=5000
            c.setRequestProperty("User-Agent","LumaOS destination share")
            val status=c.responseCode
            if(status !in setOf(301,302,303,307,308))return@withContext sharedMapsSearch(current.toString())
            val location=c.getHeaderField("Location")?:return@withContext null
            val resolved=runCatching{current.resolve(URI(location)).toString()}.getOrNull()?:return@withContext null
            current=trustedMapsUri(resolved)?:return@withContext null
        }finally{c.disconnect()}
    }
    sharedMapsSearch(current.toString())
}
