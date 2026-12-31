package com.lumaos.launcher.core

/** Route each actual accepted remote press at most once. A fresh down timestamp
 * recovers from omitted key-up; a delayed old key-up must not release a newer press.
 * Keep a short accepted-event history only until focus/lifecycle reset. */
class MediaKeyPressGate{
    private val held=mutableMapOf<Pair<Int,Int>,Long>()
    private val accepted=mutableMapOf<Pair<Int,Int>,ArrayDeque<Long>>()
    fun down(device:Int,key:Int,repeat:Int,downTime:Long=0L,dispatch:()->Boolean):Boolean{
        val token=device to key
        if(held[token]==downTime||downTime>0L&&accepted[token]?.contains(downTime)==true)return true
        if(repeat!=0)return false
        held.remove(token)
        if(!dispatch())return false
        held[token]=downTime
        if(downTime>0L){
            val history=accepted.getOrPut(token){ArrayDeque()}
            history.addLast(downTime)
            while(history.size>4)history.removeFirst()
        }
        return true
    }
    fun up(device:Int,key:Int,downTime:Long=0L):Boolean{
        val token=device to key
        val active=held[token]
        if(active!=null&&(downTime==0L||downTime==active)){
            held.remove(token);return true
        }
        return downTime>0L&&accepted[token]?.contains(downTime)==true
    }
    fun clear(){held.clear();accepted.clear()}
}
