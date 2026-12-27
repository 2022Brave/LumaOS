package com.lumaos.launcher.core

enum class BaseMapPreference(val label: String) {
    GOOGLE_PREFERRED("Google preferred"),
    FREE_ONLY("Free / offline")
}
enum class BaseMapSource(val label: String) {
    GOOGLE("Google Maps"), FREE("OpenFreeMap"), OFFLINE("Offline map")
}
data class BaseMapDecision(val source: BaseMapSource, val reason: String? = null)

/** No key or Play Services requirement ever prevents use of the free renderer. */
fun chooseBaseMap(
    preference: BaseMapPreference, offline: Boolean, configured: Boolean,
    playServices: Boolean, googleFailure: String? = null
): BaseMapDecision = when {
    offline -> BaseMapDecision(BaseMapSource.OFFLINE, "Offline map selected")
    preference == BaseMapPreference.FREE_ONLY -> BaseMapDecision(BaseMapSource.FREE, "Free map selected")
    !configured -> BaseMapDecision(BaseMapSource.FREE, "Google key missing from this build")
    !playServices -> BaseMapDecision(BaseMapSource.FREE, "Google Play services unavailable")
    googleFailure != null -> BaseMapDecision(BaseMapSource.FREE, googleFailure)
    else -> BaseMapDecision(BaseMapSource.GOOGLE)
}
