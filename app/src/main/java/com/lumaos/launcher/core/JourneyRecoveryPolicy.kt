package com.lumaos.launcher.core

/**
 * Bounded retry policy for rebuilding a persisted journey after Android has
 * recreated the navigation service. The persisted record contains only the
 * destination and route preferences; a fresh measured fix is always required.
 */
class JourneyRecoveryGate(
    private val baseDelayMs:Long=30_000L,
    private val maxDelayMs:Long=240_000L
){
    private var requested=false
    val pending:Boolean get()=requested
    private var inFlight=false
    private var failures=0
    private var nextEligibleMs=0L

    fun request(){requested=true}

    fun shouldAttempt(
        hasRecord:Boolean,
        hasRoute:Boolean,
        serviceActive:Boolean,
        externalActive:Boolean,
        fix:Fix?,
        now:Long
    ):Boolean=requested&&hasRecord&&!hasRoute&&serviceActive&&!externalActive&&!inFlight&&
        now>=nextEligibleMs&&fix?.usable(now)==true

    fun started(){inFlight=true}

    fun finished(now:Long,success:Boolean){
        inFlight=false
        if(success){requested=false;failures=0;nextEligibleMs=0L;return}
        failures=(failures+1).coerceAtMost(4)
        nextEligibleMs=now+(baseDelayMs*(1L shl (failures-1))).coerceAtMost(maxDelayMs)
    }

    fun cancel(){requested=false;inFlight=false;failures=0;nextEligibleMs=0L}
}
