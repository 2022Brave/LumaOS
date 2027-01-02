package com.lumaos.launcher.core

/** Limit offscreen GPU allocation and never enable artwork refraction on constrained motion budgets. */
fun artworkRefractionAllowed(api:Int,level:Int,width:Int,height:Int,hardware:Boolean):Boolean=
    api>=33&&level>=2&&hardware&&width in 64..2048&&height in 64..2048&&width.toLong()*height<=1_500_000L

/** Readback is only for a settled map on a capable device, never a driving frame loop. */
fun mapGlassCaptureAllowed(api:Int,level:Int,width:Int,height:Int,hardware:Boolean,moving:Boolean,maxPixels:Long=1_500_000L):Boolean=
    !moving&&api>=33&&level>=2&&hardware&&width in 64..3600&&height in 64..3600&&
    width.toLong()*height<=maxPixels.coerceIn(1_500_000L,4_800_000L)

/** Flagships may read back one higher-resolution idle frame, not a per-frame blur. */
fun mapOpticalPixelBudget(memoryMb:Long)=if(memoryMb>=7168L)4_800_000L else 1_500_000L

/** Album source texture cap. Low-end head units retain the existing 512-pixel budget. */
fun mediaArtworkMaxEdge(api:Int,memoryMb:Long,lowRam:Boolean,displayEdgePx:Int):Int=when{
    api<31||memoryMb<=4096L||lowRam->512
    memoryMb>=7168L&&displayEdgePx>=1440->1280
    displayEdgePx>=1080->1024
    else->512
}

/** Procedural glass is static and bounded; no per-frame capture or offscreen allocation. */
fun glassFieldAllowed(width:Int,height:Int,panel:Boolean):Boolean =
    width in 32..4096 && height in 32..4096 &&
        width.toLong()*height <= (if(panel) 1_200_000L else 4_800_000L)

/** Pixel-space edge profile: preserve the center of wide, short controls and bound GPU sampling displacement. */
data class GlassEdgeGeometry(val radius:Float,val band:Float)
fun glassEdgeGeometry(width:Float,height:Float,radius:Float,bandLimit:Float):GlassEdgeGeometry? {
    if(!width.isFinite()||!height.isFinite()||!radius.isFinite()||!bandLimit.isFinite()||
        width<=0f||height<=0f||radius<0f||bandLimit<=0f)return null
    val span=minOf(width,height)
    return GlassEdgeGeometry(radius.coerceAtMost(span*.5f),minOf(span*.28f,bandLimit))
}

/** Transmission is allowed only over the application's own contrast-controlled stage.
 * The map and unknown surfaces retain a more opaque legible scrim. */
fun crystalPanelOpacity(configured:Float,ownedBackground:Boolean,dark:Boolean,modal:Boolean=false):Float{
    // A modal has interactive text over another interactive surface. Suppress bleed-through.
    if(modal)return if(dark).98f else .99f
    val safe=configured.takeIf{it.isFinite()}?.coerceIn(.78f,.95f)?:.84f
    if(!ownedBackground)return safe.coerceAtLeast(if(dark).86f else .90f)
    val relative=(safe-.78f)/.17f
    return if(dark).22f+relative*.25f else .48f+relative*.25f
}
