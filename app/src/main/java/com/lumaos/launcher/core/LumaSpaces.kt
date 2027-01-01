package com.lumaos.launcher.core

/** Stable preference identities; labels may evolve without invalidating saved layouts. */
enum class LumaSpace(val label:String) {
    NAVIGATION("Navigation"), COCKPIT("Cockpit"), ROAD("Road Intelligence"),
    VEHICLE("Vehicle"), MUSIC("Music"), FINANCE("Trip Finance")
}

val defaultSpaceOrder:List<LumaSpace> = LumaSpace.entries.toList()

/** Navigation is always reachable, including with an old/corrupt or empty preference. */
fun restoreSpaceOrder(raw:String?):List<LumaSpace> {
    if(raw==null)return defaultSpaceOrder
    val valid=raw.split(',').mapNotNull { token->LumaSpace.entries.firstOrNull{it.name==token} }.distinct()
    return if(LumaSpace.NAVIGATION in valid)valid else listOf(LumaSpace.NAVIGATION)+valid
}

fun setSpaceEnabled(order:List<LumaSpace>,space:LumaSpace,enabled:Boolean):List<LumaSpace>{
    val safe=restoreSpaceOrder(order.joinToString(","){it.name})
    return if(enabled) (safe+space).distinct() else if(space==LumaSpace.NAVIGATION) safe else safe-space
}

fun moveSpace(order:List<LumaSpace>,space:LumaSpace,step:Int):List<LumaSpace>{
    val safe=restoreSpaceOrder(order.joinToString(","){it.name})
    val from=safe.indexOf(space)
    val to=from+step.coerceIn(-1,1)
    if(from<0||to !in safe.indices||from==to)return safe
    return safe.toMutableList().apply{add(to,removeAt(from))}
}

fun selectedSpace(order:List<LumaSpace>,saved:String?):LumaSpace =
    order.firstOrNull{it.name==saved}?:LumaSpace.NAVIGATION

/** Positive direction means the next page. Thresholds use dp, not arbitrary pixels. */
fun spaceSwipeStep(displacementDp:Float,velocityDpPerSecond:Float):Int{
    if(!displacementDp.isFinite()||!velocityDpPerSecond.isFinite())return 0
    val direction = when {
        kotlin.math.abs(displacementDp)>=48f -> displacementDp
        kotlin.math.abs(displacementDp)>=12f && kotlin.math.abs(velocityDpPerSecond)>=650f &&
            displacementDp*velocityDpPerSecond>0f -> velocityDpPerSecond
        else -> return 0
    }
    return if(direction<0f)1 else -1
}

fun spaceTarget(index:Int,step:Int,count:Int):Int =
    if(count<=0)0 else (index.coerceIn(0,count-1)+step.coerceIn(-1,1)).coerceIn(0,count-1)
