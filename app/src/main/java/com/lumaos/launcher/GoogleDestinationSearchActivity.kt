package com.lumaos.launcher

import android.content.Intent
import android.content.pm.PackageManager
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.isSystemInDarkTheme
import com.lumaos.launcher.ui.*
import com.lumaos.launcher.core.ThemeMode
import com.lumaos.launcher.core.darkTheme
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.google.android.gms.common.ConnectionResult
import com.google.android.gms.common.GoogleApiAvailability
import com.google.android.libraries.places.api.Places
import com.google.android.libraries.places.api.model.Place
import com.google.android.libraries.places.api.net.FetchPlaceRequest
import com.google.android.libraries.places.widget.PlaceAutocomplete
import com.lumaos.launcher.core.googleVerifiedPlaceSelection

/** Google-owned autocomplete and one Place Details request. No alternate
 * geocoder, query log, recent destination cache or persistent Places content. */
class GoogleDestinationSearchActivity:ComponentActivity(){
    private var status by mutableStateOf("Opening Google Places")
    private var busy by mutableStateOf(false)
    private var generation=0
    private var closed=false
    private val handler=Handler(Looper.getMainLooper())
    private var timeout:Runnable?=null
    private fun clearTimeout(){timeout?.let{handler.removeCallbacks(it)};timeout=null}
    private fun fail(attempt:Int,message:String){
        if(closed||attempt!=generation)return
        generation++;clearTimeout();busy=false;status=message
    }
    private val search=registerForActivityResult(ActivityResultContracts.StartActivityForResult()){result->
        if(closed||!busy)return@registerForActivityResult
        val attempt=generation
        val data=result.data
        if(result.resultCode==RESULT_CANCELED){finish();return@registerForActivityResult}
        if(result.resultCode!=RESULT_OK||data==null){
            fail(attempt,"Google search could not complete. Check the connection and API access.")
            return@registerForActivityResult
        }
        val prediction=runCatching{PlaceAutocomplete.getPredictionFromIntent(data)}.getOrNull()
        val id=prediction?.placeId
        if(id.isNullOrBlank()){fail(attempt,"No destination was returned.");return@registerForActivityResult}
        status="Checking destination with Google"
        clearTimeout()
        timeout=Runnable{fail(attempt,"Google Place Details timed out. Retry when connected.")}.also{handler.postDelayed(it,20_000L)}
        runCatching{
            val request=FetchPlaceRequest.builder(id,listOf(Place.Field.ID,Place.Field.LOCATION))
            PlaceAutocomplete.getSessionTokenFromIntent(data)?.let{request.setSessionToken(it)}
            Places.createClient(this).fetchPlace(request.build()).addOnSuccessListener{response->
                if(closed||attempt!=generation)return@addOnSuccessListener
                val place=response.place
                val loc=place.location
                val selected=if(loc!=null)googleVerifiedPlaceSelection(id,place.id,loc.latitude,loc.longitude) else null
                if(selected==null){fail(attempt,"Google did not return a valid destination.");return@addOnSuccessListener}
                clearTimeout();generation++;busy=false
                // Return ephemeral data only to the internal launcher.
                setResult(RESULT_OK,Intent().putExtra("place_id",selected.placeId)
                    .putExtra("latitude",selected.point.lat).putExtra("longitude",selected.point.lon))
                finish()
            }.addOnFailureListener{fail(attempt,"Google Place Details failed. Check Places API (New), billing and key restrictions.")}
        }.onFailure{fail(attempt,"Google Place Details could not start.")}
    }
    private fun start(){
        if(closed||busy)return
        val attempt=++generation
        val key=runCatching{packageManager.getApplicationInfo(packageName,PackageManager.GET_META_DATA)
            .metaData?.getString("com.google.android.geo.API_KEY").orEmpty()}.getOrDefault("")
        if(!BuildConfig.MAPS_CONFIGURED||key.isBlank()||key=="DEFAULT_API_KEY"){
            fail(attempt,"Google API key is not configured in this APK.");return
        }
        if(!runCatching{GoogleApiAvailability.getInstance().isGooglePlayServicesAvailable(this)==ConnectionResult.SUCCESS}.getOrDefault(false)){
            fail(attempt,"Google Play services are unavailable.");return
        }
        busy=true;status="Opening Google Places"
        runCatching{
            if(!Places.isInitialized())Places.initializeWithNewPlacesApiEnabled(applicationContext,key)
            val builder=PlaceAutocomplete.IntentBuilder()
            intent.getStringExtra("initial_query")?.trim()?.take(150)?.takeIf{it.isNotEmpty()}?.let{builder.setInitialQuery(it)}
            intent.getStringExtra("country")?.takeIf{it=="IN"}?.let{builder.setCountries(listOf(it))}
            search.launch(builder.build(this))
        }.onFailure{fail(attempt,"Google autocomplete could not initialize.")}
    }
    override fun onCreate(savedInstanceState:Bundle?){
        super.onCreate(savedInstanceState)
        busy=savedInstanceState?.getBoolean("search_pending")==true
        setContent{
            val prefs=remember{getSharedPreferences("luma_ui",0)}
            val style=remember{if(!prefs.getBoolean("v4_design_selected",false))ShellStyle.EXPRESSIVE else ShellStyle.entries.firstOrNull{it.name==prefs.getString("shell_style",null)}?:ShellStyle.EXPRESSIVE}
            val palette=remember{prefs.getInt("palette",0).coerceIn(palettes.indices)}
            val mode=remember{ThemeMode.entries.firstOrNull{it.name==prefs.getString("theme_mode",null)}?:ThemeMode.DARK}
            val dark=darkTheme(mode,isSystemInDarkTheme(),java.util.Calendar.getInstance().get(java.util.Calendar.HOUR_OF_DAY))
            LumaTheme(palette,dark,style){
                Surface(Modifier.fillMaxSize()){
                    Column(Modifier.fillMaxSize().windowInsetsPadding(WindowInsets.safeDrawing).padding(24.dp).testTag("google-destination-search"),
                        verticalArrangement=Arrangement.Center,horizontalAlignment=Alignment.CenterHorizontally){
                        Text("Google Places",style=MaterialTheme.typography.headlineSmall)
                        Spacer(Modifier.height(12.dp))
                        Text(status,style=MaterialTheme.typography.bodyLarge)
                        if(busy){Spacer(Modifier.height(12.dp));CircularProgressIndicator()}
                        Spacer(Modifier.height(20.dp))
                        Button(onClick=::start,enabled=!busy,modifier=Modifier.heightIn(min=48.dp)){Text("Retry Google search")}
                        TextButton(onClick={finish()},modifier=Modifier.heightIn(min=48.dp)){Text("Back")}
                    }
                }
            }
        }
        if(savedInstanceState==null)start()
        else if(busy){
            val attempt=generation
            timeout=Runnable{fail(attempt,"Search interrupted. Retry Google search.")}.also{handler.postDelayed(it,60_000L)}
        }
    }
    override fun onSaveInstanceState(outState:Bundle){outState.putBoolean("search_pending",busy);super.onSaveInstanceState(outState)}
    override fun onDestroy(){closed=true;generation++;clearTimeout();super.onDestroy()}
}
