package com.lumaos.launcher.core

import java.io.Closeable
import java.util.concurrent.CancellationException

/** A single service owns each blocking socket as soon as it is created. A stop
 * racing socket creation closes the late resource rather than leaving I/O alive.
 * Never hold the resource lock while closing or performing socket I/O. */
internal class PhoneLinkResources {
    private val mutex=Any()
    private val resources=LinkedHashSet<Closeable>()
    private var stopped=false

    fun <T:Closeable> own(resource:T):T {
        val accepted=synchronized(mutex){
            if(stopped)false else {resources.add(resource);true}
        }
        if(!accepted){
            runCatching{resource.close()}
            throw CancellationException("Phone Link stopped")
        }
        return resource
    }

    fun release(resource:Closeable){
        if(synchronized(mutex){resources.remove(resource)})runCatching{resource.close()}
    }

    fun closeAttempt()=closeAll(false)
    fun stop()=closeAll(true)

    private fun closeAll(permanent:Boolean){
        val owned=synchronized(mutex){
            if(permanent)stopped=true
            resources.toList().also{resources.clear()}
        }
        owned.forEach{runCatching{it.close()}}
    }
}

/** Replaceable periodic snapshots are not a command queue. Keep only the latest
 * frame while Android's main thread is busy, with at most one posted drain.
 * A separate instance belongs to each connection. */
internal class LatestPhoneSnapshot<T> {
    private var pending:Pair<Long,T>?=null
    private var scheduled=false
    @Volatile var lastReceivedAt=0L
        private set

    @Synchronized fun offer(value:T,receivedAt:Long):Boolean{
        pending=receivedAt to value
        lastReceivedAt=receivedAt
        if(scheduled)return false
        scheduled=true
        return true
    }

    @Synchronized fun take(now:Long):T?{
        val next=pending
        pending=null
        scheduled=false
        return next?.takeIf{PhoneLinkPolicy.freshSnapshot(it.first,now)}?.second
    }
}
