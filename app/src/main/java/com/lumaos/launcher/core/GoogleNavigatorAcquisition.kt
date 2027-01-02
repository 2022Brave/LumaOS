package com.lumaos.launcher.core

/**
 * One Navigator acquisition at a time. Cancellation invalidates the waiting
 * request, not the SDK's outstanding call (which can include its terms UI).
 * A retry replaces the waiting request; it must not open another terms dialog.
 * Main-thread only, just like the SDK Activity callbacks.
 */
class GoogleNavigatorAcquisition {
    data class Completion(val request:Int?)
    private var serial=0L
    private var inFlight:Long?=null
    private var waiting:Int?=null

    /** Non-null ticket means the caller owns the actual SDK acquisition. */
    fun begin(request:Int):Long? {
        waiting=request
        if(inFlight!=null)return null
        return (++serial).also{inFlight=it}
    }

    fun cancel(){waiting=null}

    /** A stale/duplicate callback never consumes the newest request. */
    fun complete(ticket:Long):Completion?{
        if(ticket!=inFlight)return null
        val result=Completion(waiting)
        inFlight=null;waiting=null
        return result
    }
}

/** Internal Android activity-state recovery: no cached route or provider coordinates. */
data class GoogleResumeTarget private constructor(val placeId:String?,val point:Coordinates?,val label:String){
    companion object {
        fun from(id:String?,lat:Double,lon:Double,label:String?):GoogleResumeTarget?{
            if(id!=null){
                if(id.isBlank()||id.length>512||id.any{it.isISOControl()})return null
                return GoogleResumeTarget(id,null,"Selected Google place")
            }
            val point=runCatching{Coordinates(lat,lon)}.getOrNull()?:return null
            val cleanLabel=label.orEmpty().filterNot{it.isISOControl()}.trim().take(100).ifBlank{"Selected location"}
            return GoogleResumeTarget(null,point,cleanLabel)
        }
    }
}
fun googleResumeTarget(id:String?,lat:Double,lon:Double,label:String?)=GoogleResumeTarget.from(id,lat,lon,label)

/** A route request and its listeners belong to one generation. Main thread only. */
internal class GoogleRouteEpoch{
    private var pending:Int?=null
    private var active:Int?=null
    private var guidanceStarted=false
    fun begin(request:Int){pending=request;active=null;guidanceStarted=false}
    fun isPending(request:Int)=pending==request
    fun activate(request:Int):Boolean{
        if(!isPending(request))return false
        pending=null;active=request;return true
    }
    fun isActive(request:Int)=active==request
    /** A calculated route is not guidance; only an explicit confirmation may claim it. */
    fun claimGuidance(request:Int):Boolean{
        if(!isActive(request)||guidanceStarted)return false
        guidanceStarted=true;return true
    }
    fun cancel(){pending=null;active=null;guidanceStarted=false}
}
