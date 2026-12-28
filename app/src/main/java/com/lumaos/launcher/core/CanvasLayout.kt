package com.lumaos.launcher.core

/** Unit-square widget geometry, independent of device pixels. Critical controls retain minimum sizes. */
enum class CanvasPreset { RETRO, EXPRESSIVE, GLASS }
enum class CanvasSurface(val label:String){MAP("Navigation"),DRIVE("Drive")}
enum class CanvasWidget(val label:String,val minWidth:Float,val maxWidth:Float){
    TURN("Turn guidance",.40f,.96f),JOURNEY("Journey",.49f,.96f),SPEED("Speed",.18f,.80f)
}
data class CanvasRect(val x:Float,val y:Float,val width:Float,val height:Float){
    fun sanitized(widget:CanvasWidget):CanvasRect{
        fun finite(n:Float,f:Float)=n.takeIf{it.isFinite()}?:f
        val w=finite(width,widget.minWidth).coerceIn(widget.minWidth,widget.maxWidth);val h=finite(height,.25f).coerceIn(.18f,.55f)
        return CanvasRect(finite(x,0f).coerceIn(0f,1-w),finite(y,0f).coerceIn(0f,1-h),w,h)
    }
    fun intersects(other:CanvasRect)=x<other.x+other.width&&other.x<x+width&&y<other.y+other.height&&other.y<y+height
}
data class CanvasLayout(val widgets:Map<CanvasWidget,CanvasRect>){
    fun changed(widget:CanvasWidget,next:CanvasRect):CanvasLayout{
        val r=next.sanitized(widget)
        return if(widgets.any{(w,v)->w!=widget&&r.intersects(v)})this else copy(widgets=widgets+(widget to r))
    }
    /** Runtime-only expansion to fit content. Inactive widgets do not force a
     * compact fallback. Physical minima are not persisted into saved geometry. */
    fun fitForDisplay(widthDp:Float,heightDp:Float,minimumHeights:Map<CanvasWidget,Float>,
        minimumWidths:Map<CanvasWidget,Float> = emptyMap(),visible:Set<CanvasWidget> = widgets.keys):CanvasLayout?{
        if(!widthDp.isFinite()||!heightDp.isFinite()||widthDp<(if(minimumWidths.isEmpty())500f else 280f)||heightDp<300f)return null
        val fitted=widgets.mapValues{(widget,rect)->
            if(widget !in visible)rect else{
                val h=maxOf(rect.height,(minimumHeights[widget]?:0f)/heightDp)
                val w=maxOf(rect.width,(minimumWidths[widget]?:0f)/widthDp)
                if(!h.isFinite()||!w.isFinite()||h>1f||w>1f)return null
                rect.copy(x=rect.x.coerceIn(0f,1f-w),y=rect.y.coerceIn(0f,1f-h),width=w,height=h)
            }
        }
        if(fitted.any{(w,r)->w in visible&&fitted.any{(other,q)->other in visible&&w!=other&&r.intersects(q)}})return null
        return CanvasLayout(fitted)
    }
    companion object{
        fun default(preset:CanvasPreset=CanvasPreset.EXPRESSIVE,surface:CanvasSurface=CanvasSurface.MAP,portrait:Boolean=false):CanvasLayout{
            if(portrait)return CanvasLayout(mapOf(
                CanvasWidget.TURN to CanvasRect(.03f,.02f,.94f,.25f),
                CanvasWidget.JOURNEY to CanvasRect(.03f,.74f,.94f,.24f),
                CanvasWidget.SPEED to when(preset){
                    CanvasPreset.RETRO->CanvasRect(.03f,.43f,if(surface==CanvasSurface.DRIVE).52f else .38f,.25f)
                    CanvasPreset.EXPRESSIVE->CanvasRect(if(surface==CanvasSurface.DRIVE).44f else .59f,.43f,if(surface==CanvasSurface.DRIVE).53f else .38f,.25f)
                    CanvasPreset.GLASS->if(surface==CanvasSurface.DRIVE)CanvasRect(.38f,.34f,.59f,.38f)else CanvasRect(.49f,.36f,.48f,.32f)
                }
            ))
            if(surface==CanvasSurface.DRIVE)return CanvasLayout(when(preset){
                CanvasPreset.RETRO->mapOf(CanvasWidget.TURN to CanvasRect(.02f,.02f,.65f,.28f),CanvasWidget.JOURNEY to CanvasRect(.44f,.75f,.54f,.23f),CanvasWidget.SPEED to CanvasRect(.02f,.58f,.38f,.40f))
                CanvasPreset.EXPRESSIVE->mapOf(CanvasWidget.TURN to CanvasRect(.02f,.02f,.57f,.28f),CanvasWidget.JOURNEY to CanvasRect(.02f,.75f,.57f,.23f),CanvasWidget.SPEED to CanvasRect(.65f,.53f,.33f,.45f))
                CanvasPreset.GLASS->mapOf(CanvasWidget.TURN to CanvasRect(.02f,.02f,.60f,.28f),CanvasWidget.JOURNEY to CanvasRect(.02f,.75f,.51f,.23f),CanvasWidget.SPEED to CanvasRect(.59f,.47f,.39f,.51f))
            })
            return CanvasLayout(when(preset){
                CanvasPreset.RETRO->mapOf(CanvasWidget.TURN to CanvasRect(.02f,.02f,.65f,.28f),CanvasWidget.JOURNEY to CanvasRect(.42f,.75f,.56f,.23f),CanvasWidget.SPEED to CanvasRect(.02f,.71f,.32f,.27f))
                CanvasPreset.EXPRESSIVE->mapOf(CanvasWidget.TURN to CanvasRect(.02f,.02f,.57f,.28f),CanvasWidget.JOURNEY to CanvasRect(.02f,.75f,.62f,.23f),CanvasWidget.SPEED to CanvasRect(.76f,.71f,.22f,.27f))
                CanvasPreset.GLASS->mapOf(CanvasWidget.TURN to CanvasRect(.02f,.02f,.60f,.28f),CanvasWidget.JOURNEY to CanvasRect(.02f,.75f,.55f,.23f),CanvasWidget.SPEED to CanvasRect(.65f,.62f,.33f,.36f))
            })
        }
    }
}
/** New keys separate both surfaces, but Navigation can read its previous shared layout. */
fun canvasKey(surface:CanvasSurface,preset:CanvasPreset,portrait:Boolean,widget:CanvasWidget)=
    "canvas_${surface.name}_${preset.name}_${portrait}_${widget.name}_"

/** Drag deltas are normalized by the entire preview, never the widget's own size. */
fun moveCanvasRect(rect:CanvasRect,dx:Float,dy:Float,canvasWidth:Float,canvasHeight:Float):CanvasRect{
    if(!dx.isFinite()||!dy.isFinite()||!canvasWidth.isFinite()||!canvasHeight.isFinite()||canvasWidth<=0f||canvasHeight<=0f)return rect
    return rect.copy(x=rect.x+dx/canvasWidth,y=rect.y+dy/canvasHeight)
}
