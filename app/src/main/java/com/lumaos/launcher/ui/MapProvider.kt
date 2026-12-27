package com.lumaos.launcher.ui

import android.content.Context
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
import com.lumaos.launcher.core.*
import com.lumaos.launcher.data.OfflineAssets

/** A failed Google attempt is sticky for this session, avoiding repeated GPU churn.
 * The user can explicitly retry without restarting navigation. */
class BaseMapController(context: Context, initial: BaseMapPreference, private val onSave:(BaseMapPreference)->Unit) {
    private val app = context.applicationContext
    var preference by mutableStateOf(initial)
        private set
    var failure by mutableStateOf<String?>(null)
        private set
    var playServices by mutableStateOf(checkServices())
        private set
    var loaded by mutableStateOf(false)
    private set
    private fun checkServices() = BuildConfig.MAPS_CONFIGURED && runCatching {
        GoogleApiAvailability.getInstance().isGooglePlayServicesAvailable(app) == ConnectionResult.SUCCESS
    }.getOrDefault(false)
    fun select(next: BaseMapPreference) { preference = next; onSave(next); retry() }
    fun retry() { loaded = false; failure = null; playServices = checkServices() }
    fun markLoaded() { loaded = true }
    fun fail(reason:String) { loaded = false; failure = reason }
    fun decision(offline:Boolean) = chooseBaseMap(preference,offline,BuildConfig.MAPS_CONFIGURED,playServices,failure)
}

@Composable fun ProviderMap(controller:BaseMapController, fix:Fix?,route:DrivingRoute?,modifier:Modifier,progress:Progress?,onPin:(Coordinates)->Unit){
    val context=LocalContext.current
    val offline by remember{OfflineAssets.get(context)}.state.collectAsStateWithLifecycle()
    val decision=controller.decision(offline.mapEnabled && offline.mapPath!=null)
    when(decision.source){
        BaseMapSource.GOOGLE -> GoogleBaseMap(fix,route,progress,modifier,onPin,controller::markLoaded,controller::fail)
        else -> LiveMap(fix,route,modifier,progress,onPin)
    }
}
@OptIn(ExperimentalLayoutApi::class)
@Composable fun MapProviderSettings(controller:BaseMapController){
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
                FilterChip(selected=controller.preference==p,onClick={controller.select(p)},label={Text(p.label)},modifier=Modifier.heightIn(min=48.dp))
            }
        }
        if(controller.failure!=null||!controller.playServices&&BuildConfig.MAPS_CONFIGURED)OutlinedButton(onClick=controller::retry,modifier=Modifier.heightIn(min=48.dp)){Text("Retry Google Maps")}
        Text("Google Maps supplies the basemap. LumaOS calculates routes, searches and turn guidance with its existing navigation engine. Free and offline maps remain available.",style=MaterialTheme.typography.bodySmall,color=c.onSurfaceVariant)
        Text(if(BuildConfig.MAPS_CONFIGURED)"Android Maps key included in this build" else "No Android Maps key included. Configure the repository’s MAPS_API_KEY secret for the signed release.",style=MaterialTheme.typography.bodySmall,color=c.onSurfaceVariant)
    }
}
