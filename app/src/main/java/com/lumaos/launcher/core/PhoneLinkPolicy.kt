package com.lumaos.launcher.core

/** Data link only. Bluetooth A2DP still carries audio through the factory receiver. */
object PhoneLinkPolicy {
    const val VERSION = 1
    const val MAX_FRAME = 8192
    const val STALE_MS = 12000L
    const val SNAPSHOT_STALE_MS = 4000L
    val commands = setOf("toggle", "previous", "next")
    fun supportsMediaCommand(action:String,explicitKeys:Boolean)=action in commands||(explicitKeys&&action in setOf("play","pause"))
    fun validFrameSize(size:Int) = size in 1..MAX_FRAME
    fun fresh(receivedAt:Long, now:Long) = receivedAt > 0 && now-receivedAt in 0..STALE_MS
    fun freshSnapshot(receivedAt:Long,now:Long)=receivedAt>0&&now-receivedAt in 0..SNAPSHOT_STALE_MS
    fun acceptsPeer(expected:String, actual:String, bonded:Boolean) =
        bonded && expected.isNotBlank() && expected.equals(actual,ignoreCase=true)
    fun text(value:String,max:Int) = value.filter { it >= ' ' || it == '\n' }.take(max)
}

/** Accept only HTTPS Google Maps URLs; never treat viewport as the destination. */
fun validLinkClock(position:Long,duration:Long)=duration in 1..604800000L&&position in 0..duration

fun phoneReconnectDelay(attempt:Int)= (1000L shl attempt.coerceIn(0,4)).coerceAtMost(15000L)

fun mapsShareUri(raw:String):java.net.URI?{
    if(raw.length>4096)return null
    val url=Regex("https://[^\\s]+",RegexOption.IGNORE_CASE).find(raw)?.value?:return null
    return trustedMapsUri(url)
}
fun trustedMapsUri(url:String):java.net.URI?{
    val uri=runCatching{java.net.URI(url)}.getOrNull()?:return null
    val host=uri.host?.lowercase(java.util.Locale.ROOT)
    if(!uri.scheme.equals("https",true)||uri.userInfo!=null||uri.port !in setOf(-1,443))return null
    val path=uri.path.orEmpty()
    val okay=when(host){
        "maps.app.goo.gl"->path.length>1
        "goo.gl"->path.startsWith("/maps/")
        "maps.google.com"->true
        "google.com","www.google.com"->path=="/maps"||path.startsWith("/maps/")
        else->false
    }
    return uri.takeIf{okay}
}
fun isShortMapsShare(uri:java.net.URI)=uri.host.equals("maps.app.goo.gl",true)||uri.host.equals("goo.gl",true)
fun explicitSharedCoordinates(raw:String):Coordinates?{
    val match=Regex("""^\s*([+-]?\d+(?:\.\d+)?)\s*,\s*([+-]?\d+(?:\.\d+)?)\s*$""").matchEntire(raw)?:return null
    return runCatching{Coordinates(match.groupValues[1].toDouble(),match.groupValues[2].toDouble())}.getOrNull()
}
private fun sharedText(raw:String)=PhoneLinkPolicy.text(raw,180).trim().takeIf{it.length>=3&&!it.startsWith("http",true)}
private fun decodeShare(raw:String,path:Boolean=false)=runCatching{
    java.net.URLDecoder.decode(if(path)raw.replace("+","%2B") else raw,"UTF-8")
}.getOrNull()
fun sharedMapsSearch(raw:String):String? {
    if(raw.length>4096)return null
    val hasUrl=Regex("https?://",RegexOption.IGNORE_CASE).containsMatchIn(raw)
    val uri=mapsShareUri(raw)
    if(hasUrl&&uri==null)return null
    val first=raw.lineSequence().map{it.trim()}.firstOrNull{it.isNotBlank()&&!it.startsWith("http",true)}
    if(uri==null)return first?.let(::sharedText)
    val query=uri.rawQuery.orEmpty().split('&').mapNotNull{
        val pair=it.split('=',limit=2)
        if(pair.size==2)decodeShare(pair[1])?.let{v->pair[0] to v}else null
    }.toMap()
    for(key in listOf("destination","daddr","query","q"))query[key]?.let(::sharedText)?.let{return it}
    // Only /place/name, /search/query and /dir/origin/destination segments explicitly name a target.
    // @lat,lon is a camera position and data= is opaque Google state, not a coordinate API.
    val parts=uri.rawPath.orEmpty().split('/');val maps=parts.indexOf("maps")
    if(maps>=0){
        val kind=parts.getOrNull(maps+1)
        val tail=parts.drop(maps+2).takeWhile{rawPart->val part=decodeShare(rawPart,path=true).orEmpty();!part.startsWith("@")&&!part.startsWith("data=")}
        val rawTarget=when(kind){
            "place","search"->tail.firstOrNull()
            "dir"->tail.drop(1).lastOrNull{it.isNotBlank()}
            else->null
        }
        // Google uses plus as space in these human-readable path slugs.
        rawTarget?.let{decodeShare(it)}?.let(::sharedText)?.let{return it}
    }
    // A shared accompanying place name is allowed; an opaque URL alone is not a place.
    return first?.let(::sharedText)
}

/** MediaSession queues may be large; send a small window around the current track. */
const val LINK_QUEUE_LIMIT=12
fun linkQueueWindow(size:Int,activeIndex:Int):IntRange {
    val count=size.coerceIn(0,100)
    val start=if(activeIndex in 0 until count)(activeIndex-3).coerceIn(0,(count-LINK_QUEUE_LIMIT).coerceAtLeast(0)) else 0
    return start until minOf(count,start+LINK_QUEUE_LIMIT)
}
fun validAdvancedLinkCommand(action:String,session:Long,content:Long,value:Long)=
    session>=0&&content>0&&when(action){
        "seek"->value in 0..604800000L
        "queue"->value!=-1L
        else->false
    }
enum class LinkRetryDecision { RETRY, RADIO_OFF, PERMISSION_REVOKED, DEVICE_UNPAIRED, NO_ADAPTER, STATUS_UNAVAILABLE;
    val retryable get()=this==RETRY||this==RADIO_OFF||this==STATUS_UNAVAILABLE
}
fun linkRetryDecision(permission:Boolean,adapterAvailable:Boolean,radioEnabled:Boolean?,bonded:Boolean?):LinkRetryDecision=when{
    !permission->LinkRetryDecision.PERMISSION_REVOKED
    !adapterAvailable->LinkRetryDecision.NO_ADAPTER
    radioEnabled==null->LinkRetryDecision.STATUS_UNAVAILABLE
    !radioEnabled->LinkRetryDecision.RADIO_OFF
    bonded==null->LinkRetryDecision.STATUS_UNAVAILABLE
    !bonded->LinkRetryDecision.DEVICE_UNPAIRED
    else->LinkRetryDecision.RETRY
}
/** A stable session resets the retry penalty; brief handshake loops do not. */
fun linkFailureCount(previous:Int,connectedMs:Long):Int=if(connectedMs>=20000L)1 else (previous.coerceIn(0,4)+1).coerceAtMost(4)
