package com.lumaos.launcher.core

/** Give the preferred first row more/less space without clipping the other
 * shortcuts or wasting the remainder. Scroll only when minimum touch size cannot fit. */
fun homeRowHeights(availableHeight:Float,rowCount:Int,gap:Float=8f,firstRowScale:Float=1f,minHeight:Float=64f):List<Float>{
    val count=rowCount.coerceIn(1,6)
    val minimum=minHeight.takeIf{it.isFinite()&&it>=48f}?:64f
    val space=(availableHeight.takeIf{it.isFinite()}?:0f)-(gap.takeIf{it.isFinite()&&it>=0f}?:8f)*(count-1)
    if(space<=minimum*count)return List(count){minimum}
    if(count==1)return listOf(space)
    val firstWeight=firstRowScale.takeIf{it.isFinite()}?.coerceIn(.8f,1.25f)?:1f
    val first=(space*firstWeight/(firstWeight+count-1)).coerceIn(minimum,space-minimum*(count-1))
    return listOf(first)+List(count-1){(space-first)/(count-1)}
}
