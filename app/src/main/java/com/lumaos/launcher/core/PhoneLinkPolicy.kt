package com.lumaos.launcher.core

/** Data link only. Bluetooth A2DP still carries audio through the factory receiver. */
object PhoneLinkPolicy {
    const val VERSION = 1
    const val MAX_FRAME = 8192
    const val STALE_MS = 12000L
    val commands = setOf("toggle", "previous", "next")
    fun validFrameSize(size:Int) = size in 1..MAX_FRAME
    fun fresh(receivedAt:Long, now:Long) = receivedAt > 0 && now-receivedAt in 0..STALE_MS
    fun acceptsPeer(expected:String, actual:String, bonded:Boolean) =
        bonded && expected.isNotBlank() && expected.equals(actual,ignoreCase=true)
    fun text(value:String,max:Int) = value.filter { it >= ' ' || it == '\n' }.take(max)
}

/** Extract only an explicit Maps search/destination, never a viewport or a guessed route. */
fun sharedMapsSearch(raw:String):String? {
    if(raw.length>4096)return null
    val first=raw.lineSequence().map{it.trim()}.firstOrNull{it.isNotBlank()&&!it.startsWith("http",true)}
    val url=Regex("https://[^\\s]+").find(raw)?.value
    val uri=url?.let{runCatching{java.net.URI(it)}.getOrNull()}
    val host=uri?.host?.lowercase(java.util.Locale.ROOT)
    if(uri!=null && host !in setOf("maps.google.com","www.google.com","google.com","maps.app.goo.gl","goo.gl"))return null
    val query=uri?.rawQuery?.split('&')?.mapNotNull{
        val pair=it.split('=',limit=2)
        if(pair.size==2&&pair[0] in setOf("query","q","destination","daddr"))
            runCatching{java.net.URLDecoder.decode(pair[1],"UTF-8")}.getOrNull() else null
    }?.firstOrNull{it.isNotBlank()}
    return (query?:first)?.let{PhoneLinkPolicy.text(it,180).trim()}?.takeIf{it.length>=3}
}
