package com.lumaos.launcher.core

data class FollowingTurn(val glyph:ManoeuvreGlyph,val gapM:Double,val instruction:String)

/** Distance between provider manoeuvres along the route, never straight-line distance. */
fun followingTurn(route:DrivingRoute,p:Progress):FollowingTurn? {
    if(!confirmedRouteMatch(p)||p.arrived||(p.turnDistanceM?:return null) !in 0.0..250.0)return null
    val index=p.stepIndex?:return null
    val first=route.steps.getOrNull(index)?:return null
    if(first.manoeuvre==null||first.manoeuvre==ManoeuvreGlyph.UNKNOWN||first.manoeuvre==ManoeuvreGlyph.ARRIVAL)return null
    val second=route.steps.getOrNull(index+1)?:return null
    val glyph=second.manoeuvre?:return null
    if(glyph==ManoeuvreGlyph.UNKNOWN||glyph==ManoeuvreGlyph.STRAIGHT||
        glyph==ManoeuvreGlyph.ARRIVAL||second.instruction.isBlank())return null
    val gap=route.cumulative[second.pointIndex]-route.cumulative[first.pointIndex]
    return if(gap in 5.0..150.0)FollowingTurn(glyph,gap,second.instruction) else null
}
