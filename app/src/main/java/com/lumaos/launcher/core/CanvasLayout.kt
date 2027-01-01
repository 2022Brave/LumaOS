package com.lumaos.launcher.core

/** Unit-square widget geometry, independent of device pixels. Critical controls retain minimum sizes. */
enum class CanvasPreset { RETRO, EXPRESSIVE, GLASS }
enum class CanvasSurface(val label:String){MAP("Navigation"),DRIVE("Drive")}
enum class CanvasWidget(val label:String,val minWidth:Float,val maxWidth:Float){
    TURN("Turn guidance",.40f,.96f),JOURNEY("Journey",.49f,.96f),SPEED("Speed",.18f,.80f),
    ENGINE("Engine telemetry",.24f,.80f),TRIP("Trip & fuel estimates",.30f,.90f)
}
data class CanvasRect(val x:Float,val y:Float,val width:Float,val height:Float){
    fun sanitized(widget:CanvasWidget):CanvasRect{
        fun finite(n:Float,f:Float)=n.takeIf{it.isFinite()}?:f
        val w=finite(width,widget.minWidth).coerceIn(widget.minWidth,widget.maxWidth);val h=finite(height,.25f).coerceIn(.18f,.55f)
        return CanvasRect(finite(x,0f).coerceIn(0f,1-w),finite(y,0f).coerceIn(0f,1-h),w,h)
    }
    fun intersects(other:CanvasRect)=x<other.x+other.width&&other.x<x+width&&y<other.y+other.height&&other.y<y+height
}
/** The native map remains one renderer; dimensions are relative to the available Drive area. */
data class DriveMapViewport(val width:Float=1f,val height:Float=1f,val horizontal:Float=.5f,val vertical:Float=0f){
    fun sanitized()=DriveMapViewport(width.takeIf{it.isFinite()}?.coerceIn(.5f,1f)?:1f,height.takeIf{it.isFinite()}?.coerceIn(.5f,1f)?:1f,
        horizontal.takeIf{it.isFinite()}?.coerceIn(0f,1f)?:.5f,vertical.takeIf{it.isFinite()}?.coerceIn(0f,1f)?:0f)
    fun fit(widthDp:Float,heightDp:Float):Pair<Float,Float>{
        val clean=sanitized()
        val w=widthDp.takeIf{it.isFinite()&&it>0f}?:1f
        val h=heightDp.takeIf{it.isFinite()&&it>0f}?:1f
        return maxOf(w*clean.width,minOf(w,320f)) to maxOf(h*clean.height,minOf(h,240f))
    }
}
enum class DrivePreset(val label:String){BALANCED("Balanced"),NAVIGATION("Navigation"),PERFORMANCE("Performance"),MUSIC("Music"),MINIMAL("Minimal")}
data class CanvasLayout(val widgets:Map<CanvasWidget,CanvasRect>,val hidden:Set<CanvasWidget> = emptySet(),val mapViewport:DriveMapViewport=DriveMapViewport(),val glassOpacity:Float=.84f){
    fun isVisible(widget:CanvasWidget)=widget in widgets&&widget !in hidden
    fun setVisible(widget:CanvasWidget,visible:Boolean):CanvasLayout{
        val rect=widgets[widget]?:return this
        if(widget==CanvasWidget.TURN&&!visible)return this
        if(!visible)return copy(hidden=hidden+widget)
        if(isVisible(widget))return this
        fun free(r:CanvasRect)=widgets.none{(w,v)->w!=widget&&isVisible(w)&&r.intersects(v)}
        val candidate=(sequenceOf(rect)+sequence {
            for(y in 0..16)for(x in 0..16)yield(rect.copy(x=x/16f,y=y/16f).sanitized(widget))
        }).firstOrNull(::free)?:return this
        return copy(widgets=widgets+(widget to candidate),hidden=hidden-widget)
    }
    fun changed(widget:CanvasWidget,next:CanvasRect):CanvasLayout{
        if(widget !in widgets)return this
        val r=next.sanitized(widget)
        return if(isVisible(widget)&&widgets.any{(w,v)->w!=widget&&isVisible(w)&&r.intersects(v)})this else copy(widgets=widgets+(widget to r))
    }
    /** Runtime-only expansion to fit content. Inactive widgets do not force a
     * compact fallback. Physical minima are not persisted into saved geometry. */
    fun fitForDisplay(widthDp:Float,heightDp:Float,minimumHeights:Map<CanvasWidget,Float>,
        minimumWidths:Map<CanvasWidget,Float> = emptyMap(),visible:Set<CanvasWidget> = widgets.keys-hidden):CanvasLayout?{
        if(!widthDp.isFinite()||!heightDp.isFinite()||widthDp<(if(minimumWidths.isEmpty())500f else 280f)||heightDp<(if(minimumWidths.isEmpty())300f else 160f))return null
        val fitted=widgets.mapValues{(widget,rect)->
            if(widget !in visible)rect else{
                val h=maxOf(rect.height,(minimumHeights[widget]?:0f)/heightDp)
                val w=maxOf(rect.width,(minimumWidths[widget]?:0f)/widthDp)
                if(!h.isFinite()||!w.isFinite()||h>1f||w>1f)return null
                rect.copy(x=rect.x.coerceIn(0f,1f-w),y=rect.y.coerceIn(0f,1f-h),width=w,height=h)
            }
        }
        if(fitted.any{(w,r)->w in visible&&fitted.any{(other,q)->other in visible&&w!=other&&r.intersects(q)}})return null
        return copy(widgets=fitted)
    }
    companion object{
        fun default(preset:CanvasPreset=CanvasPreset.EXPRESSIVE,surface:CanvasSurface=CanvasSurface.MAP,portrait:Boolean=false):CanvasLayout{
            val base=baseLayout(preset,surface,portrait)
            if(surface==CanvasSurface.MAP)return base
            return base.copy(widgets=base.widgets+mapOf(
                CanvasWidget.ENGINE to CanvasRect(.62f,.02f,.36f,.24f),
                CanvasWidget.TRIP to CanvasRect(.02f,.34f,.46f,.25f)
            ),hidden=setOf(CanvasWidget.ENGINE,CanvasWidget.TRIP))
        }
        fun drivePreset(kind:DrivePreset,preset:CanvasPreset,portrait:Boolean):CanvasLayout{
            val base=default(preset,CanvasSurface.DRIVE,portrait)
            return when(kind){
                DrivePreset.BALANCED->base
                DrivePreset.NAVIGATION->base.widgets.getValue(CanvasWidget.SPEED).let{r->
                    base.changed(CanvasWidget.SPEED,r.copy(width=minOf(r.width,.28f),height=.24f,y=.74f))
                }
                DrivePreset.PERFORMANCE->base.setVisible(CanvasWidget.JOURNEY,false)
                    .setVisible(CanvasWidget.ENGINE,true).setVisible(CanvasWidget.TRIP,true)
                DrivePreset.MUSIC->base.setVisible(CanvasWidget.JOURNEY,false).copy(mapViewport=DriveMapViewport(height=.85f))
                DrivePreset.MINIMAL->base.setVisible(CanvasWidget.JOURNEY,false)
            }
        }
        private fun baseLayout(preset:CanvasPreset,surface:CanvasSurface,portrait:Boolean):CanvasLayout{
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

/** Snap when a drag completes, not on every pointer delta (which would discard small moves). */
fun snapCanvasRect(rect:CanvasRect,widget:CanvasWidget,widthDp:Float,heightDp:Float):CanvasRect{
    if(!widthDp.isFinite()||!heightDp.isFinite()||widthDp<=0f||heightDp<=0f)return rect.sanitized(widget)
    fun snap(value:Float,extent:Float)=kotlin.math.round(value*extent/8f)*8f/extent
    return rect.copy(x=snap(rect.x,widthDp),y=snap(rect.y,heightDp)).sanitized(widget)
}

/** Drag release is transactional: a deliberate drop onto exactly one occupied
 * position may exchange positions, never sizes or visibility. */
enum class CanvasDropOutcome { UNCHANGED, MOVED, SWAPPED, BLOCKED }
data class CanvasDropResult(val layout:CanvasLayout,val outcome:CanvasDropOutcome)
fun dropCanvasWidget(layout:CanvasLayout,widget:CanvasWidget,target:CanvasRect):CanvasDropResult{
    val old=layout.widgets[widget]?:return CanvasDropResult(layout,CanvasDropOutcome.BLOCKED)
    if(!layout.isVisible(widget))return CanvasDropResult(layout,CanvasDropOutcome.BLOCKED)
    val moved=target.copy(width=old.width,height=old.height).sanitized(widget)
    if(moved==old)return CanvasDropResult(layout,CanvasDropOutcome.UNCHANGED)
    val collisions=layout.widgets.filter{(other,r)->other!=widget&&layout.isVisible(other)&&moved.intersects(r)}
    if(collisions.isEmpty())return CanvasDropResult(layout.changed(widget,moved),CanvasDropOutcome.MOVED)
    val entry=collisions.entries.singleOrNull()?:return CanvasDropResult(layout,CanvasDropOutcome.BLOCKED)
    val other=entry.key;val occupied=entry.value
    val cx=moved.x+moved.width/2;val cy=moved.y+moved.height/2
    // Grazing an edge is not a request to swap.
    if(cx<occupied.x||cx>occupied.x+occupied.width||cy<occupied.y||cy>occupied.y+occupied.height)
        return CanvasDropResult(layout,CanvasDropOutcome.BLOCKED)
    return swapCanvasPositions(layout,widget,other)
}
fun swapCanvasPositions(layout:CanvasLayout,first:CanvasWidget,second:CanvasWidget):CanvasDropResult{
    if(first==second||!layout.isVisible(first)||!layout.isVisible(second))return CanvasDropResult(layout,CanvasDropOutcome.BLOCKED)
    val a=layout.widgets.getValue(first);val b=layout.widgets.getValue(second)
    fun atCenter(r:CanvasRect,place:CanvasRect,w:CanvasWidget)=r.copy(
        x=place.x+(place.width-r.width)/2,y=place.y+(place.height-r.height)/2).sanitized(w)
    val positions=layout.widgets+(first to atCenter(a,b,first))+(second to atCenter(b,a,second))
    val visible=positions.filterKeys{layout.isVisible(it)}
    if(visible.any{(w,r)->visible.any{(other,q)->w!=other&&r.intersects(q)}})
        return CanvasDropResult(layout,CanvasDropOutcome.BLOCKED)
    return CanvasDropResult(layout.copy(widgets=positions),CanvasDropOutcome.SWAPPED)
}
