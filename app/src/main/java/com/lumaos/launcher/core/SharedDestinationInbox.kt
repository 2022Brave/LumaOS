package com.lumaos.launcher.core

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow

internal fun normalizedSharedDestination(raw:String):String?{
    val query=raw.trim().replace(Regex("\\s+")," ")
    return query.takeIf{it.length in 3..180&&it.none{c->Character.isISOControl(c)}}
}

/** One ephemeral, explicitly shared destination. Latest valid share wins.
 * Claim the value actually shown; a concurrent newer destination survives. */
internal class SharedDestinationInbox {
    private val pending=MutableStateFlow<String?>(null)
    val value=pending.asStateFlow()

    fun offer(raw:String):Boolean{
        val query=normalizedSharedDestination(raw)?:return false
        pending.value=query
        return true
    }

    fun claim(expected:String):Boolean=pending.compareAndSet(expected,null)
    fun clear(){pending.value=null}
}
