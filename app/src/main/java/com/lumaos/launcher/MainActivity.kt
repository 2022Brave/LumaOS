package com.lumaos.launcher

import android.Manifest
import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.os.SystemClock
import android.provider.Settings
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.enableEdgeToEdge
import androidx.activity.compose.setContent
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.compose.foundation.selection.selectable
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.snap
import android.view.MotionEvent
import android.view.KeyEvent
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.clickable
import androidx.compose.foundation.background
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.*
import androidx.compose.runtime.*
import kotlinx.coroutines.flow.collect
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.repeatOnLifecycle
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.animation.core.tween
import com.lumaos.launcher.core.*
import com.lumaos.launcher.data.*
import com.lumaos.launcher.ui.*
import com.lumaos.launcher.ui.design.LocalGlassField
import com.lumaos.launcher.ui.design.LocalOwnedGlassBackdrop
import com.lumaos.launcher.ui.design.LumaSurface
import com.lumaos.launcher.ui.design.LumaAction
import com.lumaos.launcher.ui.design.LumaChoice
import com.lumaos.launcher.ui.design.LumaToggle
import kotlinx.coroutines.delay
import kotlin.math.roundToInt

class MainActivity:ComponentActivity(){
    var destinationRequest by mutableStateOf<String?>(null)
    override fun onNewIntent(intent:Intent){
        super.onNewIntent(intent);setIntent(intent)
        destinationRequest=if(intent.getBooleanExtra("open_phone_link",false))"Phone" else if(intent.hasCategory(Intent.CATEGORY_HOME))"Home" else null
    }
    var touchEpoch by mutableLongStateOf(0L)
        private set
    var touchInProgress by mutableStateOf(false)
        private set
    override fun dispatchTouchEvent(event:MotionEvent):Boolean{
        // Observe without consuming: Google Maps AndroidView, sliders and Compose receive their original gestures.
        when(event.actionMasked){
            MotionEvent.ACTION_DOWN->{touchInProgress=true;touchEpoch++}
            MotionEvent.ACTION_UP,MotionEvent.ACTION_CANCEL->{touchInProgress=false;touchEpoch++}
        }
        return super.dispatchTouchEvent(event)
    }
    private val remoteMediaKeys=ForegroundMediaKeys()
    override fun dispatchKeyEvent(event:KeyEvent):Boolean=
        remoteMediaKeys.dispatch(event)||super.dispatchKeyEvent(event)
    private val vm:LumaViewModel by lazy { NavigationOwner.model(application) }
    private val permissions=registerForActivityResult(ActivityResultContracts.RequestMultiplePermissions()){vm.gps.stop();vm.gps.start()}
    override fun onCreate(savedInstanceState:Bundle?){
        super.onCreate(savedInstanceState)
        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        enableEdgeToEdge(
            statusBarStyle=SystemBarStyle.dark(android.graphics.Color.TRANSPARENT),
            navigationBarStyle=SystemBarStyle.dark(android.graphics.Color.TRANSPARENT)
        )
        window.attributes=window.attributes.apply{
            layoutInDisplayCutoutMode=if(android.os.Build.VERSION.SDK_INT>=30) WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_ALWAYS else WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_SHORT_EDGES
        }
        val devicePerformance=DevicePerformance(this)
        setContent{LumaApp(this,vm,devicePerformance,{permissions.launch(arrayOf(Manifest.permission.ACCESS_FINE_LOCATION,Manifest.permission.ACCESS_COARSE_LOCATION))},{startActivity(Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS))},{chooseHome()})}
    }
    override fun onStart(){super.onStart();vm.setForeground(true)}
    override fun onStop(){remoteMediaKeys.clear();vm.setForeground(false);super.onStop()}
    private fun chooseHome(){
        // Debug builds must not replace the production launcher by accident.
        if(BuildConfig.DEBUG)return
        // Some head units replace the stock settings activity; absence must not crash.
        runCatching{startActivity(homeSelectionIntent(this))}.recoverCatching{
            startActivity(Intent(Settings.ACTION_SETTINGS))
        }.onFailure{android.widget.Toast.makeText(this,"Home settings unavailable on this device",android.widget.Toast.LENGTH_SHORT).show()}
    }
}
@OptIn(ExperimentalLayoutApi::class)
@Composable private fun LumaApp(activity:MainActivity,vm:LumaViewModel,performance:DevicePerformance,allowLocation:()->Unit,allowNotifications:()->Unit,chooseHome:()->Unit){
    val context=LocalContext.current
    val prefs=remember{context.getSharedPreferences("luma_ui",0)}
    var themeMode by remember{mutableStateOf(ThemeMode.entries.firstOrNull{it.name==prefs.getString("theme_mode",null)}?:ThemeMode.DARK)}
    var dashboard by remember{mutableStateOf(DashboardSettings(prefs.getBoolean("weather",false),prefs.getInt("speed_correction",0),prefs.getBoolean("overspeed",false),prefs.getInt("warning_kmh",80),prefs.getBoolean("warning_sound",false)).sanitized())}
    fun saveDashboard(next:DashboardSettings){
        dashboard=next.sanitized()
        prefs.edit().putBoolean("weather",dashboard.weather).putInt("speed_correction",dashboard.speedCorrection).putBoolean("overspeed",dashboard.warning).putInt("warning_kmh",dashboard.warningKmh).putBoolean("warning_sound",dashboard.sound).apply()
    }
    val legacy=remember{context.getSharedPreferences("launcher",0)}
    val cockpitStore=remember{CockpitPreferences(context)}
    val launcherCatalog=remember{LauncherCatalog(context)}
    val automotive=remember{AutomotiveMonitor(context)}
    val automotiveStatus by automotive.state.collectAsStateWithLifecycle()
    val edition=remember{BuildEdition.parse(BuildConfig.LUMA_EDITION)}
    var performanceMode by remember{mutableStateOf(editionPerformanceMode(edition,PerformanceMode.entries.firstOrNull{it.name==prefs.getString("performance",null)}?:editionDefaultMode(edition)))} 
    var device by remember{mutableStateOf(performance.snapshot())}
    val lifecycle=LocalLifecycleOwner.current.lifecycle
    var autoDownload by remember{mutableStateOf(prefs.getBoolean("auto_update_download",true))}
    // Restore the requested five-second fullscreen feature once for the 2.0.8 update.
    remember{
        if(!prefs.getBoolean("immersive_restored_208",false)){
            prefs.edit().putBoolean("auto_immersive",true).putBoolean("immersive_restored_208",true).apply()
        }
        true
    }
    var autoImmersive by remember{mutableStateOf(prefs.getBoolean("auto_immersive",true))}
    var mapNightDim by remember{mutableIntStateOf(sanitizeMapNightDim(prefs.getInt("map_night_dim",0)))}
    fun saveMapNightDim(percent:Int){
        val next=sanitizeMapNightDim(percent)
        mapNightDim=next
        prefs.edit().putInt("map_night_dim",next).apply()
    }
    // 2.0.9 baseline is the conservative renderer; don't carry the old experiment into the stability test.
    remember{
        if(!prefs.getBoolean("stable_renderer_209",false)){
            prefs.edit().putBoolean("experimental_map_optics",false).putBoolean("stable_renderer_209",true).apply()
        }
        true
    }
    val ota=remember{OtaController.get(context)}
    LaunchedEffect(lifecycle,autoDownload){
        var attempted=false
        lifecycle.repeatOnLifecycle(Lifecycle.State.RESUMED){
            if(!attempted){
                if(autoDownload&&!BuildConfig.DEBUG)ota.checkAndDownload() else ota.perform{poll()}
                attempted=true
            }
            while(true){
                if(ota.state.value.phase=="downloading")ota.perform(showBusy=false){poll()}
                delay(if(ota.state.value.phase=="downloading")750 else 2000)
            }
        }
    }
    LaunchedEffect(lifecycle){
        lifecycle.repeatOnLifecycle(Lifecycle.State.RESUMED){
            GuidanceBus.requestRefresh()
            automotive.start()
            try{while(true){automotive.refresh();delay(10000)}}finally{automotive.stop()}
        }
    }
    LaunchedEffect(lifecycle){
        lifecycle.repeatOnLifecycle(Lifecycle.State.RESUMED){
            try{while(true){val next=performance.snapshot();if(next!=device)device=next;delay(3000)}}finally{performance.restore()}
        }
    }
    var showStartup by remember{mutableStateOf(prefs.getBoolean("startup_animation",true)&&!StartupSession.shown)}
    var startupEnabled by remember{mutableStateOf(prefs.getBoolean("startup_animation",true))}
    
    var cockpit by remember{mutableStateOf(cockpitStore.load())}
    val media by MediaBridge.state.collectAsStateWithLifecycle()
    var editCockpit by remember{mutableStateOf(false)}
    var resizeCockpit by remember{mutableStateOf(false)}
    val defaultMake=if(legacy.contains("luma_make"))legacy.getInt("luma_make",1) else 1
    var make by remember{mutableIntStateOf(prefs.getInt("make",defaultMake).coerceIn(makes.indices))}
    val defaultPalette=legacy.getInt("luma_palette",0).takeIf{it>0}?.minus(1)?:defaultPalettes[make]
    var palette by remember{mutableIntStateOf(prefs.getInt("palette",defaultPalette).coerceIn(palettes.indices))}
    var page by rememberSaveable{mutableStateOf(if(activity.intent?.getBooleanExtra("open_phone_link",false)==true)"Phone" else "Home")}
    // Shared navigation-result and dock callbacks need the controls state before registration.
    var immersive by remember{mutableStateOf(false)}
    var revealEpoch by remember{mutableIntStateOf(0)}
    LaunchedEffect(activity.destinationRequest){activity.destinationRequest?.let{page=it;activity.destinationRequest=null}}
    var modernShell by remember{mutableStateOf(!prefs.getBoolean("legacy_shell",false))}
    var shellStyle by remember{mutableStateOf(if(modernShell&&!prefs.getBoolean("v4_design_selected",false))ShellStyle.EXPRESSIVE else ShellStyle.entries.firstOrNull{it.name==prefs.getString("shell_style",null)}?:ShellStyle.EXPRESSIVE)}
    val glassOpacity=.84f
    val ambientGlow=.65f
    val portrait=androidx.compose.ui.platform.LocalConfiguration.current.orientation!=android.content.res.Configuration.ORIENTATION_LANDSCAPE
    val spacesKey=if(portrait)"spaces_portrait_v1" else "spaces_landscape_v1"
    var spaceOrder by remember(spacesKey){mutableStateOf(restoreSpaceOrder(prefs.getString(spacesKey+"_order",null)))}
    var spaceLayouts by remember(spacesKey){mutableStateOf(restoreSpaceLayouts(prefs.getString(spacesKey+"_layouts",null)))}
    var currentSpace by remember(spacesKey){mutableStateOf(selectedSpace(spaceOrder,prefs.getString(spacesKey+"_selected",null)))}
    var canvasLayout by remember(portrait,shellStyle){mutableStateOf(loadCanvas(prefs,portrait,shellStyle,CanvasSurface.MAP))}
    var driveCanvasLayout by remember(portrait,shellStyle){mutableStateOf(loadCanvas(prefs,portrait,shellStyle,CanvasSurface.DRIVE))}
    var driveMediaLayout by remember(portrait,shellStyle){mutableStateOf(loadDriveMedia(prefs,portrait,shellStyle))}
    var canvasTargetName by rememberSaveable{mutableStateOf(CanvasSurface.MAP.name)}
    val canvasTarget=CanvasSurface.entries.firstOrNull{it.name==canvasTargetName}?:CanvasSurface.MAP
    var canvasBack by rememberSaveable{mutableStateOf("Settings")}
    val oldHomeKey=if(portrait)"home_portrait" else "home_landscape"
    val homeKey=oldHomeKey+"_"+shellStyle.name
    var homeOrder by remember(homeKey){mutableStateOf(normalizeHomeOrder(prefs.getString(homeKey+"_order",prefs.getString(oldHomeKey+"_order","")).orEmpty().split(",")))}
    var homeScale by remember(homeKey){mutableFloatStateOf(prefs.getFloat(homeKey+"_scale",prefs.getFloat(oldHomeKey+"_scale",1f)).coerceIn(.8f,1.25f))}
    val obd by ObdBridge.state.collectAsStateWithLifecycle()
    val phoneLink by PhoneLink.state.collectAsStateWithLifecycle()
    val phoneDestination by PhoneLink.destination.collectAsStateWithLifecycle()
    var settingsSectionName by rememberSaveable{mutableStateOf("")}
    val settingsSection=SettingsSection.entries.firstOrNull{it.name==settingsSectionName}
    androidx.activity.compose.BackHandler(page=="Settings"&&settingsSection!=null){settingsSectionName=""}
    val fixes=vm.gps.fixes.collectAsStateWithLifecycle()
    val external=vm.externalNavigation.collectAsStateWithLifecycle()
    val rawNative=vm.native.collectAsStateWithLifecycle()
    val recovery by vm.resumeDestination.collectAsStateWithLifecycle()
    val voiceEnabled by vm.voiceEnabled.collectAsStateWithLifecycle()
    val options by vm.options.collectAsStateWithLifecycle()
    val preview by vm.preview.collectAsStateWithLifecycle()
    val pit by vm.pit.collectAsStateWithLifecycle()
    val original by vm.originalDestination.collectAsStateWithLifecycle()
    val preferred by vm.preferredProvider.collectAsStateWithLifecycle()
    val recents by vm.recents.collectAsStateWithLifecycle()
    val exportBackup=rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/json")){uri->uri?.let(vm::exportPlaces)}
    val importBackup=rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()){uri->uri?.let(vm::importPlaces)}
    val notificationPermission=rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()){}
    var showPit by remember{mutableStateOf(false)}
    val connected by vm.connected.collectAsStateWithLifecycle()
    val saved by vm.places.collectAsStateWithLifecycle()
    val homeDestination=remember(saved){RecentDestinationsPolicy.findShortcut(saved.map{it.category to it.destination()},"Home")}
    val workDestination=remember(saved){RecentDestinationsPolicy.findShortcut(saved.map{it.category to it.destination()},"Work")}
    val capabilities=remember(activity){VehicleCapabilities(activity)}
    var wifiActive by remember{mutableStateOf<Boolean?>(null)}
    var btConnected by remember{mutableStateOf(false)}
    var btStatus by remember{mutableStateOf("Unknown")}
    var locationEnabled by remember{mutableStateOf<Boolean?>(null)}
    var locationAllowed by remember{mutableStateOf(false)}
    var preciseLocationAllowed by remember{mutableStateOf(false)}
    var showHomeWeather by rememberSaveable{mutableStateOf(false)}
    fun locationPermitted()=context.checkSelfPermission(Manifest.permission.ACCESS_FINE_LOCATION)==android.content.pm.PackageManager.PERMISSION_GRANTED||
        context.checkSelfPermission(Manifest.permission.ACCESS_COARSE_LOCATION)==android.content.pm.PackageManager.PERMISSION_GRANTED
    fun openQuickSettings(action:String){
        if(!capabilities.open(action)) {
            page="Control"
            android.widget.Toast.makeText(context,"System settings unavailable on this device",android.widget.Toast.LENGTH_SHORT).show()
        }
    }
    val homeBluetoothPermission=rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()){granted->
        btStatus=capabilities.snapshot().bluetooth
        if(granted)openQuickSettings(Settings.ACTION_BLUETOOTH_SETTINGS)
        else android.widget.Toast.makeText(context,"Allow Nearby devices in LumaOS app permissions to show Bluetooth status.",android.widget.Toast.LENGTH_LONG).show()
    }
    LaunchedEffect(lifecycle,capabilities){
        lifecycle.repeatOnLifecycle(Lifecycle.State.RESUMED){
            while(true){
                val snap=capabilities.snapshot()
                if(snap.wifi!=wifiActive)wifiActive=snap.wifi
                btStatus=snap.bluetooth
                locationAllowed=locationPermitted()
                preciseLocationAllowed=context.checkSelfPermission(Manifest.permission.ACCESS_FINE_LOCATION)==android.content.pm.PackageManager.PERMISSION_GRANTED
                locationEnabled=runCatching{context.getSystemService(android.location.LocationManager::class.java)?.let{androidx.core.location.LocationManagerCompat.isLocationEnabled(it)}}.getOrNull()
                val bt=snap.bluetooth=="A2DP connected"
                if(bt!=btConnected)btConnected=bt
                delay(3000)
            }
        }
    }
    val message by vm.message.collectAsStateWithLifecycle()
    val now=remember{mutableLongStateOf(SystemClock.elapsedRealtime())}
    LaunchedEffect(lifecycle){lifecycle.repeatOnLifecycle(Lifecycle.State.RESUMED){while(true){now.longValue=SystemClock.elapsedRealtime();delay(1000)}}}
    val presentation=rememberNavigationPresentation(fixes,now,rawNative,external)
    val valid by presentation.valid
    val native by presentation.native
    val guidance by presentation.guidance
    val externalActive by presentation.externalActive
    val nativeHasRoute by presentation.hasRoute
    val nativeBusy by presentation.busy
    val activeProviders by presentation.activeProviders
    val nativeActive=nativeHasRoute||nativeBusy
    val openGuidance by OpenGuidanceBridge.state.collectAsStateWithLifecycle()
    val openActive=BuildConfig.OPEN_NAVIGATION_FIELD&&openGuidance.active
    val anyGuidance=nativeActive||externalActive||openActive
    // Visual preferences do not depend on GPS, speed or navigation state.
    fun requestVisualSetup(section:SettingsSection){page="Settings";settingsSectionName=section.name}
    val canStyle=true
    val dashboardInfo by rememberDashboardInfoState(dashboard,fixes,nativeActive||openActive,externalActive)
    // Do not oscillate the whole UI between animation tiers as a stationary GPS fix expires.
    val motionBudget=editionMotionBudget(edition,performanceMode,cockpit.motion,device,!nativeHasRoute&&!externalActive&&!openActive)
    val stoppedForOptics by remember(presentation.valid){derivedStateOf{
        val f=presentation.valid.value
        f!=null&&f.accuracyM<=15f&&f.speedKmh?.let{it.isFinite()&&it in 0f..3f}==true
    }}
    // Google imagery is never captured or distorted; artwork optics remain independently gated.
    val mapOptics=false
    val decorativeMotion=editionPolishAllowed(edition,device,motionBudget,stoppedForOptics,anyGuidance)
    // Never change layer topology simply because a GPS speed reading oscillates at rest.
    // Interaction feedback is cheap and independent of the parked optical-effects gate.
    // Moving/active guidance, reduced motion and Lite still take the conservative path.
    val movingForInteraction by remember(presentation.valid){derivedStateOf{
        presentation.valid.value?.speedKmh?.let{it.isFinite()&&it>3f}==true
    }}
    val layoutEditingBlocked=movingForInteraction||anyGuidance
    fun parkedEditWarning(){android.widget.Toast.makeText(context,"Park before changing the layout",android.widget.Toast.LENGTH_SHORT).show()}
    fun editHome(){if(layoutEditingBlocked)parkedEditWarning()else page="HomeEditor"}
    var pendingCanvas by remember{mutableStateOf<CanvasSurface?>(null)}
    var canvasSession by remember{mutableStateOf(false)}
    var canvasRequireFix by remember{mutableStateOf(false)}
    val knownParked=canEditCockpit(valid,now.longValue)
    val canvasMotionBlocked=!visualSetupAllowed(valid,now.longValue,anyGuidance,true)
    val canvasEditBlocked=canvasMotionBlocked||(canvasRequireFix&&!knownParked)||!canvasSession
    fun openCanvas(surface:CanvasSurface,requireFix:Boolean){
        if(canvasMotionBlocked){parkedEditWarning();return}
        canvasSession=true;canvasRequireFix=requireFix
        canvasTargetName=surface.name;canvasBack=page;page="Canvas"
    }
    fun editCanvas(surface:CanvasSurface){
        if(canvasMotionBlocked){parkedEditWarning();return}
        pendingCanvas=surface
    }
    LaunchedEffect(canvasEditBlocked,layoutEditingBlocked,page){
        if(page=="Canvas"&&canvasEditBlocked){page=canvasBack;parkedEditWarning()}
        if(page=="HomeEditor"&&layoutEditingBlocked){page="Home";parkedEditWarning()}
        if(page!="Canvas")canvasSession=false
    }
    LaunchedEffect(canvasMotionBlocked){if(canvasMotionBlocked)pendingCanvas=null}
    DisposableEffect(lifecycle){
        val observer=androidx.lifecycle.LifecycleEventObserver{_,event->
            if(event==Lifecycle.Event.ON_STOP){
                pendingCanvas=null
                if(page=="Canvas"){page=canvasBack;canvasSession=false}
            }
        }
        lifecycle.addObserver(observer)
        onDispose{lifecycle.removeObserver(observer)}
    }
    val accessibleTouch=remember(context){context.getSystemService(android.view.accessibility.AccessibilityManager::class.java)?.isTouchExplorationEnabled==true}
    val interactionLevel=if(edition==BuildEdition.LITE||anyGuidance||movingForInteraction||accessibleTouch)0
        else if(stoppedForOptics)motionBudget.level else minOf(1,motionBudget.level)
    val uiMotion=when{
        page=="Map"||page=="Cockpit" -> motionBudget.copy(level=0)
        else -> motionBudget.copy(level=interactionLevel)
    }
    // Keep resolution and mode selection with Android. Release the hint on pause.
    val mapCameraLevel=mapCameraMotionLevel(motionBudget)
    val rateHint by rememberUpdatedState(if(page=="Music" || page=="Map" || page=="Cockpit" || page=="Home") refreshHint(android.os.Build.VERSION.SDK_INT,device,motionBudget) else null)
    LaunchedEffect(lifecycle,performance){
        lifecycle.repeatOnLifecycle(Lifecycle.State.RESUMED){
            try { snapshotFlow { rateHint }.collect { performance.requestRate(it) } }
            finally { performance.requestRate(null) }
        }
    }
    fun saveCockpit(next:CockpitConfig){cockpit=next.sanitized();cockpitStore.save(cockpit)}
    var query by rememberSaveable{mutableStateOf("")}
    // A head-unit locale is not a reliable location. Default to unfiltered,
    // GPS-biased search; only an explicit region selection restricts results.
    var searchRegion by rememberSaveable{mutableStateOf(prefs.getString("search_region_v2","AUTO")?:"AUTO")}
    val country=explicitSearchCountry(searchRegion)
    LaunchedEffect(page){vm.cancelSearch()}
    var savedQuery by rememberSaveable{mutableStateOf("")}
    var savedCategory by rememberSaveable{mutableStateOf("All")}
    var target by remember{mutableStateOf<Destination?>(null)}
    var mapReview by remember{mutableStateOf<Destination?>(null)}
    val reviewAllowed=destinationReviewAllowed(nativeHasRoute,nativeBusy,externalActive||openActive)
    val visibleReview=mapReview.takeIf{page=="Map"&&reviewAllowed}
    var googleReviewId by remember{mutableStateOf<String?>(null)}
    LaunchedEffect(page,reviewAllowed){if(page!="Map"||!reviewAllowed){mapReview=null;googleReviewId=null}}
    var editing by remember{mutableStateOf<SavedPlace?>(null)}
    var saving by remember{mutableStateOf<Destination?>(null)}
    var deleting by remember{mutableStateOf<SavedPlace?>(null)}
    var localMessage by remember{mutableStateOf<String?>(null)}
    val snackbar=remember{SnackbarHostState()}
    LaunchedEffect(message,localMessage){(message?:localMessage)?.let{snackbar.showSnackbar(it);vm.clearMessage();localMessage=null}}
    // An active route may finish while another Space/app is visible. Surface the
    // terminal event on return, instead of silently removing its guidance band.
    var shownOpenTerminal by rememberSaveable{mutableStateOf<String?>(null)}
    LaunchedEffect(openGuidance.terminalEvent,lifecycle){
        if(BuildConfig.OPEN_NAVIGATION_FIELD) lifecycle.repeatOnLifecycle(Lifecycle.State.RESUMED){
            val event=openGuidance.terminalEvent
            val notice=openGuidance.terminalMessage()
            if(event!=null&&notice!=null&&event!=shownOpenTerminal){
                snackbar.showSnackbar(notice,withDismissAction=true,duration=SnackbarDuration.Long)
                shownOpenTerminal=event
            }
        }
    }
    val chromeLevel=continuityChromeLevel(page,motionBudget,device)
    val rotationProgress=rememberOrientationProgress(motionBudget.copy(level=chromeLevel))
    val pageState=rememberSaveableStateHolder()
    val mapViewport=remember{MapViewportMemory()}
    val baseMaps=remember(context){BaseMapController(context)}
    // A double tap must not create two Activities competing for the singleton
    // Google Navigator. Activity Result also resets the launch latch on Back.
    var guidanceLaunchInFlight by rememberSaveable{mutableStateOf(false)}
    val guidanceLauncher=rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()){result->
        guidanceLaunchInFlight=false
        if(result.resultCode==android.app.Activity.RESULT_OK&&result.data?.getBooleanExtra("open_spaces",false)==true){
            immersive=false;revealEpoch++;page="Spaces"
        }
    }
    fun launchGoogleGuidance(intent:Intent):Boolean{
        if(openActive||guidanceLaunchInFlight){localMessage="End existing guidance before opening Google Navigation.";return false}
        guidanceLaunchInFlight=true
        return runCatching{guidanceLauncher.launch(intent);true}.getOrElse{
            guidanceLaunchInFlight=false;localMessage="Google Navigation could not open.";false
        }
    }
    fun openOpenNavigation(initial:String=""){
        if(!BuildConfig.OPEN_NAVIGATION_FIELD)return
        if((!openActive&&(nativeActive||externalActive))||guidanceLaunchInFlight){localMessage="End existing guidance before starting open navigation.";return}
        guidanceLaunchInFlight=true
        runCatching{guidanceLauncher.launch(Intent(activity,OpenNavigationActivity::class.java)
            .putExtra("initial_query",initial.take(256)))}
            .onFailure{guidanceLaunchInFlight=false;localMessage="Open navigation could not open."}
    }
    fun openGoogleGuidance(d:Destination,placeId:String?=null):Boolean{
        if(anyGuidance){localMessage="End current guidance before starting a new Google route.";return false}
        if(baseMaps.guidanceAvailability!=GoogleGuidanceAvailability.READY){
            localMessage=baseMaps.guidanceAvailability.message;return false
        }
        val intent=Intent(activity,GoogleNavPreviewActivity::class.java)
            .putExtra("right_hand_drive",cockpit.mapFirst)
            .putExtra("latitude",d.point.lat).putExtra("longitude",d.point.lon)
            .putExtra("destination_name",if(placeId==null)d.name else "Selected Google place")
        placeId?.let{intent.putExtra("place_id",it)}
        return launchGoogleGuidance(intent)
    }
    val destinationSearch=rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()){result->
        if(result.resultCode==android.app.Activity.RESULT_OK){
            val data=result.data
            val place=googlePlaceSelection(data?.getStringExtra("place_id"),
                data?.getDoubleExtra("latitude",Double.NaN)?:Double.NaN,
                data?.getDoubleExtra("longitude",Double.NaN)?:Double.NaN)
            if(place!=null){
                // Only transient selection data; no Places result is passed to the old
                // recent/saved-destination store or third-party routing engine.
                val d=Destination("Selected Google place","",place.point)
                if(!reviewAllowed){localMessage="End current guidance before reviewing a new destination.";return@rememberLauncherForActivityResult}
                query=""
                // Selecting an autocomplete result previews the destination;
                // only a separate Start action opens Google Navigation.
                mapReview=d;googleReviewId=place.placeId;page="Map"
            }
        }
    }
    fun openGoogleSearch(initial:String=""){
        if(anyGuidance||guidanceLaunchInFlight){localMessage="End existing guidance before searching for a new destination.";return}
        if(!baseMaps.googleKeyReady||!baseMaps.playServices){localMessage=baseMaps.availability.message;return}
        val intent=Intent(activity,GoogleDestinationSearchActivity::class.java).putExtra("initial_query",initial).putExtra("country",country)
        runCatching{destinationSearch.launch(intent)}.onFailure{localMessage="Google Places could not open."}
    }
    val sharedDestinationBlocked=layoutEditingBlocked||!reviewAllowed||guidanceLaunchInFlight
    fun reviewSharedDestination(place:String){
        if(sharedDestinationBlocked)return
        // Claim only the currently displayed share. A newer share remains in the inbox.
        if(!PhoneLink.claimDestination(place))return
        val coordinates=explicitSharedCoordinates(place)
        if(coordinates!=null){
            target=null;googleReviewId=null
            mapReview=Destination("Shared location",place,coordinates)
            page="Map"
        }else{
            query=place;page="Search"
        }
    }
    fun resumeGoogleRecovery(){recovery?.let{openGoogleGuidance(it)}}
    // Single movable native map shared between the two visible map pages. Other pages
    // deliberately release the surface instead of running an invisible GPU renderer.
    val mapPresentation by rememberUpdatedState(presentation)
    val mapPin by rememberUpdatedState<(Coordinates)->Unit>({point->saving=Destination("Map pin","",point)})
    val reviewForMap by rememberUpdatedState(visibleReview)
    val unavailableUiOwned by rememberUpdatedState(modernShell&&(page=="Cockpit"||((page=="Map"||page=="Spaces")&&visibleReview==null)))
    val sharedMap=remember{movableContentOf<Modifier>{m->
        val live=mapPresentation
        val route=live.native.value
        ProviderMap(baseMaps,live.valid.value,route.route,m,progress=route.progress,onPin=mapPin,destinationReview=reviewForMap,unavailableUiOwnedByOverlay=unavailableUiOwned)
    }}
    val immersiveEligible=autoImmersive&&!accessibleTouch&&immersivePage(page)&&!editCockpit&&!resizeCockpit&&!showStartup&&!showPit&&target==null&&preview==null&&visibleReview==null&&saving==null&&editing==null&&deleting==null
    // Reset synchronously only on actual page/eligibility changes, never on touch or GPS updates.
    var expandedMap by remember(page,immersiveEligible){mutableStateOf(false)}
    val fullScreen=immersive&&immersiveEligible
    val overlayMap=immersiveEligible&&immersiveOverlayPage(page)&&expandedMap
    // Leaf observer prevents touchEpoch/touchInProgress from recomposing LumaApp, Settings or Map.
    ImmersiveIdleObserver(
        activity=activity,
        page=page,
        immersiveEligible=immersiveEligible,
        revealEpoch=revealEpoch,
        lifecycle=lifecycle,
        onImmersiveChange={active->
            if(active&&immersiveOverlayPage(page))expandedMap=true
            immersive=active
        }
    )
    DisposableEffect(lifecycle){
        val observer=androidx.lifecycle.LifecycleEventObserver{_,event->
            if(event==Lifecycle.Event.ON_PAUSE){immersive=false;revealEpoch++}
        }
        lifecycle.addObserver(observer)
        onDispose{lifecycle.removeObserver(observer)}
    }
    androidx.activity.compose.BackHandler(!fullScreen&&page!="Home"&&!(page=="Settings"&&settingsSection!=null)&&target==null&&preview==null&&!editCockpit&&!showPit&&saving==null&&editing==null&&deleting==null){page="Home"}
    androidx.activity.compose.BackHandler(page=="Canvas"){page=canvasBack}
    androidx.activity.compose.BackHandler(fullScreen){immersive=false;revealEpoch++}
    androidx.activity.compose.BackHandler(visibleReview!=null){mapReview=null;googleReviewId=null}
    val barController=remember(activity){androidx.core.view.WindowCompat.getInsetsController(activity.window,activity.window.decorView)}
    // Home is an edge-to-edge launcher, not an idle content page. The physical
    // cutout is still protected inside V4Home; system bars can be reached by swipe.
    val homeFullscreen=modernShell&&page=="Home"&&!accessibleTouch&&!showStartup
    val immersiveShell=modernShell&&!accessibleTouch&&!showStartup&&page!="Search"
    val hideSystemBars=fullScreen||overlayMap||homeFullscreen||immersiveShell
    LaunchedEffect(hideSystemBars){
        barController.systemBarsBehavior=WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
        // After the first Map fullscreen entry, subsequent dock reveals are overlays.
        if(hideSystemBars)barController.hide(WindowInsetsCompat.Type.systemBars()) else barController.show(WindowInsetsCompat.Type.systemBars())
    }
    DisposableEffect(barController){onDispose{barController.show(WindowInsetsCompat.Type.systemBars())}}
    CompositionLocalProvider(LocalMotionBudget provides uiMotion,LocalMapCameraMotionLevel provides mapCameraLevel,LocalOrientationProgress provides rotationProgress,LocalOrientationChromeLevel provides chromeLevel,LocalMapViewport provides mapViewport,LocalImmersiveMap provides fullScreen,LocalDriveChromeInset provides (if(modernShell&&(page=="Cockpit"||page=="Spaces"))44.dp else 0.dp),LocalExperimentalMapEffects provides false,LocalMapTextureSurface provides false,LocalOpticalLevel provides motionBudget.level,LocalWaterDropMapOptics provides false,LocalMapOpticalPixels provides mapOpticalPixelBudget(device.memoryMb),LocalMapNightDim provides mapNightDim,LocalLumaV4 provides modernShell,LocalV4Opacity provides glassOpacity,LocalV4Glow provides ambientGlow,LocalV4DecorativeMotion provides decorativeMotion){
    // The old per-second dashboard recomposition also happened to drive auto-night.
    // Keep that feature independent of GPS, media and the clock shown on Cockpit.
    var hour by remember(themeMode){mutableIntStateOf(java.util.Calendar.getInstance().get(java.util.Calendar.HOUR_OF_DAY))}
    LaunchedEffect(lifecycle,themeMode){
        if(themeMode==ThemeMode.AUTO_NIGHT)lifecycle.repeatOnLifecycle(Lifecycle.State.RESUMED){
            while(true){hour=java.util.Calendar.getInstance().get(java.util.Calendar.HOUR_OF_DAY);delay(30000)}
        }
    }
    val dark=darkTheme(themeMode,androidx.compose.foundation.isSystemInDarkTheme(),if(themeMode==ThemeMode.AUTO_NIGHT)hour else 0)
    LaunchedEffect(dark,barController){
        barController.isAppearanceLightStatusBars=!dark
        barController.isAppearanceLightNavigationBars=!dark
    }
    LumaTheme(palette,dark,shellStyle){
        Scaffold(containerColor=MaterialTheme.colorScheme.background,contentColor=MaterialTheme.colorScheme.onBackground,
            contentWindowInsets=WindowInsets(0,0,0,0),snackbarHost={SnackbarHost(snackbar)}){inset->
            BoxWithConstraints(Modifier.fillMaxSize().background(if(immersivePage(page))MaterialTheme.colorScheme.surfaceContainer else MaterialTheme.colorScheme.background).padding(inset)){
                val wide=maxWidth>=600.dp || (maxWidth>=480.dp&&maxWidth>maxHeight*1.2f)
                val pages=if(modernShell)listOf("Home","Map","Cockpit","Music","Vehicle","Phone","Apps")else listOf("Home","Cockpit","Map","Music","Apps","Saved","Settings")
                val searchKeyboard=page=="Search"&&WindowInsets.ime.getBottom(LocalDensity.current)>0
                val keyboard=LocalSoftwareKeyboardController.current
                val content:@Composable (Modifier)->Unit={modifier->
                    // Let map content use the cutout-side canvas; keep interactive settings and music inside safe bounds.
                    // Cockpit owns per-pane insets, so the backgrounds fill both sides of the display.
                    val mapEdge=if(page=="Map"||page=="Cockpit"||(modernShell&&page=="Home"))MapCanvasEdge.BOTH else MapCanvasEdge.NONE
                    val safeSides=when(mapEdge){
                        MapCanvasEdge.BOTH->null
                        MapCanvasEdge.START->WindowInsetsSides.End
                        MapCanvasEdge.END->WindowInsetsSides.Start
                        MapCanvasEdge.NONE->WindowInsetsSides.Horizontal
                    }
                    val verticalSafe=when(page){
                        "Map","Cockpit","Music"->Modifier
                        "Home"->if(modernShell)Modifier else Modifier.windowInsetsPadding(WindowInsets.systemBarsIgnoringVisibility.only(WindowInsetsSides.Vertical))
                        "Search"->Modifier.windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Vertical))
                        else->if(modernShell)Modifier else Modifier.windowInsetsPadding(WindowInsets.systemBarsIgnoringVisibility.only(WindowInsetsSides.Vertical))
                    }
                    val edgeSafe=if(safeSides==null)Modifier else Modifier.windowInsetsPadding(WindowInsets.displayCutout.only(safeSides))
                    V4PageCanvas(modifier.testTag("page-$page"),modernShell&&page !in setOf("Map","Cockpit","Home","Music","Canvas","HomeEditor","Vehicle","VehicleDiagnostics","VehicleAnalytics")){
                        // Safe cutout padding belongs to foreground controls, not the page material.
                        Box(Modifier.fillMaxSize().then(verticalSafe).then(edgeSafe)){
                        pageState.SaveableStateProvider(page){if(openActive&&page in setOf("Map","Cockpit"))OpenGuidanceReturnPanel(openGuidance,{openOpenNavigation()}) else when(page){
                            "Home"->if(modernShell)V4Home(media,phoneLink.connected,obd.connected,{p->page=p},order=homeOrder,tileScale=homeScale,onEdit={editHome()},
                                quickState=HomeQuickState(btStatus,wifiActive,when{locationEnabled==false->"Off";!locationAllowed->"Permission";!preciseLocationAllowed->"Approximate";valid!=null->"Fix";locationEnabled==null->"Unknown";else->"Searching"},dashboardInfo.weather),
                                onSpaces={page="Spaces"},destinationWaiting=phoneDestination!=null,onQuick={key->when(key){
                                    "Bluetooth"->if(android.os.Build.VERSION.SDK_INT>=31&&context.checkSelfPermission(Manifest.permission.BLUETOOTH_CONNECT)!=android.content.pm.PackageManager.PERMISSION_GRANTED)
                                        homeBluetoothPermission.launch(Manifest.permission.BLUETOOTH_CONNECT) else openQuickSettings(Settings.ACTION_BLUETOOTH_SETTINGS)
                                    "Wi-Fi"->openQuickSettings(Settings.ACTION_WIFI_SETTINGS)
                                    "GPS"->if(!preciseLocationAllowed)allowLocation()else openQuickSettings(Settings.ACTION_LOCATION_SOURCE_SETTINGS)
                                    "Weather"->showHomeWeather=true
                                    else->Unit
                                }})else HomeScreen(media,valid,guidance,phoneLink.connected,{p->page=p},nativeInstruction=native.progress?.let{p->when{p.arrived->"Arrived";p.gpsLost->"Waiting for GPS";else->p.nextInstruction.takeIf{it.isNotBlank()}}})
                            "Spaces"->key(spacesKey){
                                val trips by vm.localTrips.collectAsStateWithLifecycle()
                                val roadMotion by vm.tripMotionStatus.collectAsStateWithLifecycle()
                                LumaSpaces(spaceOrder,currentSpace,{space->
                                    currentSpace=space;prefs.edit().putString(spacesKey+"_selected",space.name).apply()
                                },spaceLayouts,{workspace,bank->
                                    spaceOrder=workspace.order;spaceLayouts=workspace.layouts
                                    currentSpace=selectedSpace(spaceOrder,workspace.selected.name)
                                    val transaction=prefs.edit().putString(spacesKey+"_order",spaceOrder.joinToString(","){it.name})
                                        .putString(spacesKey+"_layouts",encodeSpaceLayouts(spaceLayouts))
                                        .putString(spacesKey+"_selected",currentSpace.name)
                                        .putString(spaceGridMapKey(spacesKey),encodeSpaceGridMap(workspace.grids))
                                    for(slot in 1..SPACE_PROFILE_SLOTS){
                                        val saved=bank[slot]
                                        if(saved==null)transaction.remove(spaceProfileKey(spacesKey,slot))
                                        else transaction.putString(spaceProfileKey(spacesKey,slot),encodeNamedSpaceProfile(saved))
                                    }
                                    transaction.apply()
                                },editBlocked=canvasMotionBlocked,knownParked=knownParked,navigationActive=anyGuidance,
                                    onOpenMap={if(openActive)openOpenNavigation() else page="Cockpit"},canvasProfile=spacesKey,
                                    guidance={
                                        if(!openActive)PersistentGuidanceCapsule(native,guidance,externalActive,{page="Cockpit"},
                                            modifier=Modifier.fillMaxWidth().padding(horizontal=8.dp,vertical=4.dp),
                                            activeProviders=activeProviders,onSelectProvider=vm::preferExternal)
                                    },
                                    companion={kind->
                                        SpaceCompanionPanel(kind,valid?.speedKmh?.toDouble(),media,
                                            obd.value(0x0C,now.longValue)?.toDouble(),obd.value(0x05,now.longValue)?.toDouble(),
                                            trips.history.firstOrNull()?.let{it.estimatedMetres/1000.0},dashboardInfo.weather){page="Music"}
                                    }
                                ){space->
                                    when(space){
                                        LumaSpace.NAVIGATION->if(openActive)OpenGuidanceReturnPanel(openGuidance,{openOpenNavigation()}) else CompositionLocalProvider(LocalGlassField provides null,LocalOwnedGlassBackdrop provides false){ Box(Modifier.fillMaxSize()){
                                            sharedMap(Modifier.fillMaxSize())
                                            val review=visibleReview
                                            val gpsStatus=when{locationEnabled==false->"Off";locationEnabled!=true->"Unknown";!locationAllowed->"Permission";!preciseLocationAllowed->"Approximate";valid!=null->"Fix";else->"Searching"}
                                            if(review!=null)DestinationReviewPanel(review,valid!=null,
                                                onStart={if(openGoogleGuidance(review,googleReviewId)){mapReview=null;googleReviewId=null}},
                                                onSave={if(googleReviewId==null)saving=review},onClose={mapReview=null;googleReviewId=null},
                                                modifier=Modifier.align(Alignment.TopStart).padding(start=8.dp,top=52.dp,end=64.dp).widthIn(max=420.dp).fillMaxWidth(),
                                                allowSave=googleReviewId==null,guidanceAvailable=baseMaps.guidanceAvailability==GoogleGuidanceAvailability.READY)
                                            else V4MapOverlay(native,guidance,valid?.speedKmh,{page="Search"},vm::stopNative,{page="Saved"},
                                                driveCanvasLayout,true,modifier=Modifier.padding(top=44.dp),externalActive=externalActive,driveMode=true,
                                                telemetry=DriveTelemetry(obd.value(0x0C,now.longValue),obd.value(0x05,now.longValue),
                                                    instantFuelEconomy(obd.value(0x0D,now.longValue),obd.value(0x5E,now.longValue))),onRetry=vm::retryFailedRoute,
                                                unavailable=baseMaps.takeIf{it.availability!=GoogleMapAvailability.READY})
                                            V4DriveStatusBar(HomeQuickState(btStatus,wifiActive,gpsStatus,dashboardInfo.weather),
                                                Modifier.align(Alignment.TopCenter).padding(horizontal=4.dp),overlay=true)
                                        } }
                                        LumaSpace.COCKPIT->BoxWithConstraints(Modifier.fillMaxSize().padding(12.dp)){
                                            val wide=maxWidth>=500.dp&&maxHeight>=220.dp
                                            val gauge:@Composable (Modifier)->Unit={m->V4Gauge(valid?.speedKmh,180f,"km/h",m.testTag("space-speed"))}
                                            val details:@Composable ()->Unit={
                                                Column(verticalArrangement=Arrangement.spacedBy(12.dp)){
                                                    val limit=native.progress?.takeIf{!native.busy&&confirmedRouteMatch(it)}?.mappedLimitKmh
                                                    V4Metric(limit?.let{"${it.toInt()} km/h"}?:"—","Mapped speed limit")
                                                    V4Metric(trips.history.firstOrNull()?.let{String.format(java.util.Locale.getDefault(),"%.1f km",it.estimatedMetres/1000)}?:"—","Last GPS trip")
                                                    V4DrivePlayer(media,Modifier.fillMaxWidth(),{page="Music"},inlineTrack=wide)
                                                }
                                            }
                                            if(wide)Row(Modifier.fillMaxSize(),verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(16.dp)){
                                                gauge(Modifier.weight(1f).fillMaxHeight())
                                                Box(Modifier.weight(1f)){details()}
                                            }else LazyColumn(Modifier.fillMaxSize(),horizontalAlignment=Alignment.CenterHorizontally){
                                                item{gauge(Modifier.size(minOf(maxWidth,220.dp)))}
                                                item{details()}
                                            }
                                        }
                                        LumaSpace.ROAD->RoadSpace(trips,roadMotion,!layoutEditingBlocked){page="VehicleAnalytics"}
                                        LumaSpace.VEHICLE->{
                                            val rpm=obd.value(0x0C,now.longValue)
                                            val coolant=obd.value(0x05,now.longValue)
                                            val voltage=obd.value(0x42,now.longValue)
                                            SpaceReadouts((rpm?.let{"${it.roundToInt()} rpm"}?:"—") to "Engine speed",
                                                listOf((coolant?.let{"${it.roundToInt()} °C"}?:"—") to "Coolant temperature",
                                                    (voltage?.let{String.format(java.util.Locale.getDefault(),"%.1f V",it)}?:"—") to "ECU voltage",
                                                    (if(obd.connected)"Connected" else "Not connected") to "OBD-II"),
                                                "Fresh, supported readings only.","Vehicle details"){page="Vehicle"}
                                        }
                                        LumaSpace.MUSIC->V4Music(media,allowNotifications,{
                                            val preferredPkg=launcherCatalog.preferredMusic()
                                            if(preferredPkg==null||!launcherCatalog.launch(preferredPkg)){page="Apps";localMessage="Choose a music app or connect your phone."}
                                        })
                                        LumaSpace.FINANCE->FinanceSpace(trips,!layoutEditingBlocked){page="VehicleAnalytics"}
                                    }
                                }
                            }
                            "Phone"->LazyColumn(Modifier.fillMaxSize()){item{PhoneLinkPanel(launcherCatalog,chooseHome,pendingDestination=phoneDestination,
                                reviewBlocked=sharedDestinationBlocked,onReviewDestination=::reviewSharedDestination,onDismissDestination={PhoneLink.claimDestination(it)})}}
                            "Vehicle"->V4Vehicle(onDiagnostics={page="VehicleDiagnostics"},onAnalytics={page="VehicleAnalytics"})
                            "VehicleAnalytics"->{val trips by vm.localTrips.collectAsStateWithLifecycle();val tripGps by vm.gps.diagnostics.collectAsStateWithLifecycle();val tripMotion by vm.tripMotionStatus.collectAsStateWithLifecycle();V4VehicleAnalytics(trips,vm::armLocalTrips,vm::clearLocalTrips,!layoutEditingBlocked&&tripGps.precisePermission,vm::enableLocalTripTrace,!layoutEditingBlocked,tripMotion,vm::calibrateTripMotion,vm::disableTripMotion){page="Vehicle"}}
                            "HomeEditor"->V4HomeEditor(homeOrder,homeScale,{next->homeOrder=next;prefs.edit().putString(homeKey+"_order",next.joinToString(",")).apply()},{next->homeScale=next;prefs.edit().putFloat(homeKey+"_scale",next).apply()},{page="Home"})
                            "VehicleDiagnostics"->V4Vehicle(onDiagnostics={},diagnostics=true)
                            "Canvas"->V4CanvasEditor(
                                if(canvasTarget==CanvasSurface.DRIVE)driveCanvasLayout else canvasLayout,
                                {next->if(!canvasEditBlocked){if(canvasTarget==CanvasSurface.DRIVE)driveCanvasLayout=next else canvasLayout=next
                                    saveCanvas(prefs,portrait,next,shellStyle,canvasTarget)}},
                                {page=canvasBack},onCancel={page=canvasBack},surface=canvasTarget,portrait=portrait,mediaLayout=driveMediaLayout,onMediaChange={next->if(!canvasEditBlocked){driveMediaLayout=next;saveDriveMedia(prefs,portrait,shellStyle,next)}},rightHandDrive=cockpit.mapFirst)
                            "Cockpit"->if(modernShell)Box(Modifier.fillMaxSize().testTag("v4-drive")){
                                val gpsStatus=when{locationEnabled==false->"Off";locationEnabled!=true->"Unknown";!locationAllowed->"Permission";!preciseLocationAllowed->"Approximate";valid!=null->"Fix";else->"Searching"}
                                val showTrip=driveCanvasLayout.isVisible(CanvasWidget.TRIP)
                                val costPerKm by produceState<Double?>(null,showTrip){
                                    value=if(showTrip)kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO){
                                        val intervals=completedFuelIntervals(VehicleLedgerStore(context).entries())
                                        val totalKm=intervals.sumOf{it.distanceKm}
                                        if(totalKm>0)intervals.sumOf{it.cost}/totalKm else null
                                    }else null
                                }
                                BoxWithConstraints(Modifier.fillMaxSize().testTag("drive-map-viewport")){
                                    val viewport=driveCanvasLayout.mapViewport.sanitized()
                                    val (mapW,mapH)=viewport.fit(maxWidth.value,maxHeight.value)
                                    sharedMap(Modifier.offset((maxWidth-mapW.dp)*viewport.horizontal,(maxHeight-mapH.dp)*viewport.vertical).size(mapW.dp,mapH.dp))
                                    // The map keeps its size when the dock hides, rather than
                                    // recreating the native renderer; widgets gain the freed space.
                                    val overlayPadding=if(fullScreen)8.dp else 64.dp
                                    val referenceHeight=(maxHeight-44.dp).coerceAtLeast(1.dp).value
                                    Box(Modifier.fillMaxSize()
                                        .windowInsetsPadding(WindowInsets.displayCutout.only(WindowInsetsSides.Horizontal+WindowInsetsSides.Top))
                                        .windowInsetsPadding(WindowInsets.navigationBars.only(WindowInsetsSides.Bottom))
                                        .padding(top=44.dp,bottom=overlayPadding)){
                                        CompositionLocalProvider(LocalV4Opacity provides driveCanvasLayout.glassOpacity){
                                        V4DriveOverlay(native,guidance,valid?.speedKmh,{page="Search"},vm::stopNative,{page="Saved"},driveCanvasLayout,!fullScreen,media,{page="Music"},externalActive=externalActive,
                                            rightHandDrive=cockpit.mapFirst,mediaLayout=driveMediaLayout,
                                            telemetry=DriveTelemetry(obd.value(0x0C,now.longValue),obd.value(0x05,now.longValue),
                                                instantFuelEconomy(obd.value(0x0D,now.longValue),obd.value(0x5E,now.longValue)),costPerKm),onRetry=vm::retryFailedRoute,referenceHeight=referenceHeight,
                                            unavailable=baseMaps.takeIf{it.availability!=GoogleMapAvailability.READY})
                                        }
                                    }
                                }
                                // Keep status icons on the map in both dock-visible and idle modes.
                                // The map itself never consumes this strip or display-cutout padding.
                                V4DriveStatusBar(HomeQuickState(btStatus,wifiActive,gpsStatus,dashboardInfo.weather),
                                    Modifier.align(Alignment.TopCenter)
                                        .windowInsetsPadding(WindowInsets.displayCutout.only(WindowInsetsSides.Horizontal+WindowInsetsSides.Top))
                                        .padding(horizontal=4.dp),overlay=true)
                            }else Column(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.surfaceContainer),verticalArrangement=Arrangement.spacedBy(2.dp)){
                                CockpitScreen(
                                config=cockpit,fix=valid,native=native,guidance=guidance,media=media,dashboard=dashboard,dashboardInfo=dashboardInfo,
                                canEdit=true,editEnabled=resizeCockpit,
                                onChange={next->saveCockpit(next)},
                                onCustomize={editCockpit=true},onFinishEdit={resizeCockpit=false},
                                onSearch={page="Search"},onMap={page="Map"},onMusic={page="Music"},onStop=vm::stopNative,
                                onPermission=allowNotifications,onLocation=allowLocation,
                                onPin={point->saving=Destination("Map pin","",point)},onPit={showPit=true},
                                original=original,onResume=vm::resumeAfterPit,recovery=if(externalActive)null else recovery,
                                onRecover={resumeGoogleRecovery()},onDiscard=vm::discardRecovery,
                                externalActive=externalActive,onVisualSetup={requestVisualSetup(SettingsSection.COCKPIT)},onControls={page="Control"},pinnedName=saved.firstOrNull{it.pinned}?.name,onPinned={saved.firstOrNull{it.pinned}?.let{target=it.destination()}},modifier=Modifier.weight(1f),sharedMap=sharedMap,
                                activeProviders=activeProviders,onSelectProvider=vm::preferExternal,
                                wifiActive=wifiActive,btConnected=btConnected,
                                onLaunchPlayer={
                                    val preferredPkg=launcherCatalog.preferredMusic()
                                    if(preferredPkg==null||!launcherCatalog.launch(preferredPkg)){
                                        localMessage="Set a preferred music player in Apps › Customize."
                                        page="Apps"
                                    }
                                },
                                homeDestination=homeDestination,workDestination=workDestination,onQuickDestination={d->target=d}
                                )
                            }
                            "Apps"->AppDrawer(launcherCatalog,true)
                            "Control"->ControlCentre(activity,valid,true,automotiveStatus,launcherCatalog,mapNightDim=mapNightDim,onMapNightDim=::saveMapNightDim)
                            "Music"->if(modernShell)V4Music(media,allowNotifications,{
                                val preferredPkg=launcherCatalog.preferredMusic()
                                if(preferredPkg==null||!launcherCatalog.launch(preferredPkg)){page="Apps";localMessage="Choose a music app or connect your phone."}
                            })else Box(Modifier.fillMaxSize()){
                                MusicPanel(media,cockpit.music,uiMotion.level>=2,false,allowNotifications,Modifier.fillMaxSize().testTag("full-music-panel"),onStyleSettings=if(fullScreen)null else { {requestVisualSetup(SettingsSection.MUSIC)} },dedicated=true,onLaunchPlayer={
                                    val preferredPkg=launcherCatalog.preferredMusic()
                                    if(preferredPkg==null||!launcherCatalog.launch(preferredPkg)){
                                        localMessage="Set a preferred music player in Apps › Customize."
                                        page="Apps"
                                    }
                                })
                            }
                            "Map"->if(modernShell)Box(Modifier.fillMaxSize()){
                                sharedMap(Modifier.fillMaxSize())
                                val showRecovery=recovery!=null&&native.route==null&&!native.busy&&!externalActive&&!fullScreen&&visibleReview==null
                                val recoveryPanel:@Composable (Modifier)->Unit={m->
                                    V4Glass(m){
                                        Row(Modifier.padding(12.dp),verticalAlignment=Alignment.CenterVertically){Text("Resume "+recovery?.name.orEmpty(),Modifier.weight(1f),maxLines=1,overflow=TextOverflow.Ellipsis);TextButton(onClick={resumeGoogleRecovery()},enabled=valid!=null){Text("Resume")};TextButton(onClick=vm::discardRecovery){Text("Discard")}}
                                    }
                                }
                                val overlayPadding=if(fullScreen)32.dp else 80.dp
                                Box(Modifier.fillMaxSize().windowInsetsPadding(WindowInsets.displayCutout.only(WindowInsetsSides.Horizontal)).padding(bottom=overlayPadding)){
                                    val review=visibleReview
                                    if(review!=null)DestinationReviewPanel(review,valid!=null,
                                        onStart={if(openGoogleGuidance(review,googleReviewId)){mapReview=null;googleReviewId=null}},
                                        onSave={if(googleReviewId==null)saving=review},onClose={mapReview=null;googleReviewId=null},
                                        modifier=Modifier.align(Alignment.TopStart).padding(start=8.dp,top=8.dp,end=64.dp).widthIn(max=420.dp).fillMaxWidth(),
                                        allowSave=googleReviewId==null,guidanceAvailable=baseMaps.guidanceAvailability==GoogleGuidanceAvailability.READY)
                                    else V4MapOverlay(native,guidance,valid?.speedKmh,{page="Search"},vm::stopNative,{page="Saved"},canvasLayout,!fullScreen,externalActive=externalActive,onRetry=vm::retryFailedRoute,
                                        unavailable=baseMaps.takeIf{it.availability!=GoogleMapAvailability.READY},
                                        unavailableExtra={if(showRecovery)recoveryPanel(Modifier.fillMaxWidth())})
                                }
                                if(showRecovery&&baseMaps.availability==GoogleMapAvailability.READY)recoveryPanel(Modifier.align(Alignment.Center).padding(16.dp))
                            }else Column(Modifier.fillMaxSize(),verticalArrangement=Arrangement.spacedBy(2.dp)){
                                if(recovery!=null&&native.route==null&&!native.busy&&!externalActive){
                                    Row(Modifier.fillMaxWidth().windowInsetsPadding(WindowInsets.displayCutout.only(WindowInsetsSides.Horizontal)),verticalAlignment=Alignment.CenterVertically){
                                        Text("Resume "+recovery?.name.orEmpty(),modifier=Modifier.weight(1f),maxLines=1,overflow=TextOverflow.Ellipsis)
                                        TextButton(onClick={resumeGoogleRecovery()},enabled=valid!=null){Text("Resume")}
                                        TextButton(onClick=vm::discardRecovery){Text("Discard")}
                                    }
                                }
                                if(native.route!=null||native.busy||native.error!=null||externalActive){
                                    Column(Modifier.fillMaxWidth().windowInsetsPadding(WindowInsets.displayCutout.only(WindowInsetsSides.Horizontal))){
                                        NavigationIsland(native,guidance,{page="Search"},vm::stopNative,{showPit=true},original,vm::resumeAfterPit,compact=true,externalActive=externalActive,activeProviders=activeProviders,onSelectProvider=vm::preferExternal)
                                    }
                                }
                                Box(Modifier.weight(1f).fillMaxWidth()){
                                    sharedMap(Modifier.fillMaxSize())
                                    val review=visibleReview
                                    if(review!=null){
                                        DestinationReviewPanel(review,valid!=null,onStart={if(openGoogleGuidance(review,googleReviewId)){mapReview=null;googleReviewId=null}},onSave={if(googleReviewId==null)saving=review},onClose={mapReview=null;googleReviewId=null},modifier=Modifier.align(Alignment.TopStart).padding(8.dp).widthIn(max=420.dp).fillMaxWidth(),allowSave=googleReviewId==null,guidanceAvailable=baseMaps.guidanceAvailability==GoogleGuidanceAvailability.READY)
                                    }else if(!fullScreen&&native.route==null&&!native.busy&&!externalActive&&native.error==null){
                                        Column(Modifier.align(Alignment.TopCenter)
                                            .windowInsetsPadding(WindowInsets.displayCutout.only(WindowInsetsSides.Horizontal))
                                            .padding(horizontal=12.dp,vertical=10.dp).widthIn(max=440.dp),
                                            horizontalAlignment=Alignment.CenterHorizontally,
                                            verticalArrangement=Arrangement.spacedBy(6.dp)){
                                            DestinationStrip(onSearch={page="Search"},title="Find destination")
                                            if(homeDestination!=null||workDestination!=null){
                                                Row(horizontalArrangement=Arrangement.spacedBy(8.dp)){
                                                    homeDestination?.let{d->FilledTonalButton(onClick={target=d}){Text("Home")}}
                                                    workDestination?.let{d->FilledTonalButton(onClick={target=d}){Text("Work")}}
                                                }
                                            }
                                        }
                                    }else if(!fullScreen&&!externalActive&&(native.busy||overlayMap&&native.route!=null)){
                                        FilledTonalButton(onClick={page="Search"},modifier=Modifier.align(Alignment.TopCenter).padding(top=6.dp)){Text("Find destination")}
                                    }
                                }
                                // Keep the journey row measured throughout map control reveals.
                                if(native.route!=null){
                                    Box(Modifier.fillMaxWidth()){
                                    Row(Modifier.fillMaxWidth().windowInsetsPadding(WindowInsets.displayCutout.only(WindowInsetsSides.Horizontal)),verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(6.dp)){
                                        if(native.route!=null)CompactJourney(native,Modifier.weight(1f).height(46.dp))
                                        if(!fullScreen&&!overlayMap)Button(onClick={page="Search"}){Text("Find destination")}
                                    }
                                    }
                                }
                             }
                            "Search"->LazyColumn(Modifier.fillMaxSize().padding(horizontal=if(modernShell)16.dp else 8.dp).testTag("destination-results"),
                                verticalArrangement=Arrangement.spacedBy(10.dp),contentPadding=PaddingValues(top=8.dp,bottom=84.dp)){
                                item{
                                    Row(Modifier.fillMaxWidth(),verticalAlignment=Alignment.CenterVertically){
                                        Text("Find destination",style=MaterialTheme.typography.headlineSmall,modifier=Modifier.weight(1f))
                                        TextButton(onClick={page="Saved"},modifier=Modifier.heightIn(min=48.dp)){Text("Saved places")}
                                    }
                                    if(query.isNotBlank())Row(Modifier.fillMaxWidth(),verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(8.dp)){
                                        Text(query,Modifier.weight(1f).testTag("shared-destination-query"),style=MaterialTheme.typography.bodyLarge)
                                        TextButton(onClick={query=""},modifier=Modifier.heightIn(min=48.dp)){Text("Clear")}
                                    }
                                    if(BuildConfig.OPEN_NAVIGATION_FIELD)LumaAction(if(openActive)"Return to open navigation" else "Open navigation (field test)",
                                        {openOpenNavigation(query)},Modifier.fillMaxWidth().heightIn(min=56.dp).testTag("open-navigation-field"),
                                        enabled=(openActive||!nativeActive&&!externalActive)&&!guidanceLaunchInFlight,primary=true)
                                    LumaAction(if(query.isBlank())"Search Google Places" else "Search shared destination",
                                        {openGoogleSearch(query)},Modifier.fillMaxWidth().heightIn(min=56.dp).testTag("destination-query"),
                                        enabled=baseMaps.googleKeyReady&&baseMaps.playServices&&!anyGuidance&&!guidanceLaunchInFlight,primary=!BuildConfig.OPEN_NAVIGATION_FIELD)
                                    if(!baseMaps.googleKeyReady||!baseMaps.playServices)Text(baseMaps.availability.message,style=MaterialTheme.typography.bodyMedium)
                                    if(baseMaps.guidanceAvailability!=GoogleGuidanceAvailability.READY)
                                        Text(baseMaps.guidanceAvailability.message,style=MaterialTheme.typography.bodySmall,color=MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                                item{
                                    Row(horizontalArrangement=Arrangement.spacedBy(8.dp)){
                                        listOf("AUTO" to "Worldwide","IN" to "India").forEach{(key,label)->
                                            FilterChip(searchRegion==key,{searchRegion=key;prefs.edit().putString("search_region_v2",key).apply()},{Text(label)})
                                        }
                                    }
                                }
                                item{
                                    FlowRow(horizontalArrangement=Arrangement.spacedBy(8.dp)){
                                        homeDestination?.let{d->FilledTonalButton(onClick={target=d},modifier=Modifier.heightIn(min=48.dp)){Text("Home")}}
                                        workDestination?.let{d->FilledTonalButton(onClick={target=d},modifier=Modifier.heightIn(min=48.dp)){Text("Work")}}
                                        QUICK_POIS.forEach{poi->FilledTonalButton(onClick={openGoogleSearch(poi.query)},enabled=baseMaps.googleKeyReady&&baseMaps.playServices&&!anyGuidance,modifier=Modifier.heightIn(min=48.dp)){Text(poi.label)}}
                                    }
                                }
                                if(recents.isNotEmpty()){
                                    item{
                                        Row(Modifier.fillMaxWidth(),verticalAlignment=Alignment.CenterVertically){
                                            Text("Previous destinations",Modifier.weight(1f),style=MaterialTheme.typography.titleMedium)
                                            TextButton(onClick=vm::clearRecents,modifier=Modifier.heightIn(min=48.dp)){Text("Clear")}
                                        }
                                    }
                                    items(recents,key={d->"recent:" + d.point.lat + "," + d.point.lon}){d->
                                        Row(Modifier.fillMaxWidth().clickable{target=d}.heightIn(min=56.dp).padding(vertical=6.dp),verticalAlignment=Alignment.CenterVertically){
                                            Column(Modifier.weight(1f)){
                                                Text(d.name,style=MaterialTheme.typography.titleMedium,maxLines=1,overflow=TextOverflow.Ellipsis)
                                                if(d.address.isNotBlank())Text(d.address,style=MaterialTheme.typography.bodySmall,maxLines=1,overflow=TextOverflow.Ellipsis)
                                            }
                                            TextButton(onClick={target=d},modifier=Modifier.heightIn(min=48.dp)){Text("Review")}
                                        }
                                        HorizontalDivider()
                                    }
                                }
                            }
                            "Saved"->LazyColumn(verticalArrangement=Arrangement.spacedBy(12.dp)){
                                item{Text("Saved places",style=MaterialTheme.typography.headlineMedium)}
                                item{BackupActions(onExport={exportBackup.launch("LumaOS-saved-places.json")},onImport={importBackup.launch(arrayOf("application/json","text/plain","application/octet-stream"))})}
                                item{Button(onClick={valid?.let{saving=Destination("Current location","GPS coordinates",it.point)}},enabled=valid!=null){Text("Save current location")}}
                                item{
                                    OutlinedTextField(
                                        savedQuery,{savedQuery=it},Modifier.fillMaxWidth(),label={Text("Search saved places")},singleLine=true,
                                        trailingIcon=if(savedQuery.isNotEmpty()){{IconButton(onClick={savedQuery=""},modifier=Modifier.size(48.dp)){Text("×",style=MaterialTheme.typography.titleLarge)}}}else null
                                    )
                                }
                                item{FlowRow(horizontalArrangement=Arrangement.spacedBy(6.dp)){(listOf("All")+saved.map{it.category}.distinct().sorted()).forEach{category->FilterChip(selected=savedCategory==category,onClick={savedCategory=category},label={Text(category)})}}}
                                if(saved.isEmpty())item{Text("No saved places. Search for a destination or save a GPS fix.")}
                                items(saved.filter{(savedCategory=="All"||it.category==savedCategory)&&(it.name+" "+it.address).contains(savedQuery,ignoreCase=true)},key={it.id}){p->
                                    Card(Modifier.fillMaxWidth().animateContentSize(LumaMotion.spatial())){
                                        Column(Modifier.padding(16.dp)){Text(p.name,style=MaterialTheme.typography.titleLarge);Text(p.category+" · "+p.address);Text("${p.lat}, ${p.lon}",style=MaterialTheme.typography.bodySmall)
                                            FlowRow(horizontalArrangement=Arrangement.spacedBy(6.dp)){Button(onClick={target=p.destination()}){Text("Navigate")};TextButton(onClick={editing=p}){Text("Edit")};TextButton(onClick={vm.pin(p)}){Text(if(p.pinned)"Unpin" else "Pin")};TextButton(onClick={deleting=p}){Text("Delete")}}
                                        }
                                    }
                                }
                            }
                            else->key(settingsSectionName){val settingsWide=androidx.compose.ui.platform.LocalConfiguration.current.screenWidthDp>=600;LazyColumn(Modifier.fillMaxSize().padding(horizontal=if(modernShell)16.dp else 0.dp).testTag("settings-list"),verticalArrangement=Arrangement.spacedBy(8.dp)){
                                item{Row(Modifier.fillMaxWidth(),verticalAlignment=Alignment.CenterVertically){
                                    if(settingsSection!=null)TextButton(onClick={settingsSectionName=""}){Text("‹ Back")}
                                    Text(settingsSection?.title?:"Settings",style=MaterialTheme.typography.headlineMedium,modifier=Modifier.weight(1f))
                                }}
                                when(settingsSection){
                                    null->{
                                        // Preserve exact setting identities and scroll semantics. Wide Expressive is a
                                        // command grid, Glass is a grouped optical list, VFD is a receiver menu.
                                        if(modernShell&&settingsWide&&shellStyle==ShellStyle.RETRO){
                                            item(key="receiver-directory"){
                                                Row(Modifier.fillMaxWidth().testTag("settings-receiver-directory"),horizontalArrangement=Arrangement.spacedBy(16.dp)){
                                                    SettingsDirectoryGroup("DRIVING",listOf(SettingsSection.COCKPIT,SettingsSection.NAVIGATION,SettingsSection.MUSIC,SettingsSection.APPEARANCE),Modifier.weight(1f)){settingsSectionName=it.name}
                                                    SettingsDirectoryGroup("SYSTEM",listOf(SettingsSection.CONNECTIVITY,SettingsSection.PERFORMANCE,SettingsSection.PERMISSIONS,SettingsSection.UPDATE,SettingsSection.ADVANCED),Modifier.weight(1f)){settingsSectionName=it.name}
                                                }
                                            }
                                        }else if(modernShell&&settingsWide&&shellStyle==ShellStyle.GLASS){
                                            item(key="optical-directory"){
                                                LumaSurface(Modifier.fillMaxWidth().testTag("settings-optical-directory"),useOptics=false){
                                                    Row(Modifier.fillMaxWidth().padding(8.dp),horizontalArrangement=Arrangement.spacedBy(16.dp)){
                                                        Column(Modifier.weight(1f)){
                                                            SettingsDirectoryGroup("Driving",listOf(SettingsSection.COCKPIT,SettingsSection.NAVIGATION,SettingsSection.MUSIC)){settingsSectionName=it.name}
                                                            SettingsDirectoryGroup("Personalise",listOf(SettingsSection.APPEARANCE,SettingsSection.PERFORMANCE)){settingsSectionName=it.name}
                                                        }
                                                        SettingsDirectoryGroup("System",listOf(SettingsSection.CONNECTIVITY,SettingsSection.PERMISSIONS,SettingsSection.UPDATE,SettingsSection.ADVANCED),Modifier.weight(1f)){settingsSectionName=it.name}
                                                    }
                                                }
                                            }
                                        }else if(modernShell&&shellStyle==ShellStyle.GLASS){
                                            val groups=listOf("Driving" to listOf(SettingsSection.COCKPIT,SettingsSection.NAVIGATION,SettingsSection.MUSIC),
                                                "Personalise" to listOf(SettingsSection.APPEARANCE,SettingsSection.PERFORMANCE),
                                                "System" to listOf(SettingsSection.CONNECTIVITY,SettingsSection.PERMISSIONS,SettingsSection.UPDATE,SettingsSection.ADVANCED))
                                            groups.forEach{(label,sections)->
                                                item(key="settings-group-$label"){Text(label,style=MaterialTheme.typography.labelLarge,color=MaterialTheme.colorScheme.primary,modifier=Modifier.padding(top=8.dp,start=8.dp))}
                                                items(sections,key={it.name}){section->SettingsSectionTile(section){settingsSectionName=section.name}}
                                            }
                                        }else if(modernShell&&shellStyle==ShellStyle.EXPRESSIVE&&settingsWide){
                                            item(key=SettingsSection.APPEARANCE.name){SettingsSectionTile(SettingsSection.APPEARANCE){settingsSectionName=SettingsSection.APPEARANCE.name}}
                                            items(SettingsSection.entries.filter{it!=SettingsSection.APPEARANCE}.chunked(2),key={it.first().name}){pair->
                                                Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.spacedBy(8.dp)){
                                                    pair.forEach{section->SettingsSectionTile(section,Modifier.weight(1f)){settingsSectionName=section.name}}
                                                    if(pair.size==1)Spacer(Modifier.weight(1f))
                                                }
                                            }
                                        }else items(SettingsSection.entries,key={it.name}){section->SettingsSectionTile(section){settingsSectionName=section.name}}
                                        item{
                                            val gpsDiag by vm.gps.diagnostics.collectAsStateWithLifecycle()
                                            SignatureSurface(Modifier.fillMaxWidth().testTag("quick-vehicle-setup")){
                                                Column(Modifier.padding(14.dp),verticalArrangement=Arrangement.spacedBy(8.dp)){
                                                    Text("Vehicle & setup overview",style=MaterialTheme.typography.titleMedium)
                                                    Text("${shellStyle.label} · ${ambientPaletteName(palette)} · ${if(cockpit.mapFirst)"RHD" else "LHD"}",style=MaterialTheme.typography.bodySmall)
                                                    FlowRow(horizontalArrangement=Arrangement.spacedBy(6.dp),verticalArrangement=Arrangement.spacedBy(6.dp)){
                                                        AssistChip(onClick={settingsSectionName=SettingsSection.APPEARANCE.name},label={Text("Theme")})
                                                        AssistChip(onClick={settingsSectionName=SettingsSection.COCKPIT.name},label={Text(if(cockpit.mapFirst)"RHD" else "LHD")})
                                                        AssistChip(onClick=allowLocation,label={Text(if(gpsDiag.precisePermission)"Location ready" else "Allow location")})
                                                        AssistChip(onClick=allowNotifications,label={Text(if(connected)"Nav access on" else "Enable nav access")})
                                                    }
                                                }
                                            }
                                        }
                                    }
                                    SettingsSection.APPEARANCE->{
                                        item{
                                            Text("Design language",style=MaterialTheme.typography.titleLarge)
                                            ShellStylePicker(shellStyle){style->shellStyle=style;prefs.edit().putString("shell_style",style.name).putBoolean("v4_design_selected",true).apply()}
                                        }
                                        item{Text("Display mode",style=MaterialTheme.typography.titleLarge);FlowRow(horizontalArrangement=Arrangement.spacedBy(8.dp)){ThemeMode.entries.forEach{mode->LumaChoice(mode.label,themeMode==mode,{themeMode=mode;prefs.edit().putString("theme_mode",mode.name).apply()},enabled=canStyle)}}}
                                        item{Text("Ambient colours",style=MaterialTheme.typography.titleLarge)
                                            AmbientColorPicker(palette,canStyle){next->palette=next;prefs.edit().putInt("palette",next).apply()}
                                        }
                                    }
                                    SettingsSection.COCKPIT->{
                                        item{Row(Modifier.fillMaxWidth(),verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(12.dp)){
                                            Column(Modifier.weight(1f)){Text("Auto full screen",style=MaterialTheme.typography.titleMedium);Text("Hide the dock after 10 seconds. Touch or press Back to reveal; Drive media and essential instruments stay available.",style=MaterialTheme.typography.bodySmall)}
                                            Switch(autoImmersive,{autoImmersive=it;prefs.edit().putBoolean("auto_immersive",it).apply()})
                                        }}
                                        item{Column(verticalArrangement=Arrangement.spacedBy(4.dp)){
                                            Text("Driver side ergonomics",style=MaterialTheme.typography.titleMedium)
                                            FlowRow(horizontalArrangement=Arrangement.spacedBy(6.dp)){
                                                LumaChoice("Right-hand drive (RHD)",cockpit.mapFirst,{saveCockpit(cockpit.copy(mapFirst=true))})
                                                LumaChoice("Left-hand drive (LHD)",!cockpit.mapFirst,{saveCockpit(cockpit.copy(mapFirst=false))})
                                            }
                                            Text("Places speed, guidance, and media controls on the side nearest the driver in Signature split.",style=MaterialTheme.typography.bodySmall)
                                        }}
                                        item{Column(verticalArrangement=Arrangement.spacedBy(4.dp)){
                                            Text("Night map dimming",style=MaterialTheme.typography.titleMedium)
                                            FlowRow(horizontalArrangement=Arrangement.spacedBy(6.dp)){
                                                MAP_NIGHT_DIM_PRESETS.forEach{pct->
                                                    LumaChoice(if(pct==0)"Off" else "$pct%",mapNightDim==pct,{saveMapNightDim(pct)})
                                                }
                                            }
                                            Text("Reduces glare from dark-mode map tiles on night highways while keeping markers and controls bright.",style=MaterialTheme.typography.bodySmall)
                                        }}

                                        if(modernShell)item{LumaAction("Open Luma Spaces",{page="Spaces"},Modifier.fillMaxWidth())}
                                         if(modernShell)item{LumaAction("Customize Home layout",{editHome()},Modifier.fillMaxWidth(),primary=true)}
                                        if(modernShell)item{
                                            LumaAction("Customize Navigation layout",{editCanvas(CanvasSurface.MAP)},Modifier.fillMaxWidth(),primary=true)
                                            LumaAction("Customize Drive layout",{editCanvas(CanvasSurface.DRIVE)},Modifier.fillMaxWidth())
                                        }
                                        if(!modernShell)item{Text("Cockpit design",style=MaterialTheme.typography.titleLarge)}
                                        // Keep each selectable family in its own lazy item. Large nested
                                        // columns made off-screen options expensive and awkward to scroll.
                                        if(!modernShell)items(VisualFamily.entries,key={"cockpit-family-"+it.name}){family->
                                            VisualFamilyTile(family,cockpit.family==family,canStyle){
                                                if(canStyle){resizeCockpit=false;saveCockpit(cockpit.copy(family=family,layout=CockpitLayout.SPLIT))}
                                            }
                                        }
                                        item{DashboardSettingsPanel(dashboard,true,::saveDashboard)}
                                        if(!modernShell)item{OutlinedButton(onClick={editCockpit=true}){Text("Customize cockpit and music")}}
                                    }
                                    SettingsSection.NAVIGATION->{
                                        if(BuildConfig.GOOGLE_NAVIGATION_PREVIEW)item{
                                            Text("Google Navigation + Places SDK preview",style=MaterialTheme.typography.titleMedium)
                                            Text(if(BuildConfig.MAPS_CONFIGURED)"Google key injected; service authorization still needs verification." else "Google API key not injected in this build.",style=MaterialTheme.typography.bodySmall)
                                            Button(onClick={launchGoogleGuidance(Intent(activity,GoogleNavPreviewActivity::class.java).putExtra("right_hand_drive",cockpit.mapFirst))},enabled=!anyGuidance&&!guidanceLaunchInFlight){Text("Open Google SDK preview")}
                                        }
                                        item{MapProviderSettings(baseMaps,native.route?.source)}
                                        item{GpsDiagnosticsPanel(vm.gps,allowLocation)}
                                        item{Text("Routes, voice guidance and rerouting are managed by Google Navigation SDK when authorized. No alternate online or offline router is used.",style=MaterialTheme.typography.bodyMedium)}
                                    }
                                    SettingsSection.MUSIC->{
                                        
                                        if(!modernShell)item{MusicStylePicker(cockpit.music){style->saveCockpit(cockpit.copy(music=style))}}
                                        item{OutlinedButton(onClick={page="Music"}){Text("Open music player")}}
                                    }
                                    SettingsSection.CONNECTIVITY->{
                                        item{PhoneLinkPanel(launcherCatalog,chooseHome)}
                                        item{OutlinedButton(onClick={page="Control"}){Text("Open control centre")}}
                                    }
                                    SettingsSection.PERFORMANCE->{
                                        item{Text("LumaOS ${edition.label}",style=MaterialTheme.typography.titleMedium)}
                                        if(edition==BuildEdition.LITE)item{Text("Lite: optional motion disabled; shared navigation, media and OBD remain available.",style=MaterialTheme.typography.bodySmall)}
                                        else item{PerformanceControls(performanceMode,device,motionBudget){mode->performanceMode=mode;prefs.edit().putString("performance",mode.name).apply()}}
                                        item{Text("Google map imagery remains unmodified. Water Drop optics apply to eligible launcher surfaces and artwork.",style=MaterialTheme.typography.bodySmall)}
                                        item{LumaToggle("Animated startup",startupEnabled&&edition!=BuildEdition.LITE,{startupEnabled=it;prefs.edit().putBoolean("startup_animation",it).apply()},Modifier.fillMaxWidth(),enabled=edition!=BuildEdition.LITE)}
                                    }
                                    SettingsSection.PERMISSIONS->{
                                        item{
                                            val gpsDiag by vm.gps.diagnostics.collectAsStateWithLifecycle()
                                            SignatureSurface(Modifier.fillMaxWidth()){
                                                Column(Modifier.padding(14.dp),verticalArrangement=Arrangement.spacedBy(4.dp)){
                                                    Text("Current access",style=MaterialTheme.typography.titleMedium)
                                                    Text("Location: ${if(gpsDiag.precisePermission)"Precise access granted" else "Permission required"}",style=MaterialTheme.typography.bodySmall)
                                                    Text("Notification access (external nav & media): ${if(connected)"Connected" else "Not enabled"}",style=MaterialTheme.typography.bodySmall)
                                                }
                                            }
                                        }
                                        if(android.os.Build.VERSION.SDK_INT>=33)item{TextButton(onClick={notificationPermission.launch(Manifest.permission.POST_NOTIFICATIONS)}){Text("Allow navigation notification")}}
                                        item{Button(onClick=allowLocation){Text("Location access")}}
                                        item{Button(onClick=allowNotifications){Text("Notification access")}}
                                        item{Button(onClick=chooseHome,enabled=!BuildConfig.DEBUG){Text("Choose default launcher")}}
                                        item{OutlinedButton(onClick={context.startActivity(Intent(Settings.ACTION_HOME_SETTINGS))}){Text("Switch to another launcher")}}
                                    }
                                    SettingsSection.UPDATE->{
                                        item{Row(Modifier.fillMaxWidth(),verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(12.dp)){
                                            Column(Modifier.weight(1f)){Text("Automatically download updates",style=MaterialTheme.typography.titleMedium);Text("Check on launch and download using Wi-Fi or mobile data, including while the display is off.",style=MaterialTheme.typography.bodySmall)}
                                            Switch(autoDownload,{autoDownload=it;prefs.edit().putBoolean("auto_update_download",it).apply()})
                                        }}
                                        item{UpdatePanel(controller=ota,navigating=anyGuidance)}
                                    }
                                    SettingsSection.ADVANCED->{
                                        item{Row(Modifier.fillMaxWidth(),verticalAlignment=Alignment.CenterVertically){Column(Modifier.weight(1f)){Text("Legacy compatibility interface");Text("Temporary fallback while the new dashboard is field tested.",style=MaterialTheme.typography.bodySmall)};Switch(!modernShell,{legacyMode->modernShell=!legacyMode;prefs.edit().putBoolean("legacy_shell",legacyMode).apply();page="Home"})}}
                                        item{
                                            val clipboardService=remember(context){context.getSystemService(android.content.ClipboardManager::class.java)}
                                            val gpsDiag by vm.gps.diagnostics.collectAsStateWithLifecycle()
                                            val metrics=context.resources.displayMetrics
                                            val report=formatDiagnosticsReport(
                                                DiagnosticsInput(
                                                    versionName=BuildConfig.VERSION_NAME,
                                                    versionCode=BuildConfig.VERSION_CODE,
                                                    androidRelease=android.os.Build.VERSION.RELEASE.orEmpty(),
                                                    sdkInt=android.os.Build.VERSION.SDK_INT,
                                                    abi=android.os.Build.SUPPORTED_ABIS.firstOrNull().orEmpty(),
                                                    cpuCores=Runtime.getRuntime().availableProcessors(),
                                                    totalRamMb=device.memoryMb,
                                                    lowRam=device.lowRam,
                                                    memoryPressure=device.memoryPressure,
                                                    screenPx="${metrics.widthPixels}x${metrics.heightPixels}",
                                                    densityDpi=metrics.densityDpi,
                                                    refreshRatesHz=device.refreshRates,
                                                    currentRefreshHz=device.currentRefreshHz,
                                                    thermalStatus=device.reportedThermal,
                                                    powerSave=device.powerSave,
                                                    gpsPermission=gpsDiag.precisePermission,
                                                    gpsListeners=gpsDiag.registered,
                                                    notificationAccess=connected,
                                                    themeMode=themeMode.label,
                                                    paletteName=palettes[palette].name,
                                                    cockpitFamily=cockpit.family.label,
                                                    musicStyle=cockpit.music.label,
                                                    motionLevel=motionBudget.level,
                                                    motionRefreshHz=motionBudget.refreshHz,
                                                    automotiveOs=automotiveStatus.automotiveOs
                                                )
                                            )
                                            SignatureSurface(Modifier.fillMaxWidth()){
                                                Column(Modifier.padding(14.dp),verticalArrangement=Arrangement.spacedBy(8.dp)){
                                                    Text("Device & runtime summary",style=MaterialTheme.typography.titleMedium)
                                                    Text(report,style=MaterialTheme.typography.bodySmall)
                                                    OutlinedButton(onClick={
                                                        clipboardService?.setPrimaryClip(android.content.ClipData.newPlainText("LumaOS diagnostics",report))
                                                        localMessage="Diagnostics copied (no GPS coordinates or device IDs)."
                                                    }){Text("Copy summary")}
                                                }
                                            }
                                        }
                                        item{
                                            var events by remember{mutableStateOf(EventLog.snapshot())}
                                            val clipboardService=remember(context){context.getSystemService(android.content.ClipboardManager::class.java)}
                                            val formatted=EventLog.format(events)
                                            SignatureSurface(Modifier.fillMaxWidth().testTag("diagnostic-event-log")){
                                                Column(Modifier.padding(14.dp),verticalArrangement=Arrangement.spacedBy(8.dp)){
                                                    Text("Recent diagnostic events",style=MaterialTheme.typography.titleMedium)
                                                    Text("Local in-memory log for head-unit troubleshooting (no GPS coordinates, destinations, track titles, or notification bodies).",style=MaterialTheme.typography.bodySmall)
                                                    Text(formatted,style=MaterialTheme.typography.labelSmall,maxLines=14,overflow=TextOverflow.Ellipsis)
                                                    FlowRow(horizontalArrangement=Arrangement.spacedBy(8.dp)){
                                                        OutlinedButton(onClick={events=EventLog.snapshot()}){Text("Refresh")}
                                                        OutlinedButton(onClick={
                                                            clipboardService?.setPrimaryClip(android.content.ClipData.newPlainText("LumaOS events",formatted))
                                                            localMessage="Recent diagnostic events copied."
                                                        },enabled=events.isNotEmpty()){Text("Copy events")}
                                                        TextButton(onClick={EventLog.clear();events=emptyList()},enabled=events.isNotEmpty()){Text("Clear")}
                                                    }
                                                }
                                            }
                                        }
                                        item{BenchmarkPanel(activity,true)}
                                        item{EnergyPanel(true)}
                                        item{Text("LumaOS ${BuildConfig.VERSION_NAME} · GPL-3.0. Source: github.com/2022Brave/LumaOS. Original StradaOS project credited in repository.")}
                                    }
                                }
                            }}
                        }}
                        }
                    }
                }
                // One stable page slot; dock changes do not move AndroidView or stale theme providers.
                val side=!modernShell&&wide&&cockpit.dock!=DockSide.BOTTOM&&page!="Home"&&page!="Phone"
                val layoutDirection=androidx.compose.ui.platform.LocalLayoutDirection.current
                val dockInsets=WindowInsets.navigationBars.union(WindowInsets.displayCutout)
                val dockSafeWidth=maxWidth-with(LocalDensity.current){(dockInsets.getLeft(this,layoutDirection)+dockInsets.getRight(this,layoutDirection)).toDp()}
                val dockHeight=(9+50*launcherDockRows(dockSafeWidth.value,pages.size).size).dp
                // Animate the dock smoothly only when it overlays a full-bleed canvas or on motion-enabled tiers.
                val easing=CubicBezierEasing(.22f,1f,.36f,1f)
                val duration=if(motionBudget.level>0&&edition!=BuildEdition.LITE&&!accessibleTouch&&!movingForInteraction&&!anyGuidance) {
                    when(shellStyle){ShellStyle.RETRO->100;ShellStyle.EXPRESSIVE->180;ShellStyle.GLASS->240}
                } else 0
                val dockReserve=if(fullScreen||overlayMap||searchKeyboard||modernShell&&page in setOf("Home","Map","Cockpit","Canvas","HomeEditor"))0.dp else if(modernShell)68.dp else if(side)68.dp else dockHeight
                val selectPage:(String)->Unit={p->immersive=false;revealEpoch++;if(p=="Settings"&&page=="Settings")settingsSectionName="";page=p}
                // Reserve visible bars once for both the dock and page. Descendants inherit
                // consumed insets. Keep the immersive map stable during transient swipes.
                val chromeInsets=(if(hideSystemBars)Modifier else Modifier
                    .windowInsetsPadding(WindowInsets.systemBars.only(WindowInsetsSides.Vertical))
                    .windowInsetsPadding(WindowInsets.navigationBars.only(WindowInsetsSides.Horizontal)))
                    .then(if(openActive)Modifier.windowInsetsPadding(WindowInsets.displayCutout.only(WindowInsetsSides.Vertical)) else Modifier)
                Box(Modifier.fillMaxSize().then(chromeInsets).testTag(if(fullScreen)"immersive-active" else "immersive-controls")){
                    val cutout=WindowInsets.displayCutout.asPaddingValues()
                    val direction=androidx.compose.ui.platform.LocalLayoutDirection.current
                    val startCutout=cutout.calculateStartPadding(direction)
                    val endCutout=cutout.calculateEndPadding(direction)
                    val showPersistentGuidance=!openActive&&!modernShell&&(nativeActive||externalActive)&&page !in setOf("Home","Cockpit","Map","Search")
                    val showV4Header=!openActive&&modernShell&&!fullScreen&&!searchKeyboard&&page !in setOf("Home","Map","Cockpit","Music","Canvas","HomeEditor","Spaces")
                    content(Modifier.fillMaxSize().padding(
                        top=if(openActive)openGuidanceBandHeight(LocalDensity.current.fontScale) else if(showPersistentGuidance)92.dp else if(showV4Header)48.dp else 0.dp,
                        start=if(side&&cockpit.dock==DockSide.LEFT)dockReserve+if(dockReserve>0.dp)startCutout else 0.dp else 0.dp,
                        end=if(side&&cockpit.dock==DockSide.RIGHT)dockReserve+if(dockReserve>0.dp)endCutout else 0.dp else 0.dp,
                        bottom=if(side)0.dp else dockReserve
                    ).consumeWindowInsets(PaddingValues(
                        start=if(side&&cockpit.dock==DockSide.LEFT&&dockReserve>0.dp)startCutout else 0.dp,
                        end=if(side&&cockpit.dock==DockSide.RIGHT&&dockReserve>0.dp)endCutout else 0.dp
                    )))
                    if(showV4Header)Box(Modifier.align(Alignment.TopCenter).fillMaxWidth().windowInsetsPadding(WindowInsets.displayCutout.only(WindowInsetsSides.Horizontal))){
                        V4Header("LumaOS",onSettings={selectPage("Settings")},phone=phoneLink.connected)
                    }
                    if(openActive)OpenGuidanceBand(openGuidance,now.longValue,{openOpenNavigation()},
                        Modifier.align(Alignment.TopCenter).windowInsetsPadding(WindowInsets.displayCutout.only(WindowInsetsSides.Horizontal)))
                    // Reserve a stable band so the capsule never intercepts page controls.
                    if(showPersistentGuidance){
                        PersistentGuidanceCapsule(
                            native=native,guidance=guidance,externalActive=externalActive,
                            onOpenMap={immersive=false;revealEpoch++;page="Map"},
                            activeProviders=activeProviders,
                            onSelectProvider=vm::preferExternal,
                            modifier=Modifier.align(Alignment.TopCenter)
                                .windowInsetsPadding(WindowInsets.systemBarsIgnoringVisibility.only(WindowInsetsSides.Top))
                                .windowInsetsPadding(WindowInsets.displayCutout.only(WindowInsetsSides.Horizontal))
                                .padding(horizontal=8.dp,vertical=6.dp)
                                .widthIn(max=720.dp)
                                .fillMaxWidth(if(wide).85f else .96f)
                        )
                    }
                    if(side){
                        val left=cockpit.dock==DockSide.LEFT
                        AnimatedVisibility(visible=!fullScreen&&!searchKeyboard,modifier=Modifier.align(if(left)Alignment.CenterStart else Alignment.CenterEnd),
                            enter=slideInHorizontally(tween(duration,easing=easing)){if(left)-it else it}+fadeIn(tween(duration)),
                            exit=slideOutHorizontally(tween(duration,easing=easing)){if(left)-it else it}+fadeOut(tween(duration))){
                            Box(Modifier.background(MaterialTheme.colorScheme.surfaceContainerLowest).windowInsetsPadding(WindowInsets.displayCutout.only(if(left)WindowInsetsSides.Start else WindowInsetsSides.End))){PremiumDock(pages,page,true,selectPage,edgeStart=left)}
                        }
                    }else{
                        AnimatedVisibility(visible=!fullScreen&&!searchKeyboard&&(!modernShell||page !in setOf("Home","Canvas","HomeEditor")),modifier=Modifier.align(Alignment.BottomCenter),
                            enter=slideInVertically(tween(duration,easing=easing)){it}+fadeIn(tween(duration)),
                            exit=slideOutVertically(tween(duration,easing=easing)){it}+fadeOut(tween(duration))){
                            if(modernShell)V4Dock(page,selectPage,Modifier.windowInsetsPadding(WindowInsets.displayCutout.only(WindowInsetsSides.Horizontal)).windowInsetsPadding(WindowInsets.navigationBars.only(WindowInsetsSides.Bottom)).padding(bottom=if(page=="Map"||page=="Cockpit")4.dp else 0.dp),destinationWaiting=phoneDestination!=null)
                            else Box(Modifier.fillMaxWidth().background(MaterialTheme.colorScheme.surfaceContainerLowest).windowInsetsPadding(WindowInsets.displayCutout.only(WindowInsetsSides.Horizontal))){PremiumDock(pages,page,false,selectPage)}
                        }
                    }
                }
            }
        }
        if(showHomeWeather&&page=="Home"){
            AlertDialog(onDismissRequest={showHomeWeather=false},
                title={Text("Weather")},text={Column(verticalArrangement=Arrangement.spacedBy(8.dp)){
                    Text(dashboardInfo.weather?: "Online weather is off.",style=MaterialTheme.typography.titleMedium)
                    Text("Optional live weather uses rounded location and Open-Meteo while LumaOS is visible. Estimates are not vehicle sensor readings.",style=MaterialTheme.typography.bodySmall)
                    if(dashboard.weather&&!locationPermitted())TextButton(onClick=allowLocation){Text("Allow location")}
                    else if(dashboard.weather&&locationEnabled==false)TextButton(onClick={openQuickSettings(Settings.ACTION_LOCATION_SOURCE_SETTINGS)}){Text("Enable device location")}
                }},
                confirmButton={TextButton(onClick={saveDashboard(dashboard.copy(weather=!dashboard.weather))}){Text(if(dashboard.weather)"Turn off" else "Enable weather")}},
                dismissButton={TextButton(onClick={showHomeWeather=false}){Text("Close")}})
        }
        pendingCanvas?.let{surface->AlertDialog(onDismissRequest={pendingCanvas=null},
            title={Text("Confirm parked vehicle")},
            text={Text("Only edit the ${surface.label.lowercase()} layout while safely parked. Detected motion or active guidance cancels unsaved changes.")},
            confirmButton={TextButton(onClick={pendingCanvas=null;openCanvas(surface,knownParked)},enabled=!canvasMotionBlocked){Text("I am parked")}},
            dismissButton={TextButton(onClick={pendingCanvas=null}){Text("Cancel")}})
        }
        target?.let{d->AlertDialog(onDismissRequest={target=null},title={Text(d.name)},text={Column{
            Text("Google destination")
            if(reviewAllowed)TextButton(onClick={googleReviewId=null;mapReview=d;target=null;page="Map";immersive=false;revealEpoch++},modifier=Modifier.heightIn(min=48.dp).testTag("review-destination")){Text("Show on map")}
            TextButton(onClick={target=null;saving=d},modifier=Modifier.heightIn(min=48.dp)){Text("Save destination")}
            TextButton(onClick={if(openGoogleGuidance(d))target=null},modifier=Modifier.heightIn(min=48.dp),enabled=!anyGuidance&&baseMaps.guidanceAvailability==GoogleGuidanceAvailability.READY){Text("Start Google guidance")}
            if(baseMaps.guidanceAvailability!=GoogleGuidanceAvailability.READY)Text(baseMaps.guidanceAvailability.message,style=MaterialTheme.typography.bodySmall)
            if(anyGuidance)Text("End other active guidance first.",style=MaterialTheme.typography.bodySmall)
        }},confirmButton={TextButton(onClick={target=null}){Text("Close")}})}
        if(editCockpit)CockpitEditor(cockpit,::saveCockpit,{preset->
            saveCockpit(if(preset==CockpitPreset.PERSONAL&&cockpitStore.hasPersonal())cockpitStore.load("personal_")else presetConfig(preset,cockpit))
        },{cockpitStore.save(cockpit,"personal_")},{editCockpit=false;resizeCockpit=true;saveCockpit(cockpit.copy(layout=CockpitLayout.SPLIT));page="Cockpit"},{editCockpit=false;resizeCockpit=false},canResize=true)
        LaunchedEffect(externalActive,openActive){if(externalActive||openActive)showPit=false}
        if(!externalActive&&!openActive)preview?.let{RouteChoicesDialog(it,vm::dismissPreview,vm::chooseRoute)}
        if(showPit&&!externalActive&&!openActive)PitDialog(pit,vm::searchPit,{d->showPit=false;vm.previewPit(d)},{showPit=false;vm.dismissPit()})
        saving?.let{d->PlaceDialog(d.name,"Personal",{saving=null}){n,c->vm.save(d,n,c);saving=null}}
        editing?.let{p->PlaceDialog(p.name,p.category,{editing=null}){n,c->vm.rename(p,n,c);editing=null}}
        deleting?.let{p->AlertDialog(onDismissRequest={deleting=null},title={Text("Remove ${p.name}?")},confirmButton={TextButton(onClick={vm.delete(p);deleting=null}){Text("Remove")}},dismissButton={TextButton(onClick={deleting=null}){Text("Cancel")}})}
        LaunchedEffect(anyGuidance,motionBudget.level){if(anyGuidance||motionBudget.level==0){showStartup=false;StartupSession.shown=true}}
        if(showStartup&&!anyGuidance&&motionBudget.level>0)androidx.compose.ui.window.Dialog(onDismissRequest={showStartup=false;StartupSession.shown=true},properties=androidx.compose.ui.window.DialogProperties(usePlatformDefaultWidth=false)){StartupReveal({showStartup=false;StartupSession.shown=true})}
    }
    }
}
private object StartupSession{var shown=false}
@Composable private fun PlaceDialog(initialName:String,initialCategory:String,close:()->Unit,save:(String,String)->Unit){
    var name by remember{mutableStateOf(initialName)}
    var category by remember{mutableStateOf(initialCategory)}
    AlertDialog(onDismissRequest=close,title={Text("Saved place")},text={Column(verticalArrangement=Arrangement.spacedBy(8.dp)){OutlinedTextField(name,{name=it},label={Text("Name")},singleLine=true);OutlinedTextField(category,{category=it},label={Text("Category")},singleLine=true)}},confirmButton={Button(onClick={save(name,category)},enabled=name.isNotBlank()){Text("Save")}},dismissButton={TextButton(onClick=close){Text("Cancel")}})
}

@Composable private fun NativeGuidance(state:LumaViewModel.NativeState,stop:()->Unit){
    val progress=state.progress
    Text("LumaOS navigation",style=MaterialTheme.typography.titleLarge)
    if(state.busy){LinearProgressIndicator(Modifier.fillMaxWidth());Text(if(state.route!=null)"Recalculating…" else "Calculating route…")}
    state.route?.let{Text(it.destination.name+" · "+it.source,style=MaterialTheme.typography.labelMedium)}
    if(!state.busy){
        when{
            progress?.arrived==true->Text("Arrived",style=MaterialTheme.typography.headlineSmall)
            progress?.gpsLost==true->Text("GPS signal unavailable — guidance paused")
            progress?.offRoute==true->Text("Off route — waiting to recalculate")
            progress?.matchAmbiguous==true->Text("Confirming road position")
            progress?.turnDistanceM!=null->{
                Row(verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(10.dp)){ManoeuvreIcon(progressManoeuvre(progress));Column(Modifier.weight(1f)){Text(progress.nextInstruction,style=MaterialTheme.typography.headlineSmall);Text(formatDistance(progress.turnDistanceM)+" to next manoeuvre",style=MaterialTheme.typography.titleMedium,color=MaterialTheme.colorScheme.primary)}}
                progress.mappedLimitKmh?.let{Text("Mapped limit: $it km/h · check signs",style=MaterialTheme.typography.labelSmall)}
                val remaining=progress.remainingM;val seconds=progress.remainingS
                if(remaining!=null&&seconds!=null){
                    Text("Remaining: "+formatDistance(remaining)+" · "+(seconds/60).roundToInt()+" min (estimated)")
                    Text("Arrival: "+java.text.DateFormat.getTimeInstance(java.text.DateFormat.SHORT).format(java.util.Date(System.currentTimeMillis()+(seconds*1000).toLong())))
                }
            }
            else->Text("Waiting for route match")
        }
    }
    state.error?.let{Text(it,color=MaterialTheme.colorScheme.error)}
    TextButton(onClick=stop){Text("Stop navigation")}
}
private fun formatDistance(m:Double)=if(m>=1000)String.format(java.util.Locale.getDefault(),"%.1f km",m/1000) else "${m.roundToInt()} m"

@Composable
private fun JourneyRecoveryCard(
    destination: Destination,
    canResume: Boolean,
    onResume: () -> Unit,
    onDiscard: () -> Unit
) {
    Card(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text("Resume previous journey", style = MaterialTheme.typography.titleLarge)
            Text(destination.name)
            Text("Recalculate from current GPS — old guidance will not be reused.")
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Button(onClick = onResume, enabled = canResume) { Text("Resume") }
                TextButton(onClick = onDiscard) { Text("Discard") }
            }
        }
    }
}

/** Leaf observer so rapid touch down/up events never recompose LumaApp, Settings or Map. */
@Composable
private fun ImmersiveIdleObserver(
    activity:MainActivity,
    page:String,
    immersiveEligible:Boolean,
    revealEpoch:Int,
    lifecycle:Lifecycle,
    onImmersiveChange:(Boolean)->Unit
){
    val notify by rememberUpdatedState(onImmersiveChange)
    val touchEpoch=if(immersiveEligible)activity.touchEpoch else 0L
    val touching=immersiveEligible&&activity.touchInProgress
    LaunchedEffect(page,immersiveEligible,touchEpoch,touching,revealEpoch,lifecycle){
        lifecycle.repeatOnLifecycle(Lifecycle.State.RESUMED){
            if(!immersiveEligible){notify(false);return@repeatOnLifecycle}
            if(!revealAfterGesture(immersiveEligible,touching))return@repeatOnLifecycle
            notify(false)
            delay(IMMERSIVE_IDLE_MS)
            notify(true)
            kotlinx.coroutines.awaitCancellation()
        }
    }
}
