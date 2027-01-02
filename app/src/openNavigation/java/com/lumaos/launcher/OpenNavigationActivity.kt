package com.lumaos.launcher

import android.Manifest
import android.annotation.SuppressLint
import android.content.Context
import android.content.pm.PackageManager
import android.location.Location
import android.location.LocationListener
import android.location.LocationManager
import android.os.Bundle
import android.os.Looper
import android.os.SystemClock
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.lifecycle.lifecycleScope
import com.lumaos.launcher.core.OPEN_ROUTE_ENDPOINT
import com.lumaos.launcher.core.OPEN_SEARCH_ENDPOINT
import com.lumaos.launcher.core.OPEN_MAP_STYLE
import com.lumaos.launcher.core.OPEN_MAP_DARK_STYLE
import com.lumaos.launcher.core.Provider
import com.lumaos.launcher.core.externalDestination
import com.lumaos.launcher.core.openFixUsable
import com.lumaos.launcher.core.ThemeMode
import com.lumaos.launcher.core.darkTheme
import com.lumaos.launcher.ui.LumaTheme
import com.lumaos.launcher.ui.ShellStyle
import com.lumaos.launcher.ui.palettes
import com.maplibre.compose.camera.MapViewCamera
import com.maplibre.compose.camera.models.CameraPadding
import com.maplibre.compose.rememberSaveableMapViewCamera
import com.maplibre.compose.settings.MapControls
import com.stadiamaps.ferrostar.core.*
import com.stadiamaps.ferrostar.core.http.OkHttpClientProvider.Companion.toOkHttpClientProvider
import com.stadiamaps.ferrostar.maplibreui.NavigationMapView
import kotlinx.coroutines.*
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.HttpUrl.Companion.toHttpUrl
import org.json.JSONObject
import uniffi.ferrostar.*
import java.io.IOException
import java.util.Locale
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.Executor
import java.util.concurrent.TimeUnit
import kotlin.math.roundToInt

/** One foreground GPS source, using the actual API 28-compatible provider.
 * Native SDK callbacks and session changes share the same short lock. */
private class FieldGps(context:Context):LocationProvider {
    private val manager=context.getSystemService(Context.LOCATION_SERVICE) as LocationManager
    val lock=Any()
    @Volatile private var sample:Location?=null
    @Volatile private var running=false
    private val listeners=ConcurrentHashMap<LocationUpdateListener,Executor>()
    fun fresh():Location?=sample?.takeIf{it.hasAccuracy()&&openFixUsable(it.latitude,it.longitude,it.accuracy,it.elapsedRealtimeNanos,SystemClock.elapsedRealtimeNanos())}
    override val lastLocation:UserLocation? get()=fresh()?.toUserLocation()
    override val lastHeading:Heading? get()=null
    override fun addListener(listener:LocationUpdateListener,executor:Executor){listeners[listener]=executor}
    override fun removeListener(listener:LocationUpdateListener){listeners.remove(listener)}
    private val listener=object:LocationListener{
        override fun onLocationChanged(location:Location){
            if(!running||!location.hasAccuracy()||!openFixUsable(location.latitude,location.longitude,location.accuracy,location.elapsedRealtimeNanos,SystemClock.elapsedRealtimeNanos()))return
            if(location.elapsedRealtimeNanos<=(sample?.elapsedRealtimeNanos?:0L))return
            val copy=Location(location)
            sample=copy
            listeners.forEach{(observer,executor)->executor.execute{
                synchronized(lock){
                    if(running&&listeners[observer]===executor&&openFixUsable(copy.latitude,copy.longitude,copy.accuracy,copy.elapsedRealtimeNanos,SystemClock.elapsedRealtimeNanos()))
                        observer.onLocationUpdated(copy.toUserLocation())
                }
            }}
        }
        override fun onProviderEnabled(provider:String){}
        override fun onProviderDisabled(provider:String){sample=null}
        @Deprecated("Android legacy location callback")
        override fun onStatusChanged(provider:String?,status:Int,extras:Bundle?){}
    }
    @SuppressLint("MissingPermission")
    fun start():Boolean{
        if(running)return true
        return runCatching{
            check(manager.isProviderEnabled(LocationManager.GPS_PROVIDER))
            running=true
            manager.requestLocationUpdates(LocationManager.GPS_PROVIDER,1000L,0f,listener,Looper.getMainLooper())
            true
        }.getOrElse{running=false;false}
    }
    fun stop(){running=false;runCatching{manager.removeUpdates(listener)};sample=null}
}

private data class OpenPlace(val name:String,val coordinate:GeographicCoordinate)
private class FieldEngine(context:Context){
    val gps=FieldGps(context)
    private var lastRequest=0L
    val http=OkHttpClient.Builder().callTimeout(15,TimeUnit.SECONDS).retryOnConnectionFailure(false)
        .followRedirects(false).followSslRedirects(false).addInterceptor{chain->
            synchronized(this){
                val now=SystemClock.elapsedRealtime()
                if(lastRequest!=0L&&now-lastRequest<2000L)throw IOException("Request cooldown")
                lastRequest=now
            }
            val request=chain.request()
            if(request.url.host !in setOf("valhalla1.openstreetmap.de","photon.komoot.io")||!request.url.isHttps)
                throw IOException("Unapproved field endpoint")
            chain.proceed(request.newBuilder().header("User-Agent","LumaOS personal field test")
                .header("X-Client-Id","LumaOS-personal-field").build())
        }.build()
    val core=FerrostarCore(
        wellKnownRouteProvider=WellKnownRouteProvider.Valhalla(OPEN_ROUTE_ENDPOINT,"auto"),
        httpClient=http.toOkHttpClientProvider(),locationProvider=gps,
        navigationControllerConfig=NavigationControllerConfig(
            WaypointAdvanceMode.WaypointWithinRange(40.0),stepAdvanceDistanceEntryAndExit(30u,5u,32u),
            stepAdvanceDistanceToEndOfStep(10u,32u),RouteDeviationTracking.StaticThreshold(20u,50.0),CourseFiltering.SNAP_TO_ROUTE)
    ).apply{
        // Activity owns reroutes, cancellation, freshness and destination generation.
        deviationHandler=RouteDeviationHandler{_,_,_->CorrectiveAction.DoNothing}
    }
    companion object{
        // Reuse the SDK's native executor rather than create one on every entry.
        private var instance:FieldEngine?=null
        fun get(context:Context):FieldEngine=instance?:FieldEngine(context.applicationContext).also{instance=it}
    }
    suspend fun search(query:String):List<OpenPlace> = withContext(Dispatchers.IO){
        val url=OPEN_SEARCH_ENDPOINT.toHttpUrl().newBuilder().addQueryParameter("q",query).addQueryParameter("limit","5").build()
        http.newCall(Request.Builder().url(url).build()).execute().use{response->
            if(!response.isSuccessful)throw IOException("Search unavailable")
            val source=response.body?.source()?:throw IOException("No search response")
            if(source.request(262145L))throw IOException("Search response too large")
            val features=JSONObject(source.readUtf8()).getJSONArray("features")
            (0 until minOf(features.length(),5)).mapNotNull{index->
                val item=features.optJSONObject(index)?:return@mapNotNull null
                val point=item.optJSONObject("geometry")?.optJSONArray("coordinates")?:return@mapNotNull null
                val lng=point.optDouble(0);val lat=point.optDouble(1)
                if(!lat.isFinite()||lat !in -90.0..90.0||!lng.isFinite()||lng !in -180.0..180.0)return@mapNotNull null
                val props=item.optJSONObject("properties")?:return@mapNotNull null
                val name=listOf("name","street","city","state").map{props.optString(it).trim()}.filter{it.isNotBlank()}.distinct().joinToString(", ").take(160)
                if(name.isBlank())null else OpenPlace(name,GeographicCoordinate(lat,lng))
            }.distinctBy{it.coordinate}
        }
    }
}

/** Personal, independently selected open-navigation field candidate.
 * Never reads Google Places, Google map content, or the legacy Google destination store. */
class OpenNavigationActivity:ComponentActivity(){
    private var engine by mutableStateOf<FieldEngine?>(null)
    private var allowed by mutableStateOf(false)
    private var running by mutableStateOf(false)
    private var fresh by mutableStateOf<Location?>(null)
    private var query by mutableStateOf("")
    private var results by mutableStateOf<List<OpenPlace>>(emptyList())
    private var selected by mutableStateOf<OpenPlace?>(null)
    private var preview by mutableStateOf<Route?>(null)
    private var previewOrigin:Location?=null
    private var guiding by mutableStateOf(false)
    private var busy by mutableStateOf(false)
    private var message by mutableStateOf("")
    private var muted by mutableStateOf(false)
    private var nightOverride by mutableStateOf<Boolean?>(null)
    private var task:Job?=null
    private var generation=0L
    private var lastReroute=0L
    private var rerouteOrigin:Location?=null
    private var tts:AndroidTtsObserver?=null
    private val permission=registerForActivityResult(ActivityResultContracts.RequestMultiplePermissions()){
        if(hasFine())activate() else message="Precise GPS permission is needed for guidance."
    }
    private fun hasFine()=ContextCompat.checkSelfPermission(this,Manifest.permission.ACCESS_FINE_LOCATION)==PackageManager.PERMISSION_GRANTED
    private fun activate(){
        if(!allowed)return
        if(!hasFine()){permission.launch(arrayOf(Manifest.permission.ACCESS_FINE_LOCATION,Manifest.permission.ACCESS_COARSE_LOCATION));return}
        val e=runCatching{FieldEngine.get(this)}.getOrElse{message="Open navigation could not initialize on this device.";return}
        engine=e
        running=e.gps.start()
        if(!running)message="Enable GPS to begin. You can retry."
        if(tts==null){
            tts=AndroidTtsObserver(applicationContext).apply{start();setMuted(muted)}
            e.core.spokenInstructionObserver=tts
        }
    }
    override fun onCreate(savedInstanceState:Bundle?){
        super.onCreate(savedInstanceState)
        query=externalDestination(intent.getStringExtra("initial_query").orEmpty()).orEmpty()
        enableEdgeToEdge()
        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        setContent{
            val prefs=remember{getSharedPreferences("luma_ui",0)}
            val style=remember{if(!prefs.getBoolean("v4_design_selected",false))ShellStyle.EXPRESSIVE else ShellStyle.entries.firstOrNull{it.name==prefs.getString("shell_style",null)}?:ShellStyle.EXPRESSIVE}
            val palette=remember{prefs.getInt("palette",0).coerceIn(palettes.indices)}
            val mode=remember{ThemeMode.entries.firstOrNull{it.name==prefs.getString("theme_mode",null)}?:ThemeMode.DARK}
            val night=nightOverride?:darkTheme(mode,isSystemInDarkTheme(),java.util.Calendar.getInstance().get(java.util.Calendar.HOUR_OF_DAY))
            LumaTheme(palette,night,style){
                Surface(Modifier.fillMaxSize()){
                    if(!allowed)Consent() else Screen(night)
                }
            }
        }
        lifecycleScope.launch{
            while(isActive){
                val e=engine
                val fix=e?.gps?.fresh()
                if(fresh!=null&&fix==null)tts?.stopAndClearQueue()
                if(fresh?.elapsedRealtimeNanos!=fix?.elapsedRealtimeNanos)fresh=fix
                if(e!=null&&guiding){
                    val state=e.core.state.value.tripState
                    if(state is TripState.Complete&&fix!=null){
                        cancelTrip();message="Arrived";selected=null
                    }else if(state is TripState.Navigating&&state.deviation is RouteDeviation.OffRoute&&fix!=null&&!busy){
                        val now=SystemClock.elapsedRealtime()
                        if(now-lastReroute>=20000L&&(rerouteOrigin?.distanceTo(fix)?:Float.MAX_VALUE)>=60f){
                            lastReroute=now;rerouteOrigin=Location(fix)
                            selected?.let{routeTo(it,true)}
                        }
                    }
                }
                delay(250)
            }
        }
    }
    override fun onStop(){
        // No foreground-service claim: guidance ends when the user leaves this candidate.
        if(guiding)message="Guidance ended when navigation left the foreground."
        cancelTrip()
        engine?.gps?.stop();running=false;fresh=null
        super.onStop()
    }
    override fun onResume(){
        super.onResume()
        if(allowed&&hasFine())activate()
    }
    override fun onDestroy(){
        cancelTrip()
        engine?.core?.spokenInstructionObserver=null
        tts?.shutdown();tts=null
        super.onDestroy()
    }
    private fun cancelWork(){generation++;task?.cancel();task=null;busy=false}
    private fun cancelTrip(){
        cancelWork()
        guiding=false
        engine?.let{synchronized(it.gps.lock){it.core.stopNavigation()}}
        tts?.stopAndClearQueue()
        preview=null;previewOrigin=null;rerouteOrigin=null;lastReroute=0
    }
    private fun search(){
        val e=engine?:return
        val q=externalDestination(query)?:return
        if(busy||guiding)return
        preview=null;selected=null;results=emptyList();message="";busy=true
        val token=++generation
        task=lifecycleScope.launch{
            try{
                val found=e.search(q)
                if(token==generation){results=found;if(found.isEmpty())message="No destinations found."}
            }catch(c:CancellationException){throw c}catch(_:Exception){if(token==generation)message="Search unavailable. Wait a moment and retry."}
            finally{if(token==generation)busy=false}
        }
    }
    private fun routeTo(place:OpenPlace,rerouting:Boolean=false){
        val e=engine?:return
        val origin=e.gps.fresh()?:run{message="Waiting for a recent accurate GPS fix.";return}
        if(busy||guiding!=rerouting)return
        if(!rerouting){selected=place;results=emptyList();preview=null;previewOrigin=null}
        busy=true;message=if(rerouting)"Recalculating route…" else "Calculating route…"
        val token=++generation
        task=lifecycleScope.launch{
            try{
                val routes=e.core.getRoutes(origin.toUserLocation(),listOf(Waypoint(coordinate=place.coordinate,kind=WaypointKind.BREAK)))
                val route=routes.firstOrNull{it.geometry.size>=2}
                if(token!=generation)return@launch
                val now=e.gps.fresh()
                if(route==null||now==null||now.distanceTo(origin)>100f){message="No current route. Retry with a fresh GPS fix.";return@launch}
                if(rerouting){
                    synchronized(e.gps.lock){
                        if(guiding&&e.gps.fresh()!=null&&((e.core.state.value.tripState as? TripState.Navigating)?.deviation is RouteDeviation.OffRoute))
                            e.core.replaceRoute(route)
                    }
                }else{preview=route;previewOrigin=origin}
                message=""
            }catch(c:CancellationException){throw c}catch(_:Exception){if(token==generation)message="Routing unavailable. Retry when connected."}
            finally{if(token==generation)busy=false}
        }
    }
    private fun startRoute(){
        val e=engine?:return
        val route=preview?:return
        val fix=e.gps.fresh()
        if(fix==null||previewOrigin?.distanceTo(fix)?.let{it>100f}!=false){selected?.let{routeTo(it)};return}
        try{
            synchronized(e.gps.lock){
                check(e.gps.fresh()!=null)
                e.core.startNavigation(route)
            }
            guiding=true;preview=null;lastReroute=SystemClock.elapsedRealtime();message=""
        }catch(_:Exception){cancelTrip();message="Guidance could not start. Preview again."}
    }
    @Composable private fun Consent(){
        Column(Modifier.fillMaxSize().safeDrawingPadding().padding(24.dp).verticalScroll(rememberScrollState()),verticalArrangement=Arrangement.spacedBy(16.dp)){
            Text("Open navigation",style=MaterialTheme.typography.headlineLarge)
            Text("Personal field test · OpenStreetMap")
            Text("Map tiles use OpenFreeMap. Destination searches use Photon; route requests send your current GPS coordinates and destination to the Valhalla public test service. No live traffic or service guarantee. Guidance stops when this screen leaves the foreground.")
            Text("Use while parked to configure. Verify guidance against road signs.")
            Button(onClick={allowed=true;activate()},modifier=Modifier.heightIn(min=56.dp).testTag("open-nav-consent")){Text("Enable field navigation")}
            TextButton(onClick={finish()},modifier=Modifier.heightIn(min=48.dp)){Text("Back")}
        }
    }
    @Composable private fun Screen(night:Boolean){
        val e=engine
        val state=if(e!=null)e.core.state.collectAsState().value else NavigationState()
        val fix=fresh
        val active=guiding&&state.tripState is TripState.Navigating
        val offRoute=(state.tripState as? TripState.Navigating)?.deviation is RouteDeviation.OffRoute
        val ui=NavigationUiState.fromFerrostar(state,muted).let{
            if(active&&fix!=null&&!offRoute)it else it.copy(location=if(!active)fix?.toUserLocation()else null,
                routeGeometry=if(active)it.routeGeometry else preview?.geometry,
                visualInstruction=null,progress=null,remainingSteps=null)
        }
        val camera=rememberSaveableMapViewCamera(MapViewCamera.TrackingUserLocation())
        val controls=remember{mutableStateOf(MapControls())}
        val navCamera=MapViewCamera.TrackingUserLocationWithBearing(zoom=16.0,pitch=0.0,
            padding=CameraPadding.fractionOfScreen(start=0f,top=0f))
        Column(Modifier.fillMaxSize().safeDrawingPadding().imePadding()){
            Row(Modifier.fillMaxWidth().padding(horizontal=8.dp),verticalAlignment=Alignment.CenterVertically){
                TextButton(onClick={finish()},modifier=Modifier.heightIn(min=48.dp)){Text("Back")}
                Text(if(guiding)selected?.name.orEmpty() else "Open navigation",Modifier.weight(1f),maxLines=1,style=MaterialTheme.typography.titleMedium)
                TextButton(onClick={nightOverride=!night},modifier=Modifier.heightIn(min=48.dp)){Text(if(night)"Day" else "Night")}
            }
            if(!guiding){
                Row(Modifier.fillMaxWidth().padding(horizontal=12.dp),verticalAlignment=Alignment.CenterVertically){
                    OutlinedTextField(query,{query=it.take(256)},Modifier.weight(1f),singleLine=true,label={Text("Destination")},enabled=!busy)
                    Button(onClick=::search,enabled=e!=null&&!busy&&externalDestination(query)!=null,modifier=Modifier.padding(start=8.dp).heightIn(min=48.dp)){Text("Find")}
                }
                Row(Modifier.padding(horizontal=8.dp)){
                    TextButton(onClick={if(!openExternalDestination(this@OpenNavigationActivity,Provider.GOOGLE,query))message="Google Maps is not available."},enabled=externalDestination(query)!=null){Text("Google Maps")}
                    TextButton(onClick={if(!openExternalDestination(this@OpenNavigationActivity,Provider.WAZE,query))message="Waze is not available."},enabled=externalDestination(query)!=null){Text("Waze")}
                }
            }
            if(!running)TextButton(onClick=::activate){Text("Retry GPS")}
            if(fix==null)Text("Waiting for accurate GPS · guidance paused",Modifier.padding(horizontal=12.dp),color=MaterialTheme.colorScheme.tertiary)
            if(message.isNotBlank())Text(message,Modifier.padding(horizontal=12.dp),style=MaterialTheme.typography.bodyMedium)
            if(results.isNotEmpty()&&!guiding){
                LazyColumn(Modifier.fillMaxWidth().heightIn(max=180.dp)){
                    items(results){place->
                        TextButton(onClick={routeTo(place)},enabled=fix!=null&&!busy,modifier=Modifier.fillMaxWidth().heightIn(min=48.dp)){Text(place.name,Modifier.fillMaxWidth(),maxLines=2)}
                    }
                }
            }
            Box(Modifier.weight(1f).fillMaxWidth()){
                if(e!=null&&running)NavigationMapView(styleUrl=if(night)OPEN_MAP_DARK_STYLE else OPEN_MAP_STYLE,
                    camera=camera,navigationCamera=navCamera,uiState=ui,mapControls=controls)
                if(active&&fix!=null){
                    val instruction=ui.visualInstruction
                    Surface(Modifier.align(Alignment.TopStart).padding(12.dp).widthIn(max=360.dp),
                        color=MaterialTheme.colorScheme.surface,shadowElevation=4.dp){
                        Column(Modifier.padding(14.dp)){
                            ui.progress?.let{Text(distance(it.distanceToNextManeuver),style=MaterialTheme.typography.headlineMedium)}
                            Text(if(busy)"Recalculating…" else if(offRoute)"Off route · waiting for new route" else instruction?.primaryContent?.text?:"Waiting for next instruction",style=MaterialTheme.typography.titleLarge)
                            instruction?.secondaryContent?.text?.let{Text(it)}
                        }
                    }
                }
                if(fix?.hasSpeed()==true)Surface(Modifier.align(Alignment.BottomEnd).padding(end=12.dp,bottom=44.dp)){
                    Text("${(fix.speed*3.6f).roundToInt()} km/h",Modifier.padding(12.dp),style=MaterialTheme.typography.headlineMedium)
                }
                Text("© OpenStreetMap contributors · OpenFreeMap",Modifier.align(Alignment.BottomStart).background(MaterialTheme.colorScheme.surface).padding(4.dp),style=MaterialTheme.typography.labelSmall)
            }
            if(guiding){
                Row(Modifier.fillMaxWidth().padding(8.dp),verticalAlignment=Alignment.CenterVertically){
                    Text(ui.progress?.let{"${distance(it.distanceRemaining)} · ${minutes(it.durationRemaining)} · ${arrival(it.durationRemaining)}"}?:"Journey metrics unavailable",Modifier.weight(1f),style=MaterialTheme.typography.titleMedium)
                    TextButton(onClick={camera.value=navCamera},modifier=Modifier.heightIn(min=48.dp)){Text("Centre")}
                    TextButton(onClick={muted=!muted;tts?.setMuted(muted)},modifier=Modifier.heightIn(min=48.dp)){Text(if(muted)"Unmute" else "Mute")}
                    Button(onClick={cancelTrip();message="Guidance ended"},modifier=Modifier.heightIn(min=48.dp)){Text("End")}
                }
            }else if(preview!=null){
                Row(Modifier.fillMaxWidth().padding(8.dp),verticalAlignment=Alignment.CenterVertically){
                    Text(preview?.let{"${distance(it.distance)} · ${minutes(it.steps.sumOf{step->step.duration})}"}?:"Route preview",Modifier.weight(1f),maxLines=2)
                    Button(onClick=::startRoute,enabled=fix!=null&&!busy,modifier=Modifier.heightIn(min=56.dp).testTag("open-nav-start")){Text("Start guidance")}
                }
            }
        }
    }
    private fun distance(m:Double)=if(!m.isFinite()||m<0)"—" else if(m>=1000)String.format(Locale.getDefault(),"%.1f km",m/1000)else "${m.roundToInt()} m"
    private fun arrival(s:Double)=if(!s.isFinite()||s<0||s>604800)"—" else android.text.format.DateFormat.getTimeFormat(this).format(java.util.Date(System.currentTimeMillis()+(s*1000).toLong()))
    private fun minutes(s:Double)=if(!s.isFinite()||s<0)"—" else "${(s/60).roundToInt()} min"
}
