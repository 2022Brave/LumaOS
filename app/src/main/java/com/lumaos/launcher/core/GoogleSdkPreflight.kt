package com.lumaos.launcher.core

/** Local checks do not verify Google service authorization. */
enum class GoogleSdkPreflight(val label:String){
    COMPILE_ONLY("Google Navigation preview is compile-only. Confirm commercial eligibility and official notices."),
    KEY_MISSING("No Google API key was injected into this APK."),
    SERVICES_MISSING("Google Play services unavailable on this device."),
    MEMORY_UNVERIFIED("Device RAM could not be verified."),
    MEMORY_LOW("Reported device RAM is below the Navigation SDK requirement."),
    GLES_UNVERIFIED("OpenGL ES support could not be verified."),
    GLES_LOW("OpenGL ES 2.0 or newer is required."),
    READY("Local requirements met. Google service access is not yet verified.")
}
fun googleSdkPreflight(authorized:Boolean,keyPresent:Boolean,servicesAvailable:Boolean,
                       memoryBytes:Long?,glEsVersion:Int?):GoogleSdkPreflight=when{
    !authorized->GoogleSdkPreflight.COMPILE_ONLY
    !keyPresent->GoogleSdkPreflight.KEY_MISSING
    !servicesAvailable->GoogleSdkPreflight.SERVICES_MISSING
    memoryBytes==null||memoryBytes<=0L->GoogleSdkPreflight.MEMORY_UNVERIFIED
    memoryBytes<2_000_000_000L->GoogleSdkPreflight.MEMORY_LOW
    glEsVersion==null||glEsVersion<=0->GoogleSdkPreflight.GLES_UNVERIFIED
    glEsVersion<0x00020000->GoogleSdkPreflight.GLES_LOW
    else->GoogleSdkPreflight.READY
}
