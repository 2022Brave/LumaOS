package com.lumaos.launcher

import android.Manifest
import android.content.pm.PackageManager
import android.content.res.Configuration
import android.os.Bundle
import android.view.KeyEvent
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.ui.Alignment
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.testTag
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
import com.lumaos.launcher.ui.*
import com.lumaos.launcher.ui.design.LumaAction
import com.lumaos.launcher.core.*

/** Isolated preview: never calls Google services in a CI/unauthorized build. */
class GoogleNavPreviewActivity:ComponentActivity(){
    private val remoteMediaKeys=ForegroundMediaKeys()
    override fun dispatchKeyEvent(event:KeyEvent):Boolean=remoteMediaKeys.dispatch(event)||super.dispatchKeyEvent(event)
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
    private var metrics by mutableStateOf<GoogleJourneyMetrics?>(null)
    private var arrivalListener:Navigator.ArrivalListener?=null
    private var remainingListener:Navigator.RemainingTimeOrDistanceChangedListener?=null
    private var routeListener:Navigator.RouteChangedListener?=null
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
        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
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
            val prefs=remember{getSharedPreferences("luma_ui",0)}
            val style=remember{if(!prefs.getBoolean("v4_design_selected",false))ShellStyle.EXPRESSIVE else ShellStyle.entries.firstOrNull{it.name==prefs.getString("shell_style",null)}?:ShellStyle.EXPRESSIVE}
            val palette=remember{prefs.getInt("palette",0).coerceIn(palettes.indices)}
            val mode=remember{ThemeMode.entries.firstOrNull{it.name==prefs.getString("theme_mode",null)}?:ThemeMode.DARK}
            val dark=darkTheme(mode,isSystemInDarkTheme(),java.util.Calendar.getInstance().get(java.util.Calendar.HOUR_OF_DAY))
            val portrait=LocalConfiguration.current.orientation!=Configuration.ORIENTATION_LANDSCAPE
            val playerLayout=remember(style,portrait){loadDriveMedia(prefs,portrait,style)}
            val rightHandDrive=intent.getBooleanExtra("right_hand_drive",true)
            LumaTheme(palette,dark,style){
                val media by MediaBridge.state.collectAsStateWithLifecycle()
                var notices by remember{mutableStateOf<String?>(null)}
                var musicInfo by remember{mutableStateOf(false)}
                V4Backdrop(Modifier.fillMaxSize().windowInsetsPadding(WindowInsets.safeDrawing)){
                    Column(Modifier.fillMaxSize().testTag("google-drive-preview"),verticalArrangement=Arrangement.spacedBy(4.dp)){
                        Row(Modifier.fillMaxWidth().padding(horizontal=8.dp),verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(8.dp)){
                            LumaAction("Back",{finish()})
                            Column(Modifier.weight(1f)){
                                Text(status,style=MaterialTheme.typography.bodyMedium)
                                if(destination.isNotBlank())Text(destination,style=MaterialTheme.typography.titleMedium,maxLines=1,overflow=androidx.compose.ui.text.style.TextOverflow.Ellipsis)
                            }
                            if(BuildConfig.GOOGLE_NAVIGATION_AUTHORIZED)LumaAction("Notices",{
                                notices=runCatching{listOf("NOTICE.txt","LICENSES.txt").joinToString("\n\n"){assets.open("google-nav/$it").bufferedReader().use{r->r.readText()}}}.getOrDefault("Legal notices unavailable")
                            })
                        }
                        if(guiding)metrics?.let{m->
                            Row(Modifier.fillMaxWidth().padding(horizontal=8.dp),horizontalArrangement=Arrangement.spacedBy(8.dp)){
                                V4Metric(m.distanceLabel(),"Remaining",Modifier.weight(1f))
                                V4Metric(m.durationLabel(),"Est. time",Modifier.weight(1f))
                                V4Metric(m.arrivalLabel(),"Est. arrival",Modifier.weight(1f))
                            }
                        }
                        if(ready)Row(Modifier.fillMaxWidth().padding(horizontal=8.dp),horizontalArrangement=Arrangement.spacedBy(8.dp)){
                            LumaAction("Search Google Places",{runCatching{search.launch(PlaceAutocomplete.IntentBuilder().build(this@GoogleNavPreviewActivity))}.onFailure{status="Google Places search unavailable."}},
                                Modifier.weight(1f),enabled=!busy&&!guiding)
                            LumaAction(if(guiding)"End guidance" else if(busy)"Cancel" else "Start guidance",{
                                if(guiding||busy)stop()else start()
                            },Modifier.weight(1f),enabled=guiding||busy||placeId!=null,primary=true)
                        }
                        BoxWithConstraints(Modifier.weight(1f).fillMaxWidth()){
                            val region=resolveDriveMediaRegion(maxWidth.value,maxHeight.value,playerLayout,rightHandDrive)
                            val player:@Composable (Modifier)->Unit={m->
                                Column(m,verticalArrangement=Arrangement.spacedBy(4.dp)){
                                    if(region.side&&media.packageName!=null){
                                        Text(media.title.ifBlank{"Now playing"},Modifier.padding(horizontal=8.dp),style=MaterialTheme.typography.titleMedium,maxLines=1,overflow=androidx.compose.ui.text.style.TextOverflow.Ellipsis)
                                        Text(media.artist,Modifier.padding(horizontal=8.dp),style=MaterialTheme.typography.bodySmall,maxLines=1,overflow=androidx.compose.ui.text.style.TextOverflow.Ellipsis)
                                    }
                                    V4MiniPlayer(media,Modifier.fillMaxWidth(),onMusic={musicInfo=true},compact=region.side)
                                }
                            }
                            Column(Modifier.fillMaxSize(),verticalArrangement=Arrangement.spacedBy(4.dp)){
                                Row(Modifier.weight(1f).fillMaxWidth(),verticalAlignment=Alignment.Bottom,horizontalArrangement=Arrangement.spacedBy(4.dp)){
                                    if(region.side&&!region.right)player(Modifier.width(region.width.dp))
                                    // Keep Google's native surface, maneuvers, attribution and map controls unobstructed.
                                    key("native-google-view"){
                                        val current=navView
                                        if(current!=null)AndroidView(factory={current},modifier=Modifier.weight(1f).fillMaxHeight())
                                        else Box(Modifier.weight(1f).fillMaxHeight(),contentAlignment=Alignment.Center){
                                            Text("Google guidance is not enabled in this build.",Modifier.padding(16.dp),style=MaterialTheme.typography.titleMedium)
                                        }
                                    }
                                    if(region.side&&region.right)player(Modifier.width(region.width.dp))
                                }
                                if(!region.side)Box(Modifier.fillMaxWidth(),contentAlignment=if(region.right)Alignment.CenterEnd else Alignment.CenterStart){
                                    player(Modifier.width(region.width.dp).padding(horizontal=4.dp))
                                }
                            }
                        }
                    }
                    notices?.let{value->AlertDialog(onDismissRequest={notices=null},title={Text("Google SDK notices")},text={Text(value,Modifier.verticalScroll(rememberScrollState()))},confirmButton={TextButton(onClick={notices=null}){Text("Close")}})}
                    if(musicInfo)AlertDialog(onDismissRequest={musicInfo=false},title={Text(media.title.ifBlank{"No audio playing"})},
                        text={Text(media.artist.ifBlank{"Use the active Bluetooth or local audio player."})},
                        confirmButton={TextButton(onClick={musicInfo=false}){Text("Close")}})
                }
            }
        }
    }
    private fun refreshMetrics(){
        if(!guiding||closed)return
        metrics=runCatching{navigator?.currentTimeAndDistance?.let{GoogleJourneyMetrics.from(it.meters,it.seconds)}}.getOrNull()
    }
    private fun attachListeners(n:Navigator){
        detachListeners(n)
        val arrival=Navigator.ArrivalListener{event->
            if(!closed&&guiding&&event.isFinalDestination){
                stop()
                placeId=null
                status="Arrived at destination"
            }
        }
        val remaining=Navigator.RemainingTimeOrDistanceChangedListener{refreshMetrics()}
        val changed=Navigator.RouteChangedListener{refreshMetrics()}
        arrivalListener=arrival;remainingListener=remaining;routeListener=changed
        n.addArrivalListener(arrival)
        n.addRemainingTimeOrDistanceChangedListener(10,25,remaining)
        n.addRouteChangedListener(changed)
    }
    private fun detachListeners(n:Navigator){
        arrivalListener?.let{runCatching{n.removeArrivalListener(it)}}
        remainingListener?.let{runCatching{n.removeRemainingTimeOrDistanceChangedListener(it)}}
        routeListener?.let{runCatching{n.removeRouteChangedListener(it)}}
        arrivalListener=null;remainingListener=null;routeListener=null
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
            runCatching{n.setDestination(waypoint).setOnResultListener{routeStatus->
                if(!closed&&request==generation){
                    busy=false
                    if(routeStatus==Navigator.RouteStatus.OK){
                        runCatching{guiding=true;n.startGuidance();refreshMetrics();status="Google guidance active"}.onFailure{guiding=false;metrics=null;status="Google could not start guidance"}
                    }else status="Google route unavailable: ${routeStatus.name}"
                }
            }}.onFailure{if(!closed&&request==generation){busy=false;metrics=null;status="Google route request failed"}}
        }
        navigator?.let{route(it);return}
        runCatching{NavigationApi.getNavigator(this,object:NavigationApi.NavigatorListener{
            override fun onNavigatorReady(n:Navigator){
                if(closed||isFinishing){n.cleanup();return}
                if(request!=generation){if(navigator==null){navigator=n;attachListeners(n)};return}
                navigator=n;attachListeners(n);route(n)
            }
            override fun onError(errorCode:Int){
                if(!closed&&request==generation){busy=false;status="Google Navigator initialization error ($errorCode)"}
            }
        })}.onFailure{if(!closed&&request==generation){busy=false;status="Google Navigator initialization failed"}}
    }
    private fun stop(){
        ++generation;++searchGeneration;busy=false;guiding=false;metrics=null
        navigator?.let{n->runCatching{n.stopGuidance();n.clearDestinations()}}
        status="Guidance ended"
    }
    override fun onStart(){super.onStart();navView?.onStart()}
    override fun onResume(){super.onResume();navView?.onResume()}
    override fun onPause(){navView?.onPause();super.onPause()}
    override fun onStop(){remoteMediaKeys.clear();navView?.onStop();super.onStop()}
    override fun onSaveInstanceState(outState:Bundle){navView?.let{val state=Bundle();it.onSaveInstanceState(state);outState.putBundle("google_nav_view",state)};super.onSaveInstanceState(outState)}
    override fun onConfigurationChanged(newConfig:Configuration){super.onConfigurationChanged(newConfig);navView?.onConfigurationChanged(newConfig)}
    override fun onTrimMemory(level:Int){super.onTrimMemory(level);navView?.onTrimMemory(level)}
    override fun onDestroy(){closed=true;stop();navigator?.let{n->detachListeners(n);runCatching{n.cleanup()}};navView?.onDestroy();navView=null;navigator=null;super.onDestroy()}
}
