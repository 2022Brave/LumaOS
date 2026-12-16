package com.lumaos.launcher.core
enum class CockpitGeometry{PORTRAIT,WIDE,COMPACT_WIDE}
fun cockpitGeometry(width:Float,height:Float):CockpitGeometry=when{
    width>=480f&&width>height*1.18f&&height>=360f&&width>=850f->CockpitGeometry.WIDE
    width>=420f&&width>height*1.12f->CockpitGeometry.COMPACT_WIDE
    else->CockpitGeometry.PORTRAIT
}

/** Keep map and media readable in a constrained viewport; values are dp, not device model presets. */
fun compactHorizonSplit(width:Float,height:Float):Boolean=
    cockpitGeometry(width,height)==CockpitGeometry.COMPACT_WIDE||height<360f&&width>height*1.12f

fun cockpitMediaHeight(height:Float):Float=
    if(!height.isFinite()||height<=0f)80f else (height*.24f).coerceIn(80f,168f)

/** Preserve the entire configured slider range instead of dead zones at either end. */
fun compactMapFraction(configured:Float):Float{
    val fraction=if(configured.isFinite())configured.coerceIn(.50f,.73f)else .64f
    return .50f+(fraction-.50f)/.23f*.12f
}
