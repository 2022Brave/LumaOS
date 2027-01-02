package com.lumaos.launcher

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.IBinder
import androidx.core.app.NotificationCompat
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
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.repeatOnLifecycle
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.lumaos.launcher.core.OPEN_ROUTE_ENDPOINT
import com.lumaos.launcher.core.OPEN_SEARCH_ENDPOINT
import com.lumaos.launcher.core.OPEN_MAP_STYLE
import com.lumaos.launcher.core.OPEN_MAP_DARK_STYLE
import com.lumaos.launcher.core.Provider
import com.lumaos.launcher.core.externalDestination
import com.lumaos.launcher.core.openFixUsable
import com.lumaos.launcher.core.openGpsStampNew
import com.lumaos.launcher.core.openPreviewCurrent
import androidx.compose.ui.platform.LocalConfiguration
import com.lumaos.launcher.core.OpenGuidanceBridge
import com.lumaos.launcher.core.OpenGuidancePhase
import com.lumaos.launcher.core.OpenGuidanceSnapshot
import com.lumaos.launcher.core.openSdkFixCurrent
import com.lumaos.launcher.core.openRerouteAllowed
import com.lumaos.launcher.core.openManeuverDirection
import com.lumaos.launcher.ui.OpenManeuverGlyph
import com.lumaos.launcher.core.ThemeMode
import com.lumaos.launcher.core.darkTheme
import com.lumaos.launcher.ui.LumaTheme
import com.lumaos.launcher.ui.ShellStyle
import com.lumaos.launcher.ui.palettes
import com.maplibre.compose.camera.MapViewCamera
import com.maplibre.compose.camera.models.CameraPadding
import com.maplibre.compose.camera.models.CameraMotion
import org.maplibre.android.geometry.LatLngBounds
import com.lumaos.launcher.core.openDirectionSymbol
import com.maplibre.compose.rememberSaveableMapViewCamera
import com.maplibre.compose.settings.MapControls
import com.stadiamaps.ferrostar.core.*
import com.stadiamaps.ferrostar.core.http.OkHttpClientProvider.Companion.toOkHttpClientProvider
import com.stadiamaps.ferrostar.maplibreui.NavigationMapView
import kotlinx.coroutines.*
import okhttp3.OkHttpClient
import okhttp3.Call
import okhttp3.Callback
import okhttp3.Response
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
    private var lastSeenNanos=0L
    @Volatile private var running=false
    val isRunning get()=running
    private class Registration(val executor:Executor)
    private val listeners=ConcurrentHashMap<LocationUpdateListener,Registration>()
    fun fresh():Location?=sample?.takeIf{it.hasAccuracy()&&openFixUsable(it.latitude,it.longitude,it.accuracy,it.elapsedRealtimeNanos,SystemClock.elapsedRealtimeNanos())}
    override val lastLocation:UserLocation? get()=fresh()?.toUserLocation()
    override val lastHeading:Heading? get()=null
    override fun addListener(listener:LocationUpdateListener,executor:Executor){listeners[listener]=Registration(executor)}
    override fun removeListener(listener:LocationUpdateListener){listeners.remove(listener)}
    private val listener=object:LocationListener{
        override fun onLocationChanged(location:Location){
            if(!running)return
            val stamp=location.elapsedRealtimeNanos
            val now=SystemClock.elapsedRealtimeNanos()
            if(!openGpsStampNew(stamp,lastSeenNanos,now))return
            lastSeenNanos=stamp
            // A newer unusable fix invalidates prior guidance immediately. Retain the receipt
            // watermark so queued older fixes cannot resurrect it.
            if(!location.hasAccuracy()||!openFixUsable(location.latitude,location.longitude,location.accuracy,stamp,now)){
                sample=null
                return
            }
            val copy=Location(location)
            sample=copy
            listeners.forEach{(observer,registration)->registration.executor.execute{
                synchronized(lock){
                    if(running&&sample?.elapsedRealtimeNanos==copy.elapsedRealtimeNanos&&listeners[observer]===registration&&openFixUsable(copy.latitude,copy.longitude,copy.accuracy,copy.elapsedRealtimeNanos,SystemClock.elapsedRealtimeNanos()))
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
    suspend fun search(query:String):List<OpenPlace> = suspendCancellableCoroutine{ continuation->
        val url=OPEN_SEARCH_ENDPOINT.toHttpUrl().newBuilder().addQueryParameter("q",query).addQueryParameter("limit","5").build()
        val call=http.newCall(Request.Builder().url(url).build())
        continuation.invokeOnCancellation{call.cancel()}
        call.enqueue(object:Callback{
            override fun onFailure(call:Call,e:IOException){
                if(continuation.isActive)continuation.resumeWith(Result.failure(e))
            }
            override fun onResponse(call:Call,response:Response){
                val parsed=runCatching{response.use{parseSearchResponse(it)}}
                if(continuation.isActive)continuation.resumeWith(parsed)
            }
        })
    }
    private fun parseSearchResponse(response:Response):List<OpenPlace>{
            if(!response.isSuccessful)throw IOException("Search unavailable")
            val source=response.body?.source()?:throw IOException("No search response")
            if(source.request(262145L))throw IOException("Search response too large")
            val features=JSONObject(source.readUtf8()).getJSONArray("features")
            return (0 until minOf(features.length(),5)).mapNotNull{index->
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


private data class PendingFieldRoute(val engine:FieldEngine,val place:OpenPlace,val route:Route,val origin:Location,
    val previewCreated:Long,val muted:Boolean)
private fun Route.usableFieldRoute()=geometry.size>=2&&geometry.all{it.lat.isFinite()&&it.lat in -90.0..90.0&&
    it.lng.isFinite()&&it.lng in -180.0..180.0}&&distance.isFinite()&&distance>0&&steps.isNotEmpty()&&
    steps.all{it.duration.isFinite()&&it.duration>=0}&&steps.sumOf{it.duration}.isFinite()

/** Main-thread-only handover. The Activity may disappear without disposing the active route.
 * Neither a route nor a pending start is restored after a process death. */
private object FieldRouteOwner{
    var pending:PendingFieldRoute?=null
    var service:OpenNavigationService?=null
    fun begin(context:Context,route:PendingFieldRoute):Boolean{
        if(OpenGuidanceBridge.state.value.active||service!=null||pending!=null)return false
        pending=route
        OpenGuidanceBridge.publish(OpenGuidanceSnapshot(OpenGuidancePhase.STARTING,route.place.name,muted=route.muted))
        return runCatching{ContextCompat.startForegroundService(context,Intent(context,OpenNavigationService::class.java));true}
            .getOrElse{
                pending=null
                OpenGuidanceBridge.publish(OpenGuidanceSnapshot(OpenGuidancePhase.FAILED,status="Could not start the navigation service."))
                false
            }
    }
    fun end(context:Context){
        pending?.engine?.gps?.stop()
        pending=null
        service?.finishTrip(OpenGuidancePhase.IDLE,null)
        if(service==null){
            OpenGuidanceBridge.publish(OpenGuidanceSnapshot())
            context.stopService(Intent(context,OpenNavigationService::class.java))
        }
    }
}

/** Only a deliberate, foreground Start action may create this location foreground service.
 * Owns SDK, GPS, voice, reroute and arrival until explicit stop, task removal or service loss.
 * No boot receiver, background restart, Google route data or persistent route history. */
class OpenNavigationService:Service(){
    private val scope=CoroutineScope(SupervisorJob()+Dispatchers.Main.immediate)
    private var engine:FieldEngine?=null
    private var place:OpenPlace?=null
    private var tts:FieldNavigationVoice?=null
    private var muted=false
    private var ending=false
    private var routing:Job?=null
    private var lastReroute=0L
    private var rerouteOrigin:Location?=null
    private var routeMessage:String?=null
    private var lastTrusted=false
    private val spoken=LinkedHashSet<String>()
    override fun onBind(intent:Intent?):IBinder?=null
    override fun onStartCommand(intent:Intent?,flags:Int,startId:Int):Int{
        if(intent?.action=="com.lumaos.launcher.STOP_OPEN_NAV"){
            FieldRouteOwner.pending=null
            finishTrip(OpenGuidancePhase.IDLE,null)
            return START_NOT_STICKY
        }
        if(FieldRouteOwner.service===this&&!ending)return START_NOT_STICKY
        val request=FieldRouteOwner.pending
        if(request==null||FieldRouteOwner.service!=null){stopSelf();return START_NOT_STICKY}
        FieldRouteOwner.pending=null
        FieldRouteOwner.service=this
        engine=request.engine;place=request.place;muted=request.muted
        try{
            val notification=buildNotification()
            if(Build.VERSION.SDK_INT>=29)startForeground(4602,notification,ServiceInfo.FOREGROUND_SERVICE_TYPE_LOCATION)
            else startForeground(4602,notification)
            val gps=request.engine.gps
            synchronized(gps.lock){
                val current=gps.fresh()
                check(openPreviewCurrent(SystemClock.elapsedRealtime(),request.previewCreated,current?.distanceTo(request.origin)))
                request.engine.core.spokenInstructionObserver=null
                request.engine.core.startNavigation(request.route)
            }
            tts=FieldNavigationVoice(applicationContext).apply{setMuted(muted)}
            lastReroute=SystemClock.elapsedRealtime()
            scope.launch{
                try{while(isActive&&!ending){refresh();delay(250)}}
                catch(c:CancellationException){throw c}
                catch(_:Exception){finishTrip(OpenGuidancePhase.FAILED,"Guidance interrupted. Preview a new route.")}
            }
        }catch(_:Exception){finishTrip(OpenGuidancePhase.FAILED,"Navigation could not start. Preview a fresh route.")}
        return START_NOT_STICKY
    }
    private fun buildNotification():android.app.Notification{
        val manager=getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        manager.createNotificationChannel(NotificationChannel("luma_open_guidance","Open navigation",NotificationManager.IMPORTANCE_LOW))
        val content=PendingIntent.getActivity(this,4602,Intent(this,OpenNavigationActivity::class.java)
            .addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP),PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
        val stop=PendingIntent.getService(this,4603,Intent(this,OpenNavigationService::class.java)
            .setAction("com.lumaos.launcher.STOP_OPEN_NAV"),PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
        return NotificationCompat.Builder(this,"luma_open_guidance")
            .setSmallIcon(R.drawable.ic_lumaos).setContentTitle("LumaOS navigation active")
            .setContentText("Tap to return to your route").setContentIntent(content)
            .setOngoing(true).setOnlyAlertOnce(true).setVisibility(NotificationCompat.VISIBILITY_PRIVATE)
            .addAction(android.R.drawable.ic_menu_close_clear_cancel,"End",stop).build()
    }
    private fun refresh(){
        val e=engine?:return
        val destination=place?:return
        val fix=e.gps.fresh()
        val trip=e.core.state.value.tripState
        val sdkTime=when(trip){
            is TripState.Navigating->trip.userLocation.timestamp.toEpochMilli()
            is TripState.Complete->trip.userLocation.timestamp.toEpochMilli()
            else->null
        }
        val current=fix!=null&&openSdkFixCurrent(fix.time,sdkTime)
        if(trip is TripState.Complete&&current){finishTrip(OpenGuidancePhase.ARRIVED,"Arrived");return}
        val offRoute=(trip as? TripState.Navigating)?.deviation is RouteDeviation.OffRoute
        if(current&&offRoute&&fix!=null&&openRerouteAllowed(SystemClock.elapsedRealtime(),lastReroute,
                rerouteOrigin?.distanceTo(fix),routing?.isActive==true))reroute(e,destination,fix)
        val rerouting=routing?.isActive==true
        val phase=when{
            !current->OpenGuidancePhase.GPS_WAIT
            rerouting->OpenGuidancePhase.REROUTING
            offRoute->OpenGuidancePhase.OFF_ROUTE
            trip is TripState.Navigating->OpenGuidancePhase.GUIDING
            else->OpenGuidancePhase.GPS_WAIT
        }
        val trusted=phase==OpenGuidancePhase.GUIDING
        if(!trusted&&lastTrusted)tts?.stop()
        lastTrusted=trusted
        val nav=(trip as? TripState.Navigating)?.takeIf{trusted}
        val instruction=nav?.visualInstruction
        val progress=nav?.progress
        // The SDK reports a spoken instruction at its trigger. Only speak an actually
        // processed current fix, and never replay an old utterance after recovery.
        val deadline=if(trusted&&fix!=null)fix.elapsedRealtimeNanos/1_000_000L+10_000L else 0L
        nav?.spokenInstruction?.let{utterance->
            val id=utterance.utteranceId.toString()
            if(spoken.add(id)){
                if(spoken.size>256)spoken.remove(spoken.first())
                tts?.speak(utterance.text,deadline)
            }
        }
        OpenGuidanceBridge.publish(OpenGuidanceSnapshot(
            phase=phase,destination=destination.name,instruction=instruction?.primaryContent?.text,
            secondary=instruction?.secondaryContent?.text,nextDistanceM=progress?.distanceToNextManeuver,
            remainingM=progress?.distanceRemaining,remainingSeconds=progress?.durationRemaining,
            muted=muted,voiceAvailable=tts?.ready==true,status=if(offRoute)routeMessage else null,
            direction=openManeuverDirection(instruction?.primaryContent?.maneuverModifier?.name,instruction?.primaryContent?.maneuverType?.name),
            fixDeadlineElapsedMs=deadline,voiceInterrupted=trusted&&!muted&&tts?.interrupted==true))
    }
    private fun reroute(e:FieldEngine,destination:OpenPlace,origin:Location){
        lastReroute=SystemClock.elapsedRealtime();rerouteOrigin=Location(origin);routeMessage=null
        routing=scope.launch{
            try{
                val route=e.core.getRoutes(origin.toUserLocation(),listOf(Waypoint(coordinate=destination.coordinate,kind=WaypointKind.BREAK)))
                    .firstOrNull{it.usableFieldRoute()}
                if(ending)return@launch
                val latest=e.gps.fresh()
                if(route==null||latest==null||latest.distanceTo(origin)>100f){routeMessage="Route not current · retrying";return@launch}
                synchronized(e.gps.lock){
                    val accepted=e.gps.fresh()
                    val state=e.core.state.value.tripState as? TripState.Navigating
                    if(!ending&&accepted!=null&&accepted.distanceTo(origin)<=100f&&
                        state!=null&&state.deviation is RouteDeviation.OffRoute&&openSdkFixCurrent(accepted.time,state.userLocation.timestamp.toEpochMilli())){
                        tts?.stop()
                        e.core.replaceRoute(route)
                        spoken.clear()
                    }else routeMessage="Route not current · retrying"
                }
            }catch(c:CancellationException){throw c}catch(_:Exception){routeMessage="Routing unavailable · retrying"}
        }
    }
    fun toggleMute(){
        if(ending)return
        muted=!muted;tts?.setMuted(muted)
        if(muted)tts?.stop()
        OpenGuidanceBridge.publish(OpenGuidanceBridge.state.value.copy(muted=muted))
    }
    internal fun finishTrip(phase:OpenGuidancePhase,status:String?){
        if(ending)return
        ending=true
        // Clear queued work before destroying the native navigation session.
        scope.cancel()
        engine?.let{e->synchronized(e.gps.lock){runCatching{e.core.stopNavigation()};e.gps.stop()}}
        runCatching{tts?.close()};tts=null
        spoken.clear()
        OpenGuidanceBridge.publish(OpenGuidanceSnapshot(phase,status=status))
        stopForeground(STOP_FOREGROUND_REMOVE)
        stopSelf()
    }
    override fun onDestroy(){
        if(FieldRouteOwner.service===this){
            if(!ending)finishTrip(OpenGuidancePhase.FAILED,"Navigation service ended")
            FieldRouteOwner.service=null
        }
        scope.cancel()
        super.onDestroy()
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
    private var alternatives by mutableStateOf<List<Route>>(emptyList())
    private var previewOrigin:Location?=null
    private var previewCreated by mutableLongStateOf(0L)
    private val guiding get()=OpenGuidanceBridge.state.value.active
    private var busy by mutableStateOf(false)
    private var message by mutableStateOf("")
    private var muted by mutableStateOf(false)
    private var nightOverride by mutableStateOf<Boolean?>(null)
    private var task:Job?=null
    private var generation=0L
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
        if(running&&message.startsWith("Enable GPS"))message=""
    }
    override fun onCreate(savedInstanceState:Bundle?){
        super.onCreate(savedInstanceState)
        query=externalDestination(intent.getStringExtra("initial_query").orEmpty()).orEmpty()
        if(guiding){allowed=true;activate()}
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
            lifecycle.repeatOnLifecycle(Lifecycle.State.STARTED){
                var wasActive=guiding
                var observedTerminal:OpenGuidancePhase?=null
                while(isActive){
                    val e=engine
                    val live=guiding
                    val phase=OpenGuidanceBridge.state.value.phase
                    val terminal=phase==OpenGuidancePhase.ARRIVED||phase==OpenGuidancePhase.FAILED
                    if(!live&&allowed&&hasFine()&&(wasActive||terminal&&phase!=observedTerminal)){
                        // After arrival or stop the service released GPS; the visible map
                        // may acquire its own fresh fix again, never resurrect an old route.
                        running=e?.gps?.start()==true
                        selected=null;preview=null;alternatives=emptyList();previewOrigin=null;previewCreated=0L
                    }
                    observedTerminal=if(terminal)phase else null
                    wasActive=live
                    running=e?.gps?.isRunning==true
                    val fix=e?.gps?.fresh()
                    if(fresh?.elapsedRealtimeNanos!=fix?.elapsedRealtimeNanos)fresh=fix
                    delay(250)
                }
            }
        }
    }
    override fun onStop(){
        cancelWork()
        preview=null;alternatives=emptyList();previewOrigin=null;previewCreated=0L;selected=null;results=emptyList()
        if(!guiding){engine?.gps?.stop();running=false}
        fresh=null
        super.onStop()
    }
    override fun onResume(){
        super.onResume()
        if(allowed&&hasFine())activate()
    }
    private fun cancelWork(){generation++;task?.cancel();task=null;busy=false}
    private fun cancelTrip(){
        cancelWork()
        FieldRouteOwner.end(this)
        if(allowed&&hasFine())running=engine?.gps?.start()==true
        preview=null;alternatives=emptyList();previewOrigin=null;previewCreated=0L;selected=null
    }
    private fun returnToSpaces(){
        setResult(RESULT_OK,Intent().putExtra("open_spaces",true))
        finish()
    }
    private fun search(){
        val e=engine?:return
        val q=externalDestination(query)?:return
        if(busy||guiding)return
        OpenGuidanceBridge.publish(OpenGuidanceSnapshot())
        preview=null;alternatives=emptyList();selected=null;results=emptyList();message="";busy=true
        val token=++generation
        task=lifecycleScope.launch{
            try{
                val found=e.search(q)
                if(token==generation){results=found;if(found.isEmpty())message="No destinations found."}
            }catch(c:CancellationException){throw c}catch(_:Exception){if(token==generation)message="Search unavailable. Wait a moment and retry."}
            finally{if(token==generation)busy=false}
        }
    }
    private fun routeTo(place:OpenPlace){
        val e=engine?:return
        val origin=e.gps.fresh()?:run{message="Waiting for a recent accurate GPS fix.";return}
        if(busy||guiding)return
        selected=place;results=emptyList();preview=null;alternatives=emptyList();previewOrigin=null;previewCreated=0L
        val created=SystemClock.elapsedRealtime()
        busy=true;message="Calculating route…"
        val token=++generation
        task=lifecycleScope.launch{
            try{
                val routes=e.core.getRoutes(origin.toUserLocation(),listOf(Waypoint(coordinate=place.coordinate,kind=WaypointKind.BREAK)))
                    .filter{it.usableFieldRoute()}.take(3)
                if(token!=generation)return@launch
                val now=e.gps.fresh()
                if(routes.isEmpty()||!openPreviewCurrent(SystemClock.elapsedRealtime(),created,now?.distanceTo(origin))){
                    message="No current route. Retry with a fresh GPS fix.";return@launch
                }
                alternatives=routes;preview=routes.first();previewOrigin=origin;previewCreated=created
                message=""
            }catch(c:CancellationException){throw c}catch(_:Exception){if(token==generation)message="Routing unavailable. Retry when connected."}
            finally{if(token==generation)busy=false}
        }
    }
    private fun startRoute(){
        val e=engine?:return
        val route=preview?:return
        val place=selected?:return
        val fix=e.gps.fresh()
        val origin=previewOrigin
        if(fix==null||origin==null||!openPreviewCurrent(SystemClock.elapsedRealtime(),previewCreated,origin.distanceTo(fix))){
            routeTo(place);return
        }
        if(FieldRouteOwner.begin(this,PendingFieldRoute(e,place,route,origin,previewCreated,muted))){
            preview=null;alternatives=emptyList();previewOrigin=null;previewCreated=0L;message=""
        }else message="Navigation could not start. Retry when parked."
    }
    @Composable private fun Consent(){
        Column(Modifier.fillMaxSize().safeDrawingPadding().padding(24.dp).verticalScroll(rememberScrollState()),verticalArrangement=Arrangement.spacedBy(16.dp)){
            Text("Open navigation",style=MaterialTheme.typography.headlineLarge)
            Text("Personal field test · OpenStreetMap")
            Text("Map tiles use OpenFreeMap. Destination searches use Photon; route requests send your current GPS coordinates and destination to the Valhalla public test service. No live traffic or service guarantee. Active guidance uses an Android location foreground service and a notification where permitted. End stops GPS guidance; routes are not restored after process death.")
            Text("Use while parked to configure. Verify guidance against road signs.")
            Button(onClick={allowed=true;activate()},modifier=Modifier.heightIn(min=56.dp).testTag("open-nav-consent")){Text("Enable field navigation")}
            TextButton(onClick={finish()},modifier=Modifier.heightIn(min=48.dp)){Text("Back")}
        }
    }
    @Composable private fun Screen(night:Boolean){
        val e=engine
        val session by OpenGuidanceBridge.state.collectAsStateWithLifecycle()
        val guiding=session.active
        val state=if(e!=null)e.core.state.collectAsStateWithLifecycle().value else NavigationState()
        val fix=fresh
        val active=guiding&&state.tripState is TripState.Navigating
        val current=fix!=null&&openSdkFixCurrent(fix.time,(state.tripState as? TripState.Navigating)?.userLocation?.timestamp?.toEpochMilli())
        val trusted=active&&session.trustedAt(SystemClock.elapsedRealtime())&&current&&((state.tripState as? TripState.Navigating)?.deviation !is RouteDeviation.OffRoute)
        val ui=NavigationUiState.fromFerrostar(state,if(guiding)session.muted else muted).let{
            if(trusted)it else it.copy(location=fix?.toUserLocation(),
                routeGeometry=if(active)it.routeGeometry else preview?.geometry,
                visualInstruction=null,progress=null,remainingSteps=null)
        }
        val camera=rememberSaveableMapViewCamera(MapViewCamera.TrackingUserLocation())
        val controls=remember{mutableStateOf(MapControls())}
        val routePadding=CameraPadding.padding(all=24.dp)
        LaunchedEffect(preview,routePadding){
            preview?.bbox?.let{bbox->
                runCatching{
                    if(bbox.ne.lat>bbox.sw.lat&&bbox.ne.lng>bbox.sw.lng)
                        camera.value=MapViewCamera.BoundingBox(LatLngBounds.from(bbox.ne.lat,bbox.ne.lng,bbox.sw.lat,bbox.sw.lng),
                            padding=routePadding,motion=CameraMotion.Instant)
                    else camera.value=MapViewCamera.Centered(bbox.sw.lat,bbox.sw.lng,zoom=15.0,motion=CameraMotion.Instant)
                }
            }
        }
        val landscape=LocalConfiguration.current.orientation==android.content.res.Configuration.ORIENTATION_LANDSCAPE
        // Offset the tracked position away from the turn panel; keep Lite flat and
        // leave panning/re-centering to the native SDK.
        val navCamera=MapViewCamera.TrackingUserLocationWithBearing(zoom=16.0,pitch=0.0,
            padding=CameraPadding.fractionOfScreen(start=if(landscape).38f else 0f,top=if(landscape).22f else .44f))
        Column(Modifier.fillMaxSize().safeDrawingPadding().imePadding()){
            Row(Modifier.fillMaxWidth().padding(horizontal=8.dp),verticalAlignment=Alignment.CenterVertically){
                TextButton(onClick={if(guiding)returnToSpaces() else finish()},modifier=Modifier.heightIn(min=48.dp)){Text(if(guiding)"Spaces" else "Back")}
                Text(if(guiding)session.destination else "Open navigation",Modifier.weight(1f),maxLines=1,style=MaterialTheme.typography.titleMedium)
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
            if(!guiding&&fix==null)Text("Waiting for accurate GPS",Modifier.padding(horizontal=12.dp),color=MaterialTheme.colorScheme.tertiary)
            if(message.isNotBlank())Text(message,Modifier.padding(horizontal=12.dp),style=MaterialTheme.typography.bodyMedium)
            if(!guiding&&session.status!=null)Text(session.status.orEmpty(),Modifier.padding(horizontal=12.dp),style=MaterialTheme.typography.bodyMedium)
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
                if(guiding){
                    val instruction=ui.visualInstruction
                    Surface(Modifier.align(Alignment.TopStart).padding(12.dp).widthIn(max=360.dp).testTag("open-nav-turn"),
                        color=MaterialTheme.colorScheme.surface,shadowElevation=4.dp){
                        Column(Modifier.padding(14.dp)){
                            if(trusted)Row(verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(10.dp)){
                                OpenManeuverGlyph(session.direction)
                                ui.progress?.let{Text(distance(it.distanceToNextManeuver),style=MaterialTheme.typography.headlineMedium)}
                            }
                            Text(when{
                                trusted->instruction?.primaryContent?.text?:"Waiting for next instruction"
                                session.phase==OpenGuidancePhase.STARTING->"Starting guidance…"
                                session.phase==OpenGuidancePhase.REROUTING->"Recalculating route…"
                                session.phase==OpenGuidancePhase.OFF_ROUTE->session.status?:"Off route · awaiting recalculation"
                                else->"Waiting for current GPS guidance"
                            },style=MaterialTheme.typography.titleLarge)
                            if(trusted){
                                instruction?.secondaryContent?.text?.let{Text(it,style=MaterialTheme.typography.bodyLarge,maxLines=2)}
                                val lanes=instruction?.subContent?.laneInfo?:instruction?.primaryContent?.laneInfo
                                if(lanes!=null)LaneStrip(lanes)
                            }
                        }
                    }
                }
                if(fix?.hasSpeed()==true&&fix.speed.isFinite()&&fix.speed>=0f)Surface(Modifier.align(Alignment.BottomEnd).padding(end=12.dp,bottom=44.dp)){
                    Text("${(fix.speed*3.6f).roundToInt()} km/h",Modifier.padding(12.dp),style=MaterialTheme.typography.headlineMedium)
                }
                Text("© OpenStreetMap contributors · OpenFreeMap",Modifier.align(Alignment.BottomStart).background(MaterialTheme.colorScheme.surface).padding(4.dp),style=MaterialTheme.typography.labelSmall)
            }
            if(guiding){
                Row(Modifier.fillMaxWidth().padding(8.dp),verticalAlignment=Alignment.CenterVertically){
                    Column(Modifier.weight(1f)){
                        Text(ui.progress?.let{"${distance(it.distanceRemaining)} · ${minutes(it.durationRemaining)} · ${arrival(it.durationRemaining)}"}?:"Journey metrics unavailable",style=MaterialTheme.typography.titleMedium)
                        if(session.voiceInterrupted)Text("Voice interrupted",style=MaterialTheme.typography.bodySmall,color=MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    TextButton(onClick={camera.value=navCamera},modifier=Modifier.heightIn(min=48.dp)){Text("Centre")}
                    TextButton(onClick={FieldRouteOwner.service?.toggleMute()},enabled=session.voiceAvailable,modifier=Modifier.heightIn(min=48.dp)){Text(if(!session.voiceAvailable)"Voice off" else if(session.muted)"Unmute" else "Mute")}
                    Button(onClick={cancelTrip();message="Guidance ended"},modifier=Modifier.heightIn(min=48.dp)){Text("End")}
                }
            }else if(preview!=null){
                if(alternatives.size>1)Row(Modifier.fillMaxWidth().padding(horizontal=8.dp),horizontalArrangement=Arrangement.spacedBy(6.dp)){
                    alternatives.forEachIndexed{index,route->
                        FilterChip(selected=preview===route,onClick={preview=route},label={Text("Route ${index+1} · ${minutes(route.steps.sumOf{it.duration})}")})
                    }
                }
                Row(Modifier.fillMaxWidth().padding(8.dp),verticalAlignment=Alignment.CenterVertically){
                    Text(preview?.let{"${distance(it.distance)} · ${minutes(it.steps.sumOf{step->step.duration})}"}?:"Route preview",Modifier.weight(1f),maxLines=2)
                    val currentPreview=openPreviewCurrent(SystemClock.elapsedRealtime(),previewCreated,fix?.let{previewOrigin?.distanceTo(it)})
                    Button(onClick=::startRoute,enabled=fix!=null&&!busy,modifier=Modifier.heightIn(min=56.dp).testTag("open-nav-start")){
                        Text(if(fix!=null&&!currentPreview)"Refresh route" else "Start guidance")
                    }
                }
            }
        }
    }
    @Composable private fun LaneStrip(lanes:List<LaneInfo>){
        if(lanes.size !in 1..8)return
        val labels=lanes.map{lane->lane.directions.mapNotNull{
            openDirectionSymbol(openManeuverDirection(it.trim().replace(' ','_').uppercase(Locale.ROOT)))
        }.distinct().joinToString(" ")}
        if(labels.none{it.isNotBlank()})return
        Row(Modifier.fillMaxWidth().padding(top=8.dp),horizontalArrangement=Arrangement.spacedBy(3.dp)){
            lanes.forEachIndexed{index,lane->
                val color=if(lane.active)MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
                Text(labels[index].ifBlank{"·"},Modifier.weight(1f),color=color,
                    style=MaterialTheme.typography.titleMedium,textAlign=androidx.compose.ui.text.style.TextAlign.Center)
            }
        }
    }
    private fun distance(m:Double)=if(!m.isFinite()||m<0)"—" else if(m>=1000)String.format(Locale.getDefault(),"%.1f km",m/1000)else "${m.roundToInt()} m"
    private fun arrival(s:Double)=if(!s.isFinite()||s<0||s>604800)"—" else android.text.format.DateFormat.getTimeFormat(this).format(java.util.Date(System.currentTimeMillis()+(s*1000).toLong()))
    private fun minutes(s:Double)=if(!s.isFinite()||s<0)"—" else "${(s/60).roundToInt()} min"
}
