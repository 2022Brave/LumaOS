package com.lumaos.launcher.core

/** Route each actual press at most once. Some head units omit key-up, so a
 * fresh physical down timestamp can start another press instead of sticking. */
class MediaKeyPressGate{
    private val held=mutableMapOf<Pair<Int,Int>,Long>()
    fun down(device:Int,key:Int,repeat:Int,downTime:Long=0L,dispatch:()->Boolean):Boolean{
        val token=device to key
        if(held[token]==downTime)return true
        if(repeat!=0)return false
        held.remove(token)
        if(!dispatch())return false
        held[token]=downTime;return true
    }
    fun up(device:Int,key:Int)=held.remove(device to key)!=null
    fun clear(){held.clear()}
}
