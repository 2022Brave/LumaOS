package com.lumaos.launcher.core

/** No cached, future, imprecise or duplicate GPS fixes may advance guidance. */
internal fun openFixUsable(lat:Double,lon:Double,accuracy:Float,fixNanos:Long,nowNanos:Long):Boolean=
    lat.isFinite()&&lat in -90.0..90.0&&lon.isFinite()&&lon in -180.0..180.0&&
        accuracy.isFinite()&&accuracy in 0f..50f&&fixNanos>0&&nowNanos>=fixNanos&&nowNanos-fixNanos<=10_000_000_000L

/** Reject duplicate/out-of-order fixes even after an inaccurate newer fix cleared the
 * usable sample. A future timestamp never advances the receipt watermark. */
internal fun openGpsStampNew(stampNanos:Long,lastSeenNanos:Long,nowNanos:Long):Boolean=
    stampNanos>0&&stampNanos>lastSeenNanos&&stampNanos<=nowNanos

/** A preview is not a live route. Recalculate after two minutes or more than
 * 100 m of departure from its request origin; never auto-start the replacement. */
internal fun openPreviewCurrent(nowMs:Long,createdMs:Long,displacementMetres:Float?):Boolean=
    createdMs>0&&nowMs>=createdMs&&nowMs-createdMs<=120_000L&&
        displacementMetres!=null&&displacementMetres.isFinite()&&displacementMetres in 0f..100f

/** Only synthesize bounded provider text while an actually trusted fix is current. */
internal fun openVoiceEligible(ready:Boolean,muted:Boolean,text:String,nowMs:Long,deadlineMs:Long):Boolean=
    ready&&!muted&&text.isNotBlank()&&text.length<=1024&&nowMs>=0&&deadlineMs>0&&nowMs<=deadlineMs

/** Only text entered/shared explicitly by the user, or an explicitly selected open provider result. */
internal fun externalDestination(raw:String):String?=raw.trim().takeIf{it.length in 1..256&&it.none{c->c.isISOControl()}}

/** A personal field endpoint is not a production SLA. Never automatically substitute other routing hosts. */
internal const val OPEN_ROUTE_ENDPOINT="https://valhalla1.openstreetmap.de/route"
internal const val OPEN_SEARCH_ENDPOINT="https://photon.komoot.io/api/"
internal const val OPEN_MAP_STYLE="https://tiles.openfreemap.org/styles/liberty"
internal const val OPEN_MAP_DARK_STYLE="https://tiles.openfreemap.org/styles/dark"

/** Guidance must correspond to a recent raw fix that the SDK actually processed.
 * Location.elapsedRealtimeNanos is checked independently before calling this. */
internal fun openSdkFixCurrent(fixWallMs:Long?,sdkWallMs:Long?):Boolean=
    fixWallMs!=null&&sdkWallMs!=null&&fixWallMs>0&&sdkWallMs>0&&
        sdkWallMs<=fixWallMs&&(fixWallMs-sdkWallMs)<=3_500L

/** Bound retry even if the vehicle stops after a failed request. A new off-route event
 * must first respect the 20 s cooldown; a stationary failure can retry after 60 s. */
internal fun openRerouteAllowed(now:Long,lastAttempt:Long,movedMetres:Float?,busy:Boolean):Boolean=
    !busy&&now>=lastAttempt&&now-lastAttempt>=20_000L&&
        (movedMetres==null||(movedMetres.isFinite()&&movedMetres>=60f)||now-lastAttempt>=60_000L)

internal enum class OpenGuidancePhase { IDLE, STARTING, GUIDING, GPS_WAIT, OFF_ROUTE, REROUTING, ARRIVED, FAILED }
internal data class OpenGuidanceSnapshot(
    val phase:OpenGuidancePhase=OpenGuidancePhase.IDLE,
    val destination:String="",
    val instruction:String?=null,
    val secondary:String?=null,
    val nextDistanceM:Double?=null,
    val remainingM:Double?=null,
    val remainingSeconds:Double?=null,
    val muted:Boolean=false,
    val voiceAvailable:Boolean=false,
    val status:String?=null,
    val direction:OpenManeuverDirection=OpenManeuverDirection.UNKNOWN,
    val fixDeadlineElapsedMs:Long=0L,
    val terminalEvent:String?=null,
    val voiceInterrupted:Boolean=false
){
    val active:Boolean get()=phase in setOf(OpenGuidancePhase.STARTING,OpenGuidancePhase.GUIDING,
        OpenGuidancePhase.GPS_WAIT,OpenGuidancePhase.OFF_ROUTE,OpenGuidancePhase.REROUTING)
    val trusted:Boolean get()=phase==OpenGuidancePhase.GUIDING
    fun trustedAt(now:Long)=trusted&&fixDeadlineElapsedMs>0&&now in 0..fixDeadlineElapsedMs
    fun terminalMessage():String?=when(phase){
        OpenGuidancePhase.ARRIVED->status?.takeIf{it.isNotBlank()}?:"Arrived"
        OpenGuidancePhase.FAILED->status?.takeIf{it.isNotBlank()}?:"Guidance ended. Preview a new route."
        else->null
    }
}

/** Only provider-reported modifiers, not inferred turn text or synthetic arrows. */
internal enum class OpenManeuverDirection { UNKNOWN, STRAIGHT, LEFT, RIGHT, SLIGHT_LEFT, SLIGHT_RIGHT, SHARP_LEFT, SHARP_RIGHT, U_TURN }
internal fun openManeuverDirection(modifier:String?,type:String?=null):OpenManeuverDirection=when{
    type in setOf("ROUNDABOUT","ROTARY","ROUNDABOUT_TURN","EXIT_ROUNDABOUT","EXIT_ROTARY","ARRIVE","NOTIFICATION")->OpenManeuverDirection.UNKNOWN
    else->when(modifier){
    "STRAIGHT"->OpenManeuverDirection.STRAIGHT
    "LEFT"->OpenManeuverDirection.LEFT
    "RIGHT"->OpenManeuverDirection.RIGHT
    "SLIGHT_LEFT"->OpenManeuverDirection.SLIGHT_LEFT
    "SLIGHT_RIGHT"->OpenManeuverDirection.SLIGHT_RIGHT
    "SHARP_LEFT"->OpenManeuverDirection.SHARP_LEFT
    "SHARP_RIGHT"->OpenManeuverDirection.SHARP_RIGHT
    "UTURN","U_TURN"->OpenManeuverDirection.U_TURN
    else->OpenManeuverDirection.UNKNOWN
    }
}
internal fun openDirectionSymbol(direction:OpenManeuverDirection):String?=when(direction){
    OpenManeuverDirection.STRAIGHT->"↑"
    OpenManeuverDirection.LEFT->"←"
    OpenManeuverDirection.RIGHT->"→"
    OpenManeuverDirection.SLIGHT_LEFT->"↖"
    OpenManeuverDirection.SLIGHT_RIGHT->"↗"
    OpenManeuverDirection.SHARP_LEFT->"↙"
    OpenManeuverDirection.SHARP_RIGHT->"↘"
    OpenManeuverDirection.U_TURN->"↶"
    OpenManeuverDirection.UNKNOWN->null
}

/** Process-local presentation channel. No route geometry, coordinates, or persisted trip. */
internal object OpenGuidanceBridge{
    private val mutable=kotlinx.coroutines.flow.MutableStateFlow(OpenGuidanceSnapshot())
    val state:kotlinx.coroutines.flow.StateFlow<OpenGuidanceSnapshot> = mutable
    fun publish(snapshot:OpenGuidanceSnapshot){
        // Ephemeral token identifies a terminal event even across recreation or consecutive
        // failed trips. No trip/destination identifiers or persistent history.
        mutable.value=if(snapshot.terminalMessage()!=null)
            snapshot.copy(terminalEvent=java.util.UUID.randomUUID().toString()) else snapshot.copy(terminalEvent=null)
    }
}
