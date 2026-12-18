package com.lumaos.launcher.core
/** Let the map absorb extra tablet width while preserving the resize control. */
fun instrumentFraction(widthDp:Float):Float =
    if(widthDp.isFinite() && widthDp>0f) (288f/widthDp).coerceIn(.16f,.24f) else .24f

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

/** Allow map pixels into a cutout-side strip only where that edge is occupied by map canvas. */
enum class MapCanvasEdge{NONE,START,END,BOTH}
fun cockpitMapCanvasEdge(layout:CockpitLayout,family:VisualFamily,geometry:CockpitGeometry,mapFirst:Boolean):MapCanvasEdge=when{
    layout==CockpitLayout.MAP->MapCanvasEdge.BOTH
    layout!=CockpitLayout.SPLIT||geometry==CockpitGeometry.PORTRAIT->MapCanvasEdge.NONE
    family==VisualFamily.SIGNATURE&&geometry==CockpitGeometry.COMPACT_WIDE->if(mapFirst)MapCanvasEdge.START else MapCanvasEdge.END
    family==VisualFamily.HORIZON&&geometry==CockpitGeometry.COMPACT_WIDE->MapCanvasEdge.START
    family==VisualFamily.ATLAS->MapCanvasEdge.START
    family==VisualFamily.APEX->MapCanvasEdge.END
    else->MapCanvasEdge.NONE
}

/** Size a joined instrument strip from the actual available viewport, not the device model.
 * The strip cannot consume more than 35% of a short display. */
fun adaptiveConsoleHeight(height:Float):Float{
    if(!height.isFinite()||height<=0f)return 0f
    return (height*.24f).coerceIn(64f,120f).coerceAtMost(height*.35f)
}
