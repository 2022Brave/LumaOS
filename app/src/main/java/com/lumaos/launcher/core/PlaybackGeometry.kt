package com.lumaos.launcher.core

data class PlaybackGeometry(val side:Float,val primary:Float,val gap:Float)

/** Prefer 64dp skip and 80dp play/pause; on constrained screens shrink only as needed.
 * With 152dp or greater, three minimum 48dp targets fit without clipping. */
fun playbackGeometry(widthDp:Float,large:Boolean):PlaybackGeometry {
    val width=widthDp.takeIf{it.isFinite()&&it>0f}?:152f
    val gap=if(width>=220f&&large)6f else 4f
    val available=(width-gap*2).coerceAtLeast(1f)
    val preferredSide=if(large)76f else 60f
    val preferredPlay=if(large)84f else 68f
    val primary=if(large&&available>=208f)minOf(preferredPlay,available-128f)
        else minOf(preferredPlay,(available-96f).coerceAtLeast(available/3))
    val side=minOf(preferredSide,(available-primary)/2).coerceAtLeast(0f)
    return PlaybackGeometry(side,primary,gap)
}
