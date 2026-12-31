package com.lumaos.launcher.ui

import android.graphics.Bitmap
import android.os.Build
import androidx.compose.foundation.Canvas
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import com.lumaos.launcher.core.BackdropBounds
import com.lumaos.launcher.core.MapBackdropEpoch
import com.lumaos.launcher.core.mapBackdropCrop
import com.lumaos.launcher.core.artworkRefractionAllowed

/** A single transient free-map snapshot; never persisted or shared with another page/renderer. */
internal class MapBackdropFrame(val bitmap:Bitmap,val bounds:BackdropBounds,val nightDim:Float)
internal class MapBackdropState{
    private val gate=MapBackdropEpoch()
    var frame by mutableStateOf<MapBackdropFrame?>(null)
        private set
    fun claim(owner:Any){if(gate.claim(owner))frame=null}
    fun invalidate(owner:Any){if(gate.invalidate(owner))frame=null}
    fun release(owner:Any){if(gate.release(owner))frame=null}
    fun ticket(owner:Any)=gate.ticket(owner)
    fun publish(owner:Any,ticket:Long,frame:MapBackdropFrame):Boolean{
        if(!gate.accepts(owner,ticket))return false
        this.frame=frame;return true
    }
}
internal val LocalMapBackdropState=staticCompositionLocalOf<MapBackdropState?>{null}

/** Refraction affects only the actual backdrop crop. Text, glyphs, touch
 * semantics and native map surface are not rendered through the lens. */
@Composable internal fun MapBackdropLens(frame:MapBackdropFrame?,tint:Color,modifier:Modifier=Modifier){
    if(frame==null||!LocalWaterDropMapOptics.current||frame.bitmap.isRecycled)return
    var panel by remember{mutableStateOf<BackdropBounds?>(null)}
    val hardware=LocalView.current.isHardwareAccelerated
    val optical=LocalOpticalLevel.current
    val level=if(optical>=0)optical else LocalMotionBudget.current.level
    val bitmap=remember(frame.bitmap){frame.bitmap.asImageBitmap()}
    Canvas(modifier.onGloballyPositioned{coordinates->
        val origin=coordinates.positionInRoot()
        panel=BackdropBounds(origin.x,origin.y,coordinates.size.width,coordinates.size.height)
    }.artworkRefraction()){
        val crop=panel?.takeIf{it.width==size.width.toInt()&&it.height==size.height.toInt()&&
            artworkRefractionAllowed(Build.VERSION.SDK_INT,level,it.width,it.height,hardware)}
            ?.let{mapBackdropCrop(frame.bounds,it,bitmap.width,bitmap.height)}
        if(crop!=null){
            drawImage(bitmap,srcOffset=IntOffset(crop.x,crop.y),srcSize=IntSize(crop.width,crop.height),
                dstSize=IntSize(size.width.toInt(),size.height.toInt()))
            if(frame.nightDim>0f)drawRect(Color.Black.copy(alpha=frame.nightDim))
            drawRect(tint)
        }
    }
}
