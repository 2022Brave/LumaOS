package com.lumaos.launcher.core

enum class DriveMediaPlacement(val label: String) {
    AUTO("Auto"), BOTTOM("Bottom"), LEFT("Left"), RIGHT("Right")
}

enum class DriveMediaContent(val label:String) {
    AUTO("Auto"), CONTROLS("Controls only"), TRACK("Track & controls")
}
enum class DriveMediaPresentation(val label:String) {
    CONTROLS("Controls only"), INLINE("Track beside controls"), STACKED("Track above controls")
}

/** Independent persisted layout for each theme and orientation. Never shrinks the transport to fit a side region. */
data class DriveMediaLayout(
    val placement: DriveMediaPlacement = DriveMediaPlacement.AUTO,
    val fraction: Float = .35f,
    val content: DriveMediaContent = DriveMediaContent.AUTO
) {
    fun sanitized() = copy(fraction = if (fraction.isFinite()) fraction.coerceIn(.35f, 1f) else .35f)
}
data class DriveMediaRegion(val side: Boolean, val right: Boolean, val width: Float)
data class DriveMediaWidthRange(val minimum:Float,val maximum:Float){
    val adjustable get()=maximum-minimum>.5f
    fun effective(fraction:Float)=(maximum*(fraction.takeIf{it.isFinite()}?.coerceIn(.35f,1f)?:.35f)).coerceIn(minimum,maximum)
    fun fraction(width:Float)=if(maximum>0f)((width.takeIf{it.isFinite()}?:minimum).coerceIn(minimum,maximum)/maximum).coerceIn(.35f,1f)else .35f
}

fun resolveDriveMediaRegion(width: Float, height: Float, layout: DriveMediaLayout, rightHandDrive: Boolean): DriveMediaRegion {
    val w = width.takeIf{it.isFinite()&&it>0f}?:1f
    val config = layout.sanitized()
    val right = when(config.placement) {
        DriveMediaPlacement.LEFT -> false
        DriveMediaPlacement.RIGHT -> true
        else -> rightHandDrive
    }
    // Reserve the actual 8dp seam as well as the minimum map viewport.
    val canSide = w >= 648f && height.isFinite() && height >= 180f
    val side = canSide && when(config.placement) {
        DriveMediaPlacement.AUTO -> height < 400f
        DriveMediaPlacement.BOTTOM -> false
        else -> true
    }
    val range=driveMediaWidthRange(w,side)
    return DriveMediaRegion(side,right,range.effective(config.fraction))
}

/** Physical slider bounds: preserve saved fraction semantics but remove the dead zone. */
fun driveMediaWidthRange(width:Float,side:Boolean):DriveMediaWidthRange{
    val w=width.takeIf{it.isFinite()&&it>0f}?:1f
    val available=(if(side)minOf(w-376f,400f)else w-16f).coerceAtLeast(1f)
    return DriveMediaWidthRange(maxOf(minOf(272f,available),available*.35f),available)
}

/** Metadata is secondary to the map and minimum-size playback targets. Explicit
 * track mode uses a stacked strip only when there is room; never resize the map
 * below its short-screen guard merely to keep a title visible. */
fun resolveDriveMediaPresentation(region:DriveMediaRegion,height:Float,layout:DriveMediaLayout):DriveMediaPresentation{
    if(layout.content==DriveMediaContent.CONTROLS||!height.isFinite())return DriveMediaPresentation.CONTROLS
    if(region.side)return if(height>=224f)DriveMediaPresentation.STACKED else DriveMediaPresentation.CONTROLS
    if(region.width>=440f)return DriveMediaPresentation.INLINE
    val minHeight=if(layout.content==DriveMediaContent.TRACK)420f else 520f
    return if(height>=minHeight)DriveMediaPresentation.STACKED else DriveMediaPresentation.CONTROLS
}
