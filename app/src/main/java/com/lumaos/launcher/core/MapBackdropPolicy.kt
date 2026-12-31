package com.lumaos.launcher.core

import kotlin.math.ceil
import kotlin.math.floor

/** Root-coordinate rectangle in physical pixels, independent of Compose and the renderer. */
data class BackdropBounds(val x:Float,val y:Float,val width:Int,val height:Int) {
    fun valid()=x.isFinite()&&y.isFinite()&&width>0&&height>0
}
data class BackdropCrop(val x:Int,val y:Int,val width:Int,val height:Int)

/** Map snapshot dimensions may differ from the native view. Sample the actual
 * pixels beneath a panel, not a resized copy of the entire map. Partial/outside
 * panels retain their static material instead of stretching map content. */
fun mapBackdropCrop(map:BackdropBounds,panel:BackdropBounds,bitmapWidth:Int,bitmapHeight:Int):BackdropCrop?{
    if(!map.valid()||!panel.valid()||bitmapWidth<=0||bitmapHeight<=0)return null
    val x=panel.x.toDouble()-map.x.toDouble();val y=panel.y.toDouble()-map.y.toDouble()
    val right=x+panel.width;val bottom=y+panel.height
    if(x < -0.5||y < -0.5||right > map.width+0.5||bottom > map.height+0.5)return null
    val sx=bitmapWidth.toDouble()/map.width;val sy=bitmapHeight.toDouble()/map.height
    val l=floor(x*sx).toInt().coerceIn(0,bitmapWidth-1)
    val t=floor(y*sy).toInt().coerceIn(0,bitmapHeight-1)
    val r=ceil(right*sx).toInt().coerceIn(l+1,bitmapWidth)
    val b=ceil(bottom*sy).toInt().coerceIn(t+1,bitmapHeight)
    return BackdropCrop(l,t,r-l,b-t)
}

/** Main-thread ticket gate: a callback from an old camera, style, viewport or
 * retired renderer can never resurrect its snapshot. */
class MapBackdropEpoch {
    private var owner:Any?=null
    private var epoch=0L
    fun claim(token:Any):Boolean {
        if(owner===token)return false
        owner=token;epoch++;return true
    }
    fun invalidate(token:Any):Boolean {
        if(owner!==token)return false
        epoch++;return true
    }
    fun release(token:Any):Boolean {
        if(owner!==token)return false
        owner=null;epoch++;return true
    }
    fun ticket(token:Any):Long?=epoch.takeIf{owner===token}
    fun accepts(token:Any,ticket:Long)=owner===token&&epoch==ticket
}
