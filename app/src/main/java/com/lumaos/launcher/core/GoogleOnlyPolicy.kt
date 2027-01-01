package com.lumaos.launcher.core

/** The owner's Google-only policy applies even to old saved preferences,
 * imported offline packs, interrupted journeys and keyless CI builds. */
enum class GoogleMapAvailability(val message:String){
    READY("Google Maps ready to load"),
    KEY_MISSING("Google Maps key is not configured in this APK."),
    SERVICES_MISSING("Google Play services are unavailable on this device."),
    LOAD_FAILED("Google Maps could not load. Check the connection and Google configuration.")
}
fun googleMapAvailability(keyReady:Boolean,servicesReady:Boolean,failed:Boolean):GoogleMapAvailability=when{
    !keyReady->GoogleMapAvailability.KEY_MISSING
    !servicesReady->GoogleMapAvailability.SERVICES_MISSING
    failed->GoogleMapAvailability.LOAD_FAILED
    else->GoogleMapAvailability.READY
}
enum class GoogleGuidanceAvailability(val message:String){
    SDK_NOT_LINKED("This APK contains Google Maps and Places, but not Navigation SDK."),
    NOT_AUTHORIZED("Google Navigation SDK authorization has not been enabled for this build."),
    KEY_MISSING("Google API key is missing."),
    SERVICES_MISSING("Google Play services are unavailable."),
    READY("Local prerequisites met. Google service access still requires a live check.")
}
fun googleGuidanceAvailability(sdk:Boolean,authorized:Boolean,keyReady:Boolean,servicesReady:Boolean):GoogleGuidanceAvailability=when{
    !sdk->GoogleGuidanceAvailability.SDK_NOT_LINKED
    !authorized->GoogleGuidanceAvailability.NOT_AUTHORIZED
    !keyReady->GoogleGuidanceAvailability.KEY_MISSING
    !servicesReady->GoogleGuidanceAvailability.SERVICES_MISSING
    else->GoogleGuidanceAvailability.READY
}
/** Dormant legacy code remains only for migration and regression tests.
 * Do not make this a user preference or remote configuration switch. */
fun legacyNavigationPermitted():Boolean=false

data class GooglePlaceSelection(val placeId:String,val point:Coordinates)
fun googlePlaceSelection(id:String?,lat:Double,lon:Double):GooglePlaceSelection?{
    if(id.isNullOrBlank()||id.length>512||id.any{it.isISOControl()})return null
    val point=runCatching{Coordinates(lat,lon)}.getOrNull()?:return null
    return GooglePlaceSelection(id,point)
}

/** Place Details must correspond to the requested autocomplete ID; coordinates alone are not proof. */
fun googleVerifiedPlaceSelection(requestedId:String?,returnedId:String?,lat:Double,lon:Double):GooglePlaceSelection? =
    if(requestedId!=returnedId)null else googlePlaceSelection(requestedId,lat,lon)
