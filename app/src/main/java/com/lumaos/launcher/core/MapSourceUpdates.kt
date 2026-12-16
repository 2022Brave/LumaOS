package com.lumaos.launcher.core

/** A native style receives each distinct source payload once, until that style is recreated. */
class MapSourceUpdates{
    private val values=mutableMapOf<String,String>()
    fun changed(source:String,payload:String):Boolean{
        if(values[source]==payload)return false
        values[source]=payload
        return true
    }
    fun clear(){values.clear()}
}
