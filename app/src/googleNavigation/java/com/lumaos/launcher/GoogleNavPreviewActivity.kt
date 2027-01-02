package com.lumaos.launcher

import android.Manifest
import android.app.ActivityManager
import android.content.pm.PackageManager
import android.content.res.Configuration
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import android.location.Location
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
import com.google.android.libraries.navigation.RoadSnappedLocationProvider
import com.google.android.libraries.navigation.RoutingOptions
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
    private var selectedPoint by mutableStateOf<Coordinates?>(null)
    private var destination by mutableStateOf("")
    private var ready by mutableStateOf(false)
    private var placesVerified by mutableStateOf(false)
    private var routeVerified by mutableStateOf(false)
    private var safetyNotice by mutableStateOf(false)
    private var busy by mutableStateOf(false)
    private var guiding by mutableStateOf(false)
    private var generation=0
    private var closed=false
    private var searchGeneration=0
    private val acquisition=GoogleNavigatorAcquisition()
    private val routeEpoch=GoogleRouteEpoch()
    private var routeFuture:java.util.concurrent.Future<Navigator.RouteStatus>?=null
    private fun cancelRouteFuture(){val future=routeFuture;routeFuture=null;runCatching{future?.cancel(false)}}
    private var pendingRoute:((Navigator)->Unit)?=null
    private var searchPending=false
    private val handler=Handler(Looper.getMainLooper())
    private var searchTimeout:Runnable?=null
    private var routeTimeout:Runnable?=null
    private fun clearSearchTimeout(){searchTimeout?.let{handler.removeCallbacks(it)};searchTimeout=null}
    private fun clearRouteTimeout(){routeTimeout?.let{handler.removeCallbacks(it)};routeTimeout=null}
    private var metrics by mutableStateOf<GoogleJourneyMetrics?>(null)
    private var resumed=false
    private val locationFreshness=GoogleLocationFreshness()
    private var sdkLocationRecent by mutableStateOf(false)
    private var sdkProvider:RoadSnappedLocationProvider?=null
    private var sdkLocationListener:RoadSnappedLocationProvider.LocationListener?=null
    private var freshnessTick:Runnable?=null
    private var arrivalListener:Navigator.ArrivalListener?=null
    private var remainingListener:Navigator.RemainingTimeOrDistanceChangedListener?=null
    private var routeListener:Navigator.RouteChangedListener?=null
    private fun failSearch(attempt:Int,message:String){
        if(closed||attempt!=searchGeneration)return
        ++searchGeneration;searchPending=false;clearSearchTimeout();busy=false;status=message
    }
    private val search=registerForActivityResult(ActivityResultContracts.StartActivityForResult()){result->
        if(closed||!searchPending)return@registerForActivityResult
        searchPending=false
        val attempt=searchGeneration
        val data=result.data
        if(result.resultCode==RESULT_CANCELED){
            failSearch(attempt,"Google destination search cancelled")
            return@registerForActivityResult
        }
        if(result.resultCode!=RESULT_OK||data==null){
            failSearch(attempt,"Google destination search could not complete")
            return@registerForActivityResult
        }
        val prediction=runCatching{PlaceAutocomplete.getPredictionFromIntent(data)}.getOrNull()
        val requestedId=prediction?.placeId
        if(requestedId.isNullOrBlank()){
            failSearch(attempt,"No place selected")
            return@registerForActivityResult
        }
        status="Checking selected destination"
        searchTimeout=Runnable{failSearch(attempt,"Google Place Details timed out. Try again.")}.also{handler.postDelayed(it,20_000L)}
        runCatching{
            val request=FetchPlaceRequest.builder(requestedId,listOf(Place.Field.ID,Place.Field.LOCATION))
            PlaceAutocomplete.getSessionTokenFromIntent(data)?.let{request.setSessionToken(it)}
            Places.createClient(this).fetchPlace(request.build()).addOnSuccessListener{response->
                if(closed||attempt!=searchGeneration)return@addOnSuccessListener
                val place=response.place
                val loc=place.location
                val verified=loc?.let{googleVerifiedPlaceSelection(requestedId,place.id,it.latitude,it.longitude)}
                if(verified==null){failSearch(attempt,"Google did not return a valid destination.");return@addOnSuccessListener}
                clearSearchTimeout();++searchGeneration;busy=false
                placeId=verified.placeId;destination="Selected Google place";placesVerified=true
                status="Destination verified by Places. Ready to preview route."
            }.addOnFailureListener{
                failSearch(attempt,"Place Details failed. Verify Places API (New), billing and key restrictions.")
            }
        }.onFailure{failSearch(attempt,"Google Place Details could not start.")}
    }
    private fun startSearch(){
        if(closed||!ready||busy||guiding)return
        if(routeVerified)stop()
        val attempt=++searchGeneration
        searchPending=true;busy=true
        // An interrupted selection must never silently start a previous destination.
        placeId=null;selectedPoint=null;destination="";placesVerified=false;routeVerified=false
        status="Opening Google Places"
        runCatching{search.launch(PlaceAutocomplete.IntentBuilder().build(this))}
            .onFailure{failSearch(attempt,"Google Places search unavailable.")}
    }
    private val permission=registerForActivityResult(ActivityResultContracts.RequestMultiplePermissions()){
        status=if(hasFineLocation())"Location granted. Select Preview route." else "Precise location is required."
    }
    private fun hasFineLocation()=checkSelfPermission(Manifest.permission.ACCESS_FINE_LOCATION)==PackageManager.PERMISSION_GRANTED
    private fun key():String=packageManager.getApplicationInfo(packageName,PackageManager.GET_META_DATA).metaData?.getString("com.google.android.geo.API_KEY").orEmpty()
    override fun onCreate(savedInstanceState:Bundle?){
        super.onCreate(savedInstanceState)
        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        val authorized=BuildConfig.GOOGLE_NAVIGATION_AUTHORIZED
        val apiKey=if(authorized&&BuildConfig.MAPS_CONFIGURED)runCatching{key()}.getOrDefault("") else ""
        val services=authorized&&apiKey.isNotBlank()&&runCatching{
            GoogleApiAvailability.getInstance().isGooglePlayServicesAvailable(this)==ConnectionResult.SUCCESS
        }.getOrDefault(false)
        val am=getSystemService(ActivityManager::class.java)
        val ram=runCatching{am?.let{manager->ActivityManager.MemoryInfo().also{manager.getMemoryInfo(it)}.totalMem}}.getOrNull()
        val gl=runCatching{am?.deviceConfigurationInfo?.reqGlEsVersion}.getOrNull()
        val preflight=googleSdkPreflight(authorized,apiKey.isNotBlank(),services,ram,gl)
        if(preflight!=GoogleSdkPreflight.READY)status=preflight.label else try{
            if(!Places.isInitialized())Places.initializeWithNewPlacesApiEnabled(applicationContext,apiKey)
            navView=NavigationView(this).apply{onCreate(savedInstanceState?.getBundle("google_nav_view"))}
            status="Local checks passed. Search for a destination to verify Places."
            ready=true
            // Saved state is authoritative after recreation, including an intentionally
            // cleared target. Never resurrect the original intent after arrival/end.
            val target=if(savedInstanceState!=null) {
                googleResumeTarget(savedInstanceState.getString("resume_place_id"),
                    savedInstanceState.getDouble("resume_lat",Double.NaN),
                    savedInstanceState.getDouble("resume_lon",Double.NaN),
                    savedInstanceState.getString("resume_label"))
            } else {
                val lat=intent.getDoubleExtra("latitude",Double.NaN)
                val lon=intent.getDoubleExtra("longitude",Double.NaN)
                val id=intent.getStringExtra("place_id")
                // Only the non-exported launcher/search handoff can supply a verified ID.
                if(id!=null)googlePlaceSelection(id,lat,lon)?.let{googleResumeTarget(it.placeId,Double.NaN,Double.NaN,null)}
                else googleResumeTarget(null,lat,lon,intent.getStringExtra("destination_name"))
            }
            target?.let{
                placeId=it.placeId;selectedPoint=it.point;destination=it.label
                placesVerified=it.placeId!=null
                status=if(savedInstanceState!=null)"Destination restored. Preview a fresh route."
                    else "Destination selected. Ready to preview a Google route."
            }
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
                        if(guiding||routeVerified){
                            val m=metrics
                            if(m!=null){
                            Row(Modifier.fillMaxWidth().padding(horizontal=8.dp),horizontalArrangement=Arrangement.spacedBy(8.dp)){
                                V4Metric(m.distanceLabel(),"Remaining",Modifier.weight(1f))
                                V4Metric(m.durationLabel(),"Est. time",Modifier.weight(1f))
                                V4Metric(m.arrivalLabel(),"Est. arrival",Modifier.weight(1f))
                            }
                            }else Text(if(sdkLocationRecent)"Journey estimates unavailable" else "Waiting for recent SDK location",
                                Modifier.padding(horizontal=8.dp),style=MaterialTheme.typography.bodySmall,color=MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        if(ready&&!guiding)Text("Places: ${if(placesVerified)"verified" else "not verified"} · Route: ${if(routeVerified)"verified" else "not verified"}",
                            Modifier.padding(horizontal=8.dp),style=MaterialTheme.typography.bodySmall,color=MaterialTheme.colorScheme.onSurfaceVariant)
                        if(ready)Row(Modifier.fillMaxWidth().padding(horizontal=8.dp),horizontalArrangement=Arrangement.spacedBy(8.dp)){
                            LumaAction("Search Google Places",::startSearch,
                                Modifier.weight(1f),enabled=!busy&&!guiding)
                            LumaAction(if(guiding)"End guidance" else if(busy)"Cancel" else if(routeVerified)"Start guidance" else "Preview route",{
                                if(guiding){stop();placeId=null;selectedPoint=null;destination="";placesVerified=false}
                                else if(busy)stop()else if(routeVerified)confirmGuidance()else start()
                            },Modifier.weight(1f),enabled=guiding||busy||placeId!=null||selectedPoint!=null,primary=true)
                        }
                        BoxWithConstraints(Modifier.weight(1f).fillMaxWidth()){
                            val region=resolveDriveMediaRegion(maxWidth.value,maxHeight.value,playerLayout,rightHandDrive)
                            val presentation=resolveDriveMediaPresentation(region,maxHeight.value,playerLayout)
                            val player:@Composable (Modifier)->Unit={m->
                                Column(m,verticalArrangement=Arrangement.spacedBy(4.dp)){
                                    if(presentation==DriveMediaPresentation.STACKED&&media.packageName!=null){
                                        Text(media.title.ifBlank{"Now playing"},Modifier.padding(horizontal=8.dp),style=MaterialTheme.typography.titleMedium,maxLines=1,overflow=androidx.compose.ui.text.style.TextOverflow.Ellipsis)
                                        Text(media.artist,Modifier.padding(horizontal=8.dp),style=MaterialTheme.typography.bodySmall,maxLines=1,overflow=androidx.compose.ui.text.style.TextOverflow.Ellipsis)
                                    }
                                    V4MiniPlayer(media,Modifier.fillMaxWidth(),onMusic={musicInfo=true},compact=presentation!=DriveMediaPresentation.INLINE)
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
                    if(safetyNotice)AlertDialog(onDismissRequest={safetyNotice=false},title={Text("Before starting guidance")},
                        text={Text("Always use your own judgment and follow road signs and actual conditions. You are responsible for any tolls or other fees incurred along a route. Google's own terms will be presented separately when required.")},
                        confirmButton={TextButton(onClick={
                            getSharedPreferences("google_nav_acceptance",0).edit().putBoolean("safety_notice_v1",true).apply()
                            safetyNotice=false;start()
                        }){Text("Continue")}},
                        dismissButton={TextButton(onClick={safetyNotice=false}){Text("Cancel")}})
                    if(musicInfo)AlertDialog(onDismissRequest={musicInfo=false},title={Text(media.title.ifBlank{"No audio playing"})},
                        text={Text(media.artist.ifBlank{"Use the active Bluetooth or local audio player."})},
                        confirmButton={TextButton(onClick={musicInfo=false}){Text("Close")}})
                }
            }
        }
    }
    private fun refreshMetrics(request:Int=generation){
        if((!guiding&&!routeVerified)||closed||request!=generation||!routeEpoch.isActive(request))return
        sdkLocationRecent=resumed&&locationFreshness.isRecent(SystemClock.elapsedRealtimeNanos())
        if(!sdkLocationRecent){metrics=null;return}
        metrics=runCatching{navigator?.currentTimeAndDistance?.let{GoogleJourneyMetrics.from(it.meters,it.seconds)}}.getOrNull()
    }
    private fun detachLocationFeed(){
        freshnessTick?.let{handler.removeCallbacks(it)};freshnessTick=null
        val provider=sdkProvider
        val listener=sdkLocationListener
        sdkProvider=null;sdkLocationListener=null
        if(listener!=null)runCatching{provider?.removeLocationListener(listener)}
        locationFreshness.reset();sdkLocationRecent=false;metrics=null
    }
    private fun attachLocationFeed(n:Navigator,request:Int){
        if(!resumed||closed||navigator!==n||!routeEpoch.isActive(request)||sdkLocationListener!=null)return
        val provider=runCatching{NavigationApi.getRoadSnappedLocationProvider(application)}.getOrNull()?:return
        val listener=object:RoadSnappedLocationProvider.LocationListener{
            override fun onLocationChanged(location:Location){
                if(!resumed||closed||navigator!==n||request!=generation||!routeEpoch.isActive(request)||sdkLocationListener!==this)return
                val wasRecent=sdkLocationRecent
                sdkLocationRecent=locationFreshness.observe(location.elapsedRealtimeNanos,SystemClock.elapsedRealtimeNanos())
                if(!sdkLocationRecent)metrics=null
                else if(!wasRecent||metrics==null)refreshMetrics(request)
            }
        }
        sdkProvider=provider;sdkLocationListener=listener
        if(runCatching{provider.addLocationListener(listener)}.isFailure){detachLocationFeed();return}
        val tick=object:Runnable{
            override fun run(){
                if(!resumed||closed||navigator!==n||request!=generation||!routeEpoch.isActive(request)||freshnessTick!==this)return
                sdkLocationRecent=locationFreshness.isRecent(SystemClock.elapsedRealtimeNanos())
                if(!sdkLocationRecent)metrics=null
                else if(metrics==null)refreshMetrics(request)
                handler.postDelayed(this,1_000L)
            }
        }
        freshnessTick=tick;handler.postDelayed(tick,1_000L)
    }
    private fun attachListeners(n:Navigator,request:Int){
        detachListeners(n)
        val arrival=Navigator.ArrivalListener{event->
            if(!closed&&guiding&&navigator===n&&request==generation&&routeEpoch.isActive(request)&&event.isFinalDestination){
                stop()
                placeId=null;selectedPoint=null;destination="";placesVerified=false
                status="Arrived at destination"
            }
        }
        val remaining=Navigator.RemainingTimeOrDistanceChangedListener{if(navigator===n)refreshMetrics(request)}
        val changed=Navigator.RouteChangedListener{if(navigator===n)refreshMetrics(request)}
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

    private fun failRoute(request:Int,message:String){
        if(closed||request!=generation)return
        stop();status=message
    }
    private fun confirmGuidance(){
        val n=navigator?:return
        val request=generation
        if(closed||busy||guiding||!routeVerified||!routeEpoch.isActive(request))return
        if(!hasFineLocation()){failRoute(request,"Precise location permission is required. Preview again.");return}
        if(!routeEpoch.claimGuidance(request))return
        val voiceEnabled=getSharedPreferences("luma_navigation",0).getBoolean("voice",true)
        val voiceApplied=runCatching{ n.setAudioGuidance(if(voiceEnabled)Navigator.AudioGuidance.VOICE_ALERTS_AND_GUIDANCE else Navigator.AudioGuidance.SILENT) }.isSuccess
        runCatching{
            guiding=true
            n.startGuidance()
            if(!closed&&request==generation&&routeEpoch.isActive(request)&&guiding){
                refreshMetrics(request)
                status=if(voiceApplied)"Google guidance active" else "Google guidance active · audio setting unavailable"
                navView?.let{view->runCatching{view.getMapAsync{map->
                    if(!closed&&guiding&&navigator===n&&request==generation&&routeEpoch.isActive(request))
                        runCatching{map.followMyLocation(com.google.android.gms.maps.GoogleMap.CameraPerspective.TILTED)}
                }}}
            }
        }.onFailure{failRoute(request,"Google could not start guidance")}
    }
    private fun start(){
        val id=placeId
        val point=selectedPoint
        if(!ready||busy||guiding||routeVerified||(id==null&&point==null)||(id!=null&&!placesVerified))return
        if(!getSharedPreferences("google_nav_acceptance",0).getBoolean("safety_notice_v1",false)){safetyNotice=true;return}
        if(!hasFineLocation()){
            permission.launch(arrayOf(Manifest.permission.ACCESS_FINE_LOCATION,Manifest.permission.ACCESS_COARSE_LOCATION));return
        }
        busy=true;routeVerified=false;metrics=null;status="Calculating Google route"
        val request=++generation
        routeEpoch.begin(request)
        val preferences=getSharedPreferences("luma_navigation",0)
        val routingOptions=runCatching{
            RoutingOptions().avoidTolls(preferences.getBoolean("avoidTolls",false))
                .avoidHighways(preferences.getBoolean("avoidHighways",false))
                .locationTimeoutMs(30_000L)
        }.getOrElse{failRoute(request,"Google route preferences could not initialize");return}
        fun route(n:Navigator){
            if(closed||request!=generation||!routeEpoch.isPending(request))return
            if(!hasFineLocation()){failRoute(request,"Precise location permission is required.");return}
            val waypoint=try {
                val builder=Waypoint.builder()
                if(id!=null)builder.setPlaceIdString(id) else if(point!=null)builder.setLatLng(point.lat,point.lon)
                builder.build()
            } catch(_:Exception) {
                failRoute(request,"Google Navigation does not support this destination. Select another destination.")
                return
            }
            // Time only route calculation after a Navigator and waypoint are available.
            clearRouteTimeout()
            routeTimeout=Runnable{
                if(routeEpoch.isPending(request))failRoute(request,"Google route calculation timed out. Retry guidance.")
            }.also{handler.postDelayed(it,45_000L)}
            runCatching{
                val future=n.setDestination(waypoint,routingOptions)
                routeFuture=future
                future.setOnResultListener{routeStatus->
                    if(!closed&&request==generation&&routeEpoch.isPending(request)&&navigator===n){
                        clearRouteTimeout();routeFuture=null
                        if(routeStatus==Navigator.RouteStatus.OK){
                            if(!hasFineLocation()){
                                failRoute(request,"Precise location permission is required.")
                                return@setOnResultListener
                            }
                            runCatching{
                                check(routeEpoch.activate(request))
                                routeVerified=true;busy=false
                                attachListeners(n,request)
                                attachLocationFeed(n,request)
                                refreshMetrics(request)
                                status="Route ready. Review the map, then select Start guidance."
                                runCatching{navView?.showRouteOverview()}
                            }.onFailure{failRoute(request,"Google could not prepare the route preview")}
                        }else failRoute(request,"Google route unavailable: ${routeStatus.name}")
                    }
                }
            }.onFailure{failRoute(request,"Google route request failed")}
        }
        navigator?.let{route(it);return}
        pendingRoute=::route
        // getNavigator may show Google's terms dialog. Never launch a second
        // initialization while the first is outstanding, even after Cancel/Retry.
        val ticket=acquisition.begin(request)?:return
        fun failed(message:String){
            val completed=acquisition.complete(ticket)?:return
            pendingRoute=null
            if(completed.request==generation)failRoute(generation,message)
        }
        runCatching{NavigationApi.getNavigator(this,object:NavigationApi.NavigatorListener{
            override fun onNavigatorReady(n:Navigator){
                val completed=acquisition.complete(ticket)?:return
                if(closed||isFinishing){runCatching{n.cleanup()};return}
                navigator=n
                val work=pendingRoute
                pendingRoute=null
                if(completed.request==generation)work?.invoke(n)
            }
            override fun onError(errorCode:Int){
                failed(when(errorCode){
                        NavigationApi.ErrorCode.NOT_AUTHORIZED->"Navigation SDK access was denied. Check SDK enablement, billing and package/signing restrictions."
                        NavigationApi.ErrorCode.TERMS_NOT_ACCEPTED->"Google Navigation terms were not accepted."
                        NavigationApi.ErrorCode.LOCATION_PERMISSION_MISSING->"Precise location permission is required."
                        NavigationApi.ErrorCode.NETWORK_ERROR->"Google Navigator network error. Check connection and retry."
                        else->"Google Navigator initialization error ($errorCode)"
                    })
            }
        })}.onFailure{failed("Google Navigator initialization failed")}
    }
    private fun stop(){
        ++generation;++searchGeneration;searchPending=false;clearSearchTimeout();clearRouteTimeout()
        acquisition.cancel();routeEpoch.cancel();pendingRoute=null;busy=false;guiding=false;routeVerified=false;metrics=null
        detachLocationFeed()
        cancelRouteFuture()
        navigator?.let{n->detachListeners(n);runCatching{n.stopGuidance()};runCatching{n.clearDestinations()}}
        status="Guidance ended"
    }
    override fun onStart(){super.onStart();navView?.onStart()}
    override fun onResume(){
        super.onResume();resumed=true;navView?.onResume()
        if((guiding||routeVerified||routeEpoch.isPending(generation))&&!hasFineLocation()){stop();status="Precise location permission is required."}
        else if(guiding||routeVerified){navigator?.let{attachLocationFeed(it,generation)};refreshMetrics()}
    }
    override fun onPause(){resumed=false;detachLocationFeed();navView?.onPause();super.onPause()}
    override fun onStop(){remoteMediaKeys.clear();navView?.onStop();super.onStop()}
    override fun onSaveInstanceState(outState:Bundle){
        // Never persist a Google Places coordinate or a provider route. A verified
        // place ID is sufficient for fresh calculation; explicit map pins may
        // retain their user-selected coordinates in Android's activity state.
        if(placesVerified&&placeId!=null)outState.putString("resume_place_id",placeId)
        else selectedPoint?.let{point->
            outState.putDouble("resume_lat",point.lat);outState.putDouble("resume_lon",point.lon)
            outState.putString("resume_label",destination)
        }
        navView?.let{val state=Bundle();it.onSaveInstanceState(state);outState.putBundle("google_nav_view",state)}
        super.onSaveInstanceState(outState)
    }
    override fun onConfigurationChanged(newConfig:Configuration){super.onConfigurationChanged(newConfig);navView?.onConfigurationChanged(newConfig)}
    override fun onTrimMemory(level:Int){super.onTrimMemory(level);navView?.onTrimMemory(level)}
    override fun onDestroy(){closed=true;stop();navigator?.let{n->detachListeners(n);runCatching{n.cleanup()}};navView?.onDestroy();navView=null;navigator=null;super.onDestroy()}
}
