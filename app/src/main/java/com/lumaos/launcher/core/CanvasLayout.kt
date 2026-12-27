package com.lumaos.launcher.core

/** Unit-square widget geometry, independent of device pixels. Critical controls retain minimum sizes. */
enum class CanvasPreset { RETRO, EXPRESSIVE, GLASS }
enum class CanvasWidget(val label:String){TURN("Turn guidance"),JOURNEY("Journey"),SPEED("Speed")}
data class CanvasRect(val x:Float,val y:Float,val width:Float,val height:Float){
    fun sanitized(widget:CanvasWidget):CanvasRect{
        val minWidth=when(widget){CanvasWidget.TURN->.40f;CanvasWidget.JOURNEY->.49f;CanvasWidget.SPEED->.18f}
        fun finite(n:Float,f:Float)=n.takeIf{it.isFinite()}?:f
        val w=finite(width,minWidth).coerceIn(minWidth,.80f);val h=finite(height,.25f).coerceIn(.18f,.55f)
        return CanvasRect(finite(x,0f).coerceIn(0f,1-w),finite(y,0f).coerceIn(0f,1-h),w,h)
    }
    fun intersects(other:CanvasRect)=x<other.x+other.width&&other.x<x+width&&y<other.y+other.height&&other.y<y+height
}
data class CanvasLayout(val widgets:Map<CanvasWidget,CanvasRect>){
    fun changed(widget:CanvasWidget,next:CanvasRect):CanvasLayout{
        val r=next.sanitized(widget)
        return if(widgets.any{(w,v)->w!=widget&&r.intersects(v)})this else copy(widgets=widgets+(widget to r))
    }
    /** Runtime-only expansion to fit content; never overwrite the user's saved layout. */
    fun fitForDisplay(widthDp:Float,heightDp:Float,minimumHeights:Map<CanvasWidget,Float>):CanvasLayout?{
        if(!widthDp.isFinite()||!heightDp.isFinite()||widthDp<500f||heightDp<300f)return null
        val fitted=widgets.mapValues{(widget,rect)->
            val h=maxOf(rect.height,(minimumHeights[widget]?:0f)/heightDp)
            if(h>1f)return null
            rect.copy(y=rect.y.coerceIn(0f,1f-h),height=h)
        }
        if(fitted.any{(w,r)->fitted.any{(other,q)->w!=other&&r.intersects(q)}})return null
        return CanvasLayout(fitted)
    }
    companion object{
        fun default(preset:CanvasPreset=CanvasPreset.EXPRESSIVE)=CanvasLayout(when(preset){
            CanvasPreset.RETRO->mapOf(CanvasWidget.TURN to CanvasRect(.02f,.02f,.65f,.28f),CanvasWidget.JOURNEY to CanvasRect(.42f,.75f,.56f,.23f),CanvasWidget.SPEED to CanvasRect(.02f,.71f,.32f,.27f))
            CanvasPreset.EXPRESSIVE->mapOf(CanvasWidget.TURN to CanvasRect(.02f,.02f,.57f,.28f),CanvasWidget.JOURNEY to CanvasRect(.02f,.75f,.62f,.23f),CanvasWidget.SPEED to CanvasRect(.76f,.71f,.22f,.27f))
            CanvasPreset.GLASS->mapOf(CanvasWidget.TURN to CanvasRect(.02f,.02f,.60f,.28f),CanvasWidget.JOURNEY to CanvasRect(.02f,.75f,.55f,.23f),CanvasWidget.SPEED to CanvasRect(.65f,.62f,.33f,.36f))
        })
    }
}
