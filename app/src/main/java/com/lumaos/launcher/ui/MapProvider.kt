package com.lumaos.launcher.ui

import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.google.android.gms.common.ConnectionResult
import com.google.android.gms.common.GoogleApiAvailability
import com.lumaos.launcher.BuildConfig
import com.lumaos.launcher.GooglePlacesCheckActivity
import com.lumaos.launcher.core.*
import com.lumaos.launcher.data.OfflineAssets
import com.lumaos.launcher.ui.design.LumaAction
import com.lumaos.launcher.ui.design.LumaChoice

/** A failed Google attempt is sticky for this session, avoiding repeated GPU churn.
 * The user can explicitly retry without restarting navigation. */
class BaseMapController(context: Context, initial: BaseMapPreference, private val onSave:(BaseMapPreference)->Unit) {
    private val app = context.applicationContext
    var preference by mutableStateOf(initial)
        private set
    var failure by mutableStateOf<String?>(null)
        private set
    var manifestKeyPresent by mutableStateOf(checkManifestKey())
        private set
    var playServices by mutableStateOf(checkServices())
        private set
    var loaded by mutableStateOf(false)
    private set
    /** Only booleans leave this check; never log or display the credential. */
    private fun checkManifestKey()=runCatching {
        val value=app.packageManager.getApplicationInfo(app.packageName,PackageManager.GET_META_DATA)
            .metaData?.getString("com.google.android.geo.API_KEY")
        !value.isNullOrBlank()&&value!="DEFAULT_API_KEY"
    }.getOrDefault(false)
    val googleKeyReady get()=BuildConfig.MAPS_CONFIGURED&&manifestKeyPresent
    private fun checkServices() = runCatching {
        GoogleApiAvailability.getInstance().isGooglePlayServicesAvailable(app) == ConnectionResult.SUCCESS
    }.getOrDefault(false)
    fun select(next: BaseMapPreference) { preference = next; onSave(next); retry() }
    fun retry() { loaded = false; failure = null; manifestKeyPresent=checkManifestKey(); playServices = checkServices() }
    fun markLoaded() { loaded = true }
    fun fail(reason:String) { loaded = false; failure = reason }
    fun decision(offline:Boolean) = chooseBaseMap(preference,offline,googleKeyReady,playServices,failure)
}

@Composable fun ProviderMap(controller:BaseMapController, fix:Fix?,route:DrivingRoute?,modifier:Modifier,progress:Progress?,onPin:(Coordinates)->Unit,destinationReview:Destination?=null){
    val context=LocalContext.current
    val offline by remember{OfflineAssets.get(context)}.state.collectAsStateWithLifecycle()
    val decision=controller.decision(offline.mapEnabled && offline.mapPath!=null)
    when(decision.source){
        BaseMapSource.GOOGLE -> GoogleBaseMap(fix,route,progress,modifier,onPin,controller::markLoaded,controller::fail,destinationReview)
        else -> LiveMap(fix,route,modifier,progress,destinationReview=destinationReview,onPin=onPin)
    }
}
@OptIn(ExperimentalLayoutApi::class)
@Composable fun MapProviderSettings(controller:BaseMapController,routeSource:String?=null){
    val context=LocalContext.current
    val offline by remember{OfflineAssets.get(context)}.state.collectAsStateWithLifecycle()
    val decision=controller.decision(offline.mapEnabled && offline.mapPath!=null)
    val c=MaterialTheme.colorScheme
    Column(Modifier.fillMaxWidth().testTag("map-provider-settings"),verticalArrangement=Arrangement.spacedBy(8.dp)){
        Text("Map provider",style=MaterialTheme.typography.titleLarge)
        Text(if(decision.source==BaseMapSource.GOOGLE)if(controller.loaded)"Google Maps · last load succeeded" else "Google Maps · ready to try" else decision.source.label,style=MaterialTheme.typography.titleMedium,color=c.primary)
        decision.reason?.let{Text(it,style=MaterialTheme.typography.bodyMedium)}
        FlowRow(horizontalArrangement=Arrangement.spacedBy(8.dp)){
            BaseMapPreference.entries.forEach{p->
                LumaChoice(p.label,controller.preference==p,{controller.select(p)})
            }
        }
        if(controller.failure!=null||!controller.playServices&&controller.googleKeyReady)LumaAction("Retry Google Maps",controller::retry,primary=true)
        HorizontalDivider()
        Text("Destination search",style=MaterialTheme.typography.titleMedium)
        Text("Photon · OpenStreetMap; saved places remain available offline.",style=MaterialTheme.typography.bodyMedium)
        LumaAction("Check Google Places",{
            runCatching{context.startActivity(Intent(context,GooglePlacesCheckActivity::class.java))}
        },enabled=controller.googleKeyReady&&controller.playServices,modifier=Modifier.testTag("places-service-check"))
        Text("Parked check of Google autocomplete and Place Details; separate from route guidance. No selected result is saved or sent to the free map.",style=MaterialTheme.typography.bodySmall,color=c.onSurfaceVariant)
        Text("Route calculation",style=MaterialTheme.typography.titleMedium)
        Text(routeSource?.let{"Current route: $it"}?:"Valhalla / OSRM · offline graph when installed",style=MaterialTheme.typography.bodyMedium)
        Text("Native turn guidance: LumaOS. Google Maps provides the basemap only; its SDK key does not authorize Google Places, Routes or Navigation SDK automatically. External navigation supplies notification turns, not route geometry.",style=MaterialTheme.typography.bodySmall,color=c.onSurfaceVariant)
        Text(when{
            !BuildConfig.MAPS_CONFIGURED->"No Android Maps key included in this build. Debug test APKs normally omit the signed-release key."
            !controller.manifestKeyPresent->"Maps key configuration mismatch: Android manifest has no usable key."
            else->"Android Maps key is present in this APK. Google authorization is verified only by a successful map load."
        },style=MaterialTheme.typography.bodySmall,color=c.onSurfaceVariant,modifier=Modifier.testTag("google-key-status"))
        Text(if(controller.playServices)"Google Play services available" else "Google Play services unavailable",style=MaterialTheme.typography.bodySmall,modifier=Modifier.testTag("google-services-status"))
    }
}
