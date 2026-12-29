package com.lumaos.launcher.core

enum class DriveMediaPlacement(val label: String) {
    AUTO("Auto"), BOTTOM("Bottom"), LEFT("Left"), RIGHT("Right")
}

/** Independent persisted layout for each theme and orientation. Never shrinks the transport to fit a side region. */
data class DriveMediaLayout(
    val placement: DriveMediaPlacement = DriveMediaPlacement.AUTO,
    val fraction: Float = .65f
) {
    fun sanitized() = copy(fraction = if (fraction.isFinite()) fraction.coerceIn(.35f, 1f) else .65f)
}
data class DriveMediaRegion(val side: Boolean, val right: Boolean, val width: Float)

fun resolveDriveMediaRegion(width: Float, height: Float, layout: DriveMediaLayout, rightHandDrive: Boolean): DriveMediaRegion {
    val w = width.coerceAtLeast(1f)
    val config = layout.sanitized()
    val right = when(config.placement) {
        DriveMediaPlacement.LEFT -> false
        DriveMediaPlacement.RIGHT -> true
        else -> rightHandDrive
    }
    val canSide = w >= 640f && height >= 180f
    val side = canSide && when(config.placement) {
        DriveMediaPlacement.AUTO -> height < 400f
        DriveMediaPlacement.BOTTOM -> false
        else -> true
    }
    val available = if(side) minOf(w - 368f, 400f) else (w - 16f).coerceAtLeast(1f)
    val minimum = minOf(272f, available)
    return DriveMediaRegion(side, right, (available * config.fraction).coerceIn(minimum, available))
}
