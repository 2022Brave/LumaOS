package com.lumaos.launcher.ui

import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.SemanticsPropertyKey
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.google.android.gms.common.ConnectionResult
import com.google.android.gms.common.GoogleApiAvailability
import com.lumaos.launcher.BuildConfig
import com.lumaos.launcher.GooglePlacesCheckActivity
import com.lumaos.launcher.GoogleAndroidIdentity
import com.lumaos.launcher.core.*
import com.lumaos.launcher.ui.design.LumaAction

/** Identifies the retained ProviderMap composition slot across movableContentOf reparenting,
 * independent of whether a Google native map view or the keyless unavailable state is active. */
val MapSlotIdentity=SemanticsPropertyKey<Int>("MapSlotIdentity")

/** Identifies the underlying native map view when Google Maps is active. */
val LiveMapIdentity=SemanticsPropertyKey<Int>("LiveMapIdentity")

val LocalMapViewport=staticCompositionLocalOf<MapViewportMemory?>{null}
val LocalImmersiveMap=compositionLocalOf{false}
// Overlay chrome reserves interactive map controls, never the renderer viewport.
val LocalDriveChromeInset=compositionLocalOf{0.dp}
val LocalExperimentalMapEffects=compositionLocalOf{false}
val LocalMapTextureSurface=compositionLocalOf{false}
val LocalMapCameraMotionLevel=compositionLocalOf<Int?>{null}
val LocalMapNightDim=compositionLocalOf{0}

/** No automatic renderer substitution. The persisted legacy choice is ignored. */
class BaseMapController(context:Context){
    private val app=context.applicationContext
    var failure by mutableStateOf<String?>(null)
        private set
    var manifestKeyPresent by mutableStateOf(checkManifestKey())
        private set
    var playServices by mutableStateOf(checkServices())
        private set
    var loaded by mutableStateOf(false)
        private set
    var attempt by mutableIntStateOf(0)
        private set
    private fun checkManifestKey()=runCatching{
        val value=app.packageManager.getApplicationInfo(app.packageName,PackageManager.GET_META_DATA)
            .metaData?.getString("com.google.android.geo.API_KEY")
        !value.isNullOrBlank()&&value!="DEFAULT_API_KEY"
    }.getOrDefault(false)
    val googleKeyReady get()=BuildConfig.MAPS_CONFIGURED&&manifestKeyPresent
    val availability get()=googleMapAvailability(googleKeyReady,playServices,failure!=null)
    val guidanceAvailability get()=googleGuidanceAvailability(BuildConfig.GOOGLE_NAVIGATION_PREVIEW,BuildConfig.GOOGLE_NAVIGATION_AUTHORIZED,googleKeyReady,playServices)
    private fun checkServices()=runCatching{
        GoogleApiAvailability.getInstance().isGooglePlayServicesAvailable(app)==ConnectionResult.SUCCESS
    }.getOrDefault(false)
    fun retry(){loaded=false;failure=null;manifestKeyPresent=checkManifestKey();playServices=checkServices();attempt++}
    fun markLoaded(){loaded=true}
    fun fail(reason:String){loaded=false;failure=reason}
}

@Composable fun ProviderMap(controller:BaseMapController,fix:Fix?,route:DrivingRoute?,modifier:Modifier,progress:Progress?,onPin:(Coordinates)->Unit,destinationReview:Destination?=null,unavailableUiOwnedByOverlay:Boolean=false){
    val attempt=controller.attempt
    val slotToken=remember{Any()}
    val slotModifier=modifier.semantics{this[MapSlotIdentity]=System.identityHashCode(slotToken)}
    if(controller.availability==GoogleMapAvailability.READY){
        key(attempt){
            // Google Maps is the only displayed map. The SDK supplies its own
            // route and navigation UI in GoogleNavPreviewActivity; never overlay
            // old third-party route geometry on this renderer.
            GoogleBaseMap(fix,null,null,slotModifier,onPin,{if(controller.attempt==attempt)controller.markLoaded()},
                {reason->if(controller.attempt==attempt)controller.fail(reason)},destinationReview)
        }
    }else{
        BoxWithConstraints(slotModifier.background(MaterialTheme.colorScheme.surfaceContainerLowest)
            .testTag("google-map-unavailable")){
            if(!unavailableUiOwnedByOverlay){
            val portraitStack=maxWidth<520.dp&&maxHeight>=340.dp
            val landscapeWide=maxWidth>=520.dp&&maxHeight<460.dp
            val compact=maxHeight<300.dp||portraitStack
            val alignment=when{
                portraitStack->Alignment.TopCenter
                landscapeWide->Alignment.TopEnd
                else->Alignment.Center
            }
            Column(Modifier.align(alignment)
                .widthIn(max=if(landscapeWide)300.dp else 360.dp)
                .padding(start=16.dp,end=if(landscapeWide)24.dp else 16.dp,top=(if(portraitStack)132.dp else 16.dp)+LocalDriveChromeInset.current,bottom=16.dp),
                horizontalAlignment=Alignment.CenterHorizontally,
                verticalArrangement=Arrangement.spacedBy(if(compact)6.dp else 8.dp)){
                Text("Google Maps unavailable",style=if(compact)MaterialTheme.typography.titleMedium else MaterialTheme.typography.titleLarge)
                Text(controller.availability.message,style=if(compact)MaterialTheme.typography.bodySmall else MaterialTheme.typography.bodyMedium)
                LumaAction("Retry Google Maps",controller::retry,modifier=Modifier.testTag("google-map-retry"))
            }
            }
        }
    }
}

@Composable fun MapProviderSettings(controller:BaseMapController,routeSource:String?=null){
    val context=LocalContext.current
    val c=MaterialTheme.colorScheme
    var showIdentity by remember{mutableStateOf(false)}
    Column(Modifier.fillMaxWidth().testTag("map-provider-settings"),verticalArrangement=Arrangement.spacedBy(8.dp)){
        Text("Google navigation",style=MaterialTheme.typography.titleLarge)
        Text(if(controller.loaded)"Google Maps · last load succeeded" else controller.availability.message,
            style=MaterialTheme.typography.titleMedium,color=c.primary)
        LumaAction("Retry Google Maps",controller::retry,primary=true)
        HorizontalDivider()
        Text("Destination search · Google Places",style=MaterialTheme.typography.titleMedium)
        LumaAction("Check Google Places",{
            runCatching{context.startActivity(Intent(context,GooglePlacesCheckActivity::class.java))}
        },enabled=controller.googleKeyReady&&controller.playServices,modifier=Modifier.testTag("places-service-check"))
        Text("Parked verification of autocomplete and Place Details. Search is available from the launcher when the key and services are configured.",style=MaterialTheme.typography.bodySmall,color=c.onSurfaceVariant)
        Text("Turn-by-turn · Google Navigation SDK",style=MaterialTheme.typography.titleMedium)
        Text(controller.guidanceAvailability.message,style=MaterialTheme.typography.bodyMedium,modifier=Modifier.testTag("google-guidance-status"))
        Text(if(controller.googleKeyReady)"API key is present. A successful live request is required to verify authorization." else "No usable Google API key was included in this APK.",
            style=MaterialTheme.typography.bodySmall,color=c.onSurfaceVariant,modifier=Modifier.testTag("google-key-status"))
        Text(if(controller.playServices)"Google Play services available" else "Google Play services unavailable",
            style=MaterialTheme.typography.bodySmall,modifier=Modifier.testTag("google-services-status"))
        TextButton(onClick={showIdentity=!showIdentity},modifier=Modifier.heightIn(min=48.dp).testTag("google-identity-toggle")){
            Text(if(showIdentity)"Hide Android API identity" else "Show Android API identity")
        }
        if(showIdentity){
            val identity=remember(context){GoogleAndroidIdentity.read(context)}
            Text("Android API restriction",style=MaterialTheme.typography.titleMedium)
            Text(identity.packageName,modifier=Modifier.testTag("google-identity-package"))
            Text(identity.sha1?:"Certificate unavailable or multiple signers",modifier=Modifier.testTag("google-identity-sha1"))
            Text(when{
                identity.matchesRelease->"Matches the verified LumaOS release identity."
                identity.packageName.endsWith(".debug")->"Debug identity: not the signed release restriction."
                else->"Release identity not confirmed. Check the installed APK."
            },style=MaterialTheme.typography.bodySmall)
            Text("Compare this package and SHA-1 in Google Cloud. A match does not verify billing, API eligibility or service access.",style=MaterialTheme.typography.bodySmall,color=c.onSurfaceVariant)
        }
    }
}
