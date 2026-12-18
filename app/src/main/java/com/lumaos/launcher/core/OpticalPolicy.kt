package com.lumaos.launcher.core

/** Limit offscreen GPU allocation and never enable artwork refraction on constrained motion budgets. */
fun artworkRefractionAllowed(api:Int,level:Int,width:Int,height:Int,hardware:Boolean):Boolean=
    api>=33&&level>=2&&hardware&&width in 64..2048&&height in 64..2048&&width.toLong()*height<=1_500_000L

/** Readback is only for a settled map on a capable device, never a driving frame loop. */
fun mapGlassCaptureAllowed(api:Int,level:Int,width:Int,height:Int,hardware:Boolean,moving:Boolean):Boolean=
    !moving&&artworkRefractionAllowed(api,level,width,height,hardware)

/** Album source texture cap. Low-end head units retain the existing 512-pixel budget. */
fun mediaArtworkMaxEdge(api:Int,memoryMb:Long,lowRam:Boolean,displayEdgePx:Int):Int=when{
    api<31||memoryMb<=4096L||lowRam->512
    memoryMb>=7168L&&displayEdgePx>=1440->1280
    displayEdgePx>=1080->1024
    else->512
}
