package com.lumaos.launcher.core

/** Limit offscreen GPU allocation and never enable artwork refraction on constrained motion budgets. */
fun artworkRefractionAllowed(api:Int,level:Int,width:Int,height:Int,hardware:Boolean):Boolean=
    api>=33&&level>=2&&hardware&&width in 64..2048&&height in 64..2048&&width.toLong()*height<=1_500_000L

/** Readback is only for a settled map on a capable device, never a driving frame loop. */
fun mapGlassCaptureAllowed(api:Int,level:Int,width:Int,height:Int,hardware:Boolean,moving:Boolean):Boolean=
    !moving&&artworkRefractionAllowed(api,level,width,height,hardware)
