package com.lumaos.launcher.core

/** Redacted runtime summary for hardware tuning and bug reports. Never includes GPS coordinates or device IDs. */
data class DiagnosticsInput(
    val versionName: String,
    val versionCode: Int,
    val androidRelease: String,
    val sdkInt: Int,
    val abi: String,
    val cpuCores: Int,
    val totalRamMb: Long,
    val lowRam: Boolean,
    val memoryPressure: Boolean,
    val screenPx: String,
    val densityDpi: Int,
    val refreshRatesHz: List<Float>,
    val currentRefreshHz: Float?,
    val thermalStatus: Int?,
    val powerSave: Boolean,
    val gpsPermission: Boolean,
    val gpsListeners: List<String>,
    val notificationAccess: Boolean,
    val themeMode: String,
    val paletteName: String,
    val cockpitFamily: String,
    val musicStyle: String,
    val motionLevel: Int,
    val motionRefreshHz: Float,
    val automotiveOs: Boolean
)

fun formatDiagnosticsReport(d: DiagnosticsInput): String = buildString {
    appendLine("LumaOS Diagnostics")
    appendLine("Version: ${d.versionName} (code ${d.versionCode})")
    appendLine("Android: ${d.androidRelease} (SDK ${d.sdkInt})")
    appendLine("Platform: ${if (d.automotiveOs) "Android Automotive OS" else "Standard Android"}")
    appendLine("CPU: ${d.cpuCores} cores · ABI ${d.abi}")
    appendLine("RAM: ${d.totalRamMb} MiB · lowRam=${d.lowRam} · pressure=${d.memoryPressure}")
    val rates = d.refreshRatesHz.joinToString("/") { "${it.toInt()}" }.ifBlank { "unknown" }
    appendLine("Display: ${d.screenPx} @ ${d.densityDpi} dpi · current=${d.currentRefreshHz?.toInt() ?: "?"} Hz · supported=$rates Hz")
    appendLine("Thermal: ${d.thermalStatus?.toString() ?: "not exposed"} · powerSave=${d.powerSave}")
    val listeners = d.gpsListeners.joinToString(", ").ifBlank { "none" }
    appendLine("GPS: permission=${d.gpsPermission} · listeners=$listeners")
    appendLine("Notification access: ${if (d.notificationAccess) "connected" else "not connected"}")
    appendLine("Theme: ${d.themeMode} · ${d.paletteName} · ${d.cockpitFamily} · ${d.musicStyle}")
    append("Motion tier: level ${d.motionLevel}/3 @ ${d.motionRefreshHz.toInt()} Hz")
}
