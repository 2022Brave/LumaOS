package com.lumaos.launcher

import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.google.android.gms.common.ConnectionResult
import com.google.android.gms.common.GoogleApiAvailability
import com.google.android.libraries.places.api.Places
import com.google.android.libraries.places.api.model.Place
import com.google.android.libraries.places.api.net.FetchPlaceRequest
import com.google.android.libraries.places.widget.PlaceAutocomplete
import com.lumaos.launcher.core.PlacesCheckPhase
import com.lumaos.launcher.core.PlacesCheckState
import com.lumaos.launcher.core.ThemeMode
import com.lumaos.launcher.core.darkTheme
import com.lumaos.launcher.ui.*
import com.lumaos.launcher.ui.design.LumaAction
import java.util.Calendar

/**
 * Parked-only, explicit SDK verification. The official Google widget handles prediction
 * attribution. We request only the selected ID, discard it, and display no Places content
 * in the launcher, non-Google renderer, recent destinations, journey or diagnostics.
 */
class GooglePlacesCheckActivity:ComponentActivity(){
    private var check by mutableStateOf(PlacesCheckState())
    private val handler=Handler(Looper.getMainLooper())
    private var timeout:Runnable?=null
    private var closed=false
    private fun key():String=runCatching{
        packageManager.getApplicationInfo(packageName,PackageManager.GET_META_DATA)
            .metaData?.getString("com.google.android.geo.API_KEY").orEmpty()
    }.getOrDefault("")
    private fun localReady():Boolean=BuildConfig.MAPS_CONFIGURED&&key().let{it.isNotBlank()&&it!="DEFAULT_API_KEY"}&&runCatching{
        GoogleApiAvailability.getInstance().isGooglePlayServicesAvailable(this)==ConnectionResult.SUCCESS
    }.getOrDefault(false)

    private fun cancelTimeout(){timeout?.let{handler.removeCallbacks(it)};timeout=null}
    private fun finishCheck(attempt:Long,expected:PlacesCheckPhase,result:PlacesCheckPhase){
        if(closed||isFinishing||isDestroyed)return
        val next=check.finish(attempt,expected,result)
        if(next==check)return
        cancelTimeout();check=next
    }
    private val search=registerForActivityResult(ActivityResultContracts.StartActivityForResult()){result->
        if(closed||check.phase!=PlacesCheckPhase.SEARCHING)return@registerForActivityResult
        val attempt=check.attempt
        val data=result.data
        if(result.resultCode==RESULT_CANCELED){
            finishCheck(attempt,PlacesCheckPhase.SEARCHING,PlacesCheckPhase.CANCELLED)
            return@registerForActivityResult
        }
        if(result.resultCode!=RESULT_OK||data==null){
            finishCheck(attempt,PlacesCheckPhase.SEARCHING,PlacesCheckPhase.SEARCH_FAILED)
            return@registerForActivityResult
        }
        val prediction=runCatching{PlaceAutocomplete.getPredictionFromIntent(data)}.getOrNull()
        val selectedId=prediction?.placeId
        if(selectedId.isNullOrBlank()){
            finishCheck(attempt,PlacesCheckPhase.SEARCHING,PlacesCheckPhase.SEARCH_FAILED)
            return@registerForActivityResult
        }
        check=check.selected(attempt)
        timeout=Runnable{finishCheck(attempt,PlacesCheckPhase.DETAILS,PlacesCheckPhase.TIMED_OUT)}.also{handler.postDelayed(it,20_000L)}
        runCatching{
            val request=FetchPlaceRequest.builder(selectedId,listOf(Place.Field.ID))
            PlaceAutocomplete.getSessionTokenFromIntent(data)?.let{request.setSessionToken(it)}
            Places.createClient(this).fetchPlace(request.build())
                .addOnSuccessListener{response->
                    val valid=response.place.id==selectedId
                    finishCheck(attempt,PlacesCheckPhase.DETAILS,if(valid)PlacesCheckPhase.VERIFIED else PlacesCheckPhase.DETAILS_FAILED)
                }.addOnFailureListener{
                    finishCheck(attempt,PlacesCheckPhase.DETAILS,PlacesCheckPhase.DETAILS_FAILED)
                }
        }.onFailure{finishCheck(attempt,PlacesCheckPhase.DETAILS,PlacesCheckPhase.DETAILS_FAILED)}
    }
    private fun startCheck(){
        if(closed||check.busy)return
        check=check.begin()
        val attempt=check.attempt
        if(!localReady()){
            finishCheck(attempt,PlacesCheckPhase.SEARCHING,PlacesCheckPhase.LOCAL_BLOCKED)
            return
        }
        runCatching{
            if(!Places.isInitialized())Places.initializeWithNewPlacesApiEnabled(applicationContext,key())
            search.launch(PlaceAutocomplete.IntentBuilder().build(this))
        }.onFailure{finishCheck(attempt,PlacesCheckPhase.SEARCHING,PlacesCheckPhase.INIT_FAILED)}
    }
    private fun openPolicy(url:String){
        runCatching{startActivity(Intent(Intent.ACTION_VIEW,Uri.parse(url)))}
    }
    override fun onCreate(savedInstanceState:Bundle?){
        super.onCreate(savedInstanceState)
        setContent{
            val prefs=remember{getSharedPreferences("luma_ui",0)}
            val style=remember{if(!prefs.getBoolean("v4_design_selected",false))ShellStyle.EXPRESSIVE else ShellStyle.entries.firstOrNull{it.name==prefs.getString("shell_style",null)}?:ShellStyle.EXPRESSIVE}
            val palette=remember{prefs.getInt("palette",0).coerceIn(palettes.indices)}
            val mode=remember{ThemeMode.entries.firstOrNull{it.name==prefs.getString("theme_mode",null)}?:ThemeMode.DARK}
            val dark=darkTheme(mode,isSystemInDarkTheme(),Calendar.getInstance().get(Calendar.HOUR_OF_DAY))
            LumaTheme(palette,dark,style){
                V4Backdrop(Modifier.fillMaxSize().windowInsetsPadding(WindowInsets.safeDrawing)){
                    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp).testTag("google-places-check"),
                        verticalArrangement=Arrangement.spacedBy(16.dp)){
                        LumaAction("Back",{finish()})
                        Text("Google Places",style=MaterialTheme.typography.headlineMedium)
                        Text(check.phase.message,style=MaterialTheme.typography.titleMedium,
                            color=MaterialTheme.colorScheme.primary,modifier=Modifier.testTag("places-check-status"))
                        Text("While parked, open Google's destination search, type a place and select one result. Google receives the query and selected place; requests may be billed. LumaOS does not import or store the result.")
                        LumaAction(if(check.busy)"Checking…" else "Open Google autocomplete",::startCheck,
                            Modifier.fillMaxWidth(),enabled=!check.busy,primary=true)
                        Text("This checks Places API access only. Navigation SDK eligibility, route guidance and map rendering are separate.")
                        LumaAction("LumaOS usage terms",{openPolicy("https://github.com/2022Brave/LumaOS/blob/main/TERMS.md")})
                        LumaAction("LumaOS privacy policy",{openPolicy("https://github.com/2022Brave/LumaOS/blob/main/PRIVACY.md")})
                        LumaAction("Google Maps Platform terms",{openPolicy("https://cloud.google.com/maps-platform/terms")})
                        LumaAction("Google privacy policy",{openPolicy("https://policies.google.com/privacy")})
                    }
                }
            }
        }
    }
    override fun onDestroy(){closed=true;cancelTimeout();super.onDestroy()}
}
