package com.lumaos.launcher

import android.Manifest
import android.content.pm.PackageManager
import android.content.res.Configuration
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.google.android.gms.common.ConnectionResult
import com.google.android.gms.common.GoogleApiAvailability
import com.google.android.libraries.navigation.NavigationApi
import com.google.android.libraries.navigation.NavigationView
import com.google.android.libraries.navigation.Navigator
import com.google.android.libraries.navigation.Waypoint
import com.google.android.libraries.places.api.Places
import com.google.android.libraries.places.api.model.Place
import com.google.android.libraries.places.api.net.FetchPlaceRequest
import com.google.android.libraries.places.widget.PlaceAutocomplete
import com.lumaos.launcher.ui.V4MiniPlayer

/** Isolated preview: never calls Google services in a CI/unauthorized build. */
class GoogleNavPreviewActivity:ComponentActivity(){
    private var navView:NavigationView?=null
    private var navigator:Navigator?=null
    private var status by mutableStateOf("Google navigation preview")
    private var placeId by mutableStateOf<String?>(null)
    private var destination by mutableStateOf("")
    private var ready by mutableStateOf(false)
    private var busy by mutableStateOf(false)
    private var guiding by mutableStateOf(false)
    private var generation=0
    private var closed=false
    private var searchGeneration=0
    private val search=registerForActivityResult(ActivityResultContracts.StartActivityForResult()){result->
        val data=result.data
        if(result.resultCode==RESULT_OK&&data!=null&&!closed){
            val prediction=PlaceAutocomplete.getPredictionFromIntent(data)
            if(prediction==null){status="No place selected";return@registerForActivityResult}
            val title=prediction.getPrimaryText(null).toString()
            val token=PlaceAutocomplete.getSessionTokenFromIntent(data)
            val request=FetchPlaceRequest.builder(prediction.placeId,listOf(Place.Field.ID,Place.Field.LOCATION))
            if(token!=null)request.setSessionToken(token)
            val id=++searchGeneration
            busy=true;placeId=null;destination="";status="Checking selected destination"
            Places.createClient(this).fetchPlace(request.build()).addOnSuccessListener{
                if(!closed&&id==searchGeneration){
                    busy=false
                    if(it.place.location==null){status="Place location unavailable";return@addOnSuccessListener}
                    placeId=prediction.placeId;destination=title;status="Ready to start Google guidance"
                }
            }.addOnFailureListener{
                if(!closed&&id==searchGeneration){busy=false;status="Place Details failed. Verify Places API (New), billing and key restrictions."}
            }
        }else if(result.resultCode!=RESULT_CANCELED&&!closed)status="Google destination search could not complete"
    }
    private val permission=registerForActivityResult(ActivityResultContracts.RequestMultiplePermissions()){
        status=if(hasFineLocation())"Location granted. Select Start guidance." else "Precise location is required."
    }
    private fun hasFineLocation()=checkSelfPermission(Manifest.permission.ACCESS_FINE_LOCATION)==PackageManager.PERMISSION_GRANTED
    private fun key():String=packageManager.getApplicationInfo(packageName,PackageManager.GET_META_DATA).metaData?.getString("com.google.android.geo.API_KEY").orEmpty()
    override fun onCreate(savedInstanceState:Bundle?){
        super.onCreate(savedInstanceState)
        val blocked=when{
            !BuildConfig.GOOGLE_NAVIGATION_AUTHORIZED->"Google Navigation SDK preview is compile-only. Confirm commercial eligibility and SDK notices before enabling."
            !BuildConfig.MAPS_CONFIGURED||key().isBlank()->"No Google API key was injected into this APK."
            GoogleApiAvailability.getInstance().isGooglePlayServicesAvailable(this)!=ConnectionResult.SUCCESS->"Google Play services unavailable on this device."
            else->null
        }
        if(blocked!=null)status=blocked else try{
            if(!Places.isInitialized())Places.initializeWithNewPlacesApiEnabled(applicationContext,key())
            navView=NavigationView(this).apply{onCreate(savedInstanceState?.getBundle("google_nav_view"))}
            status="Search for a destination. Start guidance only when ready."
            ready=true
        }catch(_:Exception){status="Google SDK initialization failed. Check the device and API configuration."}
        setContent{
            MaterialTheme(colorScheme=darkColorScheme()){
                val media by MediaBridge.state.collectAsStateWithLifecycle()
                var notices by remember{mutableStateOf<String?>(null)}
                Column(Modifier.fillMaxSize().windowInsetsPadding(WindowInsets.safeDrawing),verticalArrangement=Arrangement.spacedBy(4.dp)){
                    Row(Modifier.fillMaxWidth().padding(horizontal=8.dp),horizontalArrangement=Arrangement.spacedBy(8.dp)){
                        Button(onClick={finish()},modifier=Modifier.heightIn(min=56.dp)){Text("Back")}
                        Text(status,Modifier.weight(1f),style=MaterialTheme.typography.bodyLarge)
                        if(BuildConfig.GOOGLE_NAVIGATION_AUTHORIZED)TextButton(onClick={
                            notices=runCatching{listOf("NOTICE.txt","LICENSES.txt").joinToString("\n\n"){assets.open("google-nav/$it").bufferedReader().use{r->r.readText()}}}.getOrDefault("Legal notices unavailable")
                        }){Text("Notices")}
                    }
                    navView?.let{view->AndroidView(factory={view},modifier=Modifier.weight(1f).fillMaxWidth())}
                    if(navView==null)Spacer(Modifier.weight(1f))
                    if(ready){
                        if(destination.isNotBlank())Text(destination,Modifier.padding(horizontal=8.dp),style=MaterialTheme.typography.titleMedium)
                        Row(Modifier.fillMaxWidth().padding(horizontal=8.dp),horizontalArrangement=Arrangement.spacedBy(8.dp)){
                            Button(onClick={search.launch(PlaceAutocomplete.IntentBuilder().build(this@GoogleNavPreviewActivity))},
                                enabled=!busy&&!guiding,modifier=Modifier.weight(1f).heightIn(min=56.dp)){Text("Search")}
                            Button(onClick={if(guiding)stop()else start()},enabled=!busy&&(guiding||placeId!=null),modifier=Modifier.weight(1f).heightIn(min=56.dp)){Text(if(guiding)"End guidance"else "Start guidance")}
                        }
                    }
                    V4MiniPlayer(media,Modifier.fillMaxWidth().padding(horizontal=8.dp),onMusic={finish()})
                }
                notices?.let{value->AlertDialog(onDismissRequest={notices=null},title={Text("Google SDK notices")},text={Text(value,Modifier.verticalScroll(rememberScrollState()))},confirmButton={TextButton(onClick={notices=null}){Text("Close")}})}
            }
        }
    }
    private fun start(){
        val id=placeId?:return
        if(!ready||busy||guiding)return
        if(!hasFineLocation()){
            permission.launch(arrayOf(Manifest.permission.ACCESS_FINE_LOCATION,Manifest.permission.ACCESS_COARSE_LOCATION));return
        }
        busy=true;status="Preparing Google guidance"
        val request=++generation
        fun route(n:Navigator){
            if(closed||request!=generation)return
            val waypoint=try {
                Waypoint.builder().setPlaceIdString(id).build()
            } catch(_:Waypoint.UnsupportedPlaceIdException) {
                busy=false;status="Google Navigation does not support this place. Select another destination."
                return
            }
            n.setDestination(waypoint).setOnResultListener{routeStatus->
                if(!closed&&request==generation){
                    busy=false
                    if(routeStatus==Navigator.RouteStatus.OK){
                        n.startGuidance();guiding=true;status="Google guidance active"
                    }else status="Google route unavailable: ${routeStatus.name}"
                }
            }
        }
        navigator?.let{route(it);return}
        NavigationApi.getNavigator(this,object:NavigationApi.NavigatorListener{
            override fun onNavigatorReady(n:Navigator){
                if(closed||isFinishing){n.cleanup();return}
                navigator=n;route(n)
            }
            override fun onError(errorCode:Int){
                if(!closed&&request==generation){busy=false;status="Google Navigator initialization error ($errorCode)"}
            }
        })
    }
    private fun stop(){
        ++generation;busy=false;guiding=false
        navigator?.let{n->runCatching{n.stopGuidance();n.clearDestinations()}}
        status="Guidance ended"
    }
    override fun onStart(){super.onStart();navView?.onStart()}
    override fun onResume(){super.onResume();navView?.onResume()}
    override fun onPause(){navView?.onPause();super.onPause()}
    override fun onStop(){navView?.onStop();super.onStop()}
    override fun onSaveInstanceState(outState:Bundle){navView?.let{val state=Bundle();it.onSaveInstanceState(state);outState.putBundle("google_nav_view",state)};super.onSaveInstanceState(outState)}
    override fun onConfigurationChanged(newConfig:Configuration){super.onConfigurationChanged(newConfig);navView?.onConfigurationChanged(newConfig)}
    override fun onTrimMemory(level:Int){super.onTrimMemory(level);navView?.onTrimMemory(level)}
    override fun onDestroy(){closed=true;stop();navigator?.cleanup();navView?.onDestroy();navView=null;navigator=null;super.onDestroy()}
}
