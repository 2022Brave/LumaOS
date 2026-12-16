package com.lumaos.launcher.core
import kotlin.math.*
/** Bounded, local elastic deformation; endpoints and thumb position stay on the baseline. */
fun seekTrackOffset(t:Float,position:Float,elastic:Float,wave:Float,bend:Float):Float{
    if(!t.isFinite()||!position.isFinite()||!elastic.isFinite()||!wave.isFinite()||!bend.isFinite())return 0f
    val x=t.coerceIn(0f,1f)
    val p=position.coerceIn(0f,1f)
    if(x==0f||x==1f||abs(x-p)<.0001f)return 0f
    val envelope=sin(PI*x).toFloat()
    val delta=x-p
    val local=exp(-delta*delta*85f)
    val decorative=sin(PI*8f*delta).toFloat()*wave.coerceAtLeast(0f)
    val pull=sin(PI*7f*delta).toFloat()*local*bend.coerceAtLeast(0f)*elastic.coerceIn(0f,1f)
    return envelope*(decorative+pull)
}
