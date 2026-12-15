package com.lumaos.launcher

import android.Manifest
import android.app.role.RoleManager
import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.os.SystemClock
import android.provider.Settings
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.compose.foundation.selection.selectable
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.animation.animateContentSize
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.clickable
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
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
import kotlinx.coroutines.delay
import kotlin.math.roundToInt

class MainActivity:ComponentActivity(){
    private val vm:LumaViewModel by lazy { NavigationOwner.model(application) }
    private val permissions=registerForActivityResult(ActivityResultContracts.RequestMultiplePermissions()){vm.gps.stop();vm.gps.start()}
    override fun onCreate(savedInstanceState:Bundle?){
        super.onCreate(savedInstanceState)
        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        val devicePerformance=DevicePerformance(this)
        setContent{LumaApp(this,vm,devicePerformance,{permissions.launch(arrayOf(Manifest.permission.ACCESS_FINE_LOCATION,Manifest.permission.ACCESS_COARSE_LOCATION))},{startActivity(Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS))},{chooseHome()})}
    }
    override fun onStart(){super.onStart();vm.setForeground(true)}
    override fun onStop(){vm.setForeground(false);super.onStop()}
    private fun chooseHome(){
        // Debug builds must not replace the production launcher by accident.
        if(BuildConfig.DEBUG)return
        val role=getSystemService(RoleManager::class.java) ?: return
        if(role.isRoleAvailable(RoleManager.ROLE_HOME)&&!role.isRoleHeld(RoleManager.ROLE_HOME))startActivity(role.createRequestRoleIntent(RoleManager.ROLE_HOME))
        else startActivity(Intent(Settings.ACTION_HOME_SETTINGS))
    }
}
@OptIn(ExperimentalLayoutApi::class)
@Composable private fun LumaApp(activity:android.app.Activity,vm:LumaViewModel,performance:DevicePerformance,allowLocation:()->Unit,allowNotifications:()->Unit,chooseHome:()->Unit){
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
    var performanceMode by remember{mutableStateOf(PerformanceMode.entries.firstOrNull{it.name==prefs.getString("performance",null)}?:PerformanceMode.ADAPTIVE)}
    var device by remember{mutableStateOf(performance.snapshot())}
    val lifecycle=LocalLifecycleOwner.current.lifecycle
    LaunchedEffect(lifecycle){lifecycle.repeatOnLifecycle(Lifecycle.State.RESUMED){automotive.start();try{while(true){automotive.refresh();delay(10000)}}finally{automotive.stop()}}}
    LaunchedEffect(lifecycle){
        lifecycle.repeatOnLifecycle(Lifecycle.State.RESUMED){
            try{while(true){device=performance.snapshot();delay(3000)}}finally{performance.restore()}
        }
    }
    var showStartup by remember{mutableStateOf(prefs.getBoolean("startup_animation",true)&&!StartupSession.shown)}
    var startupEnabled by remember{mutableStateOf(prefs.getBoolean("startup_animation",true))}
    
    var cockpit by remember{mutableStateOf(cockpitStore.load())}
    val media by MediaBridge.state.collectAsStateWithLifecycle()
    var editCockpit by remember{mutableStateOf(false)}
    var resizeCockpit by remember{mutableStateOf(false)}
    var confirmParked by remember{mutableStateOf(false)}
    var make by remember{mutableIntStateOf(prefs.getInt("make",legacy.getInt("luma_make",0)).coerceIn(makes.indices))}
    var palette by remember{mutableIntStateOf(prefs.getInt("palette",legacy.getInt("luma_palette",0).takeIf{it>0}?.minus(1)?:defaultPalettes[make]).coerceIn(palettes.indices))}
    var page by rememberSaveable{mutableStateOf("Cockpit")}
    var settingsSectionName by rememberSaveable{mutableStateOf("")}
    val settingsSection=SettingsSection.entries.firstOrNull{it.name==settingsSectionName}
    androidx.activity.compose.BackHandler(page=="Settings"&&settingsSection!=null){settingsSectionName=""}
    val fix by vm.gps.fixes.collectAsStateWithLifecycle()
    val guidance by vm.guidance.collectAsStateWithLifecycle()
    val native by vm.native.collectAsStateWithLifecycle()
    val recovery by vm.resumeDestination.collectAsStateWithLifecycle()
    val voiceEnabled by vm.voiceEnabled.collectAsStateWithLifecycle()
    val options by vm.options.collectAsStateWithLifecycle()
    val preview by vm.preview.collectAsStateWithLifecycle()
    val pit by vm.pit.collectAsStateWithLifecycle()
    val original by vm.originalDestination.collectAsStateWithLifecycle()
    val preferred by vm.preferredProvider.collectAsStateWithLifecycle()
    val externalActive by GuidanceBus.anyActive.collectAsStateWithLifecycle()
    val exportBackup=rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/json")){uri->uri?.let(vm::exportPlaces)}
    val importBackup=rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()){uri->uri?.let(vm::importPlaces)}
    val notificationPermission=rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()){}
    var showPit by remember{mutableStateOf(false)}
    val connected by vm.connected.collectAsStateWithLifecycle()
    val saved by vm.places.collectAsStateWithLifecycle()
    val search by vm.search.collectAsStateWithLifecycle()
    val message by vm.message.collectAsStateWithLifecycle()
    var now by remember{mutableLongStateOf(SystemClock.elapsedRealtime())}
    LaunchedEffect(Unit){while(true){now=SystemClock.elapsedRealtime();delay(1000)}}
    val valid=fix?.takeIf{it.usable(now)}
    val canEdit=canEditCockpit(fix,now)
    var visualConfirmed by remember{mutableStateOf(false)}
    var visualPrompt by remember{mutableStateOf(false)}
    var visualTarget by remember{mutableStateOf(SettingsSection.APPEARANCE)}
    fun requestVisualSetup(section:SettingsSection){visualTarget=section;visualPrompt=true}
    val activeNavigation=native.route!=null||native.busy||externalActive
    val visualAllowed=visualSetupAllowed(fix,now,activeNavigation,visualConfirmed)
    val canStyle=!activeNavigation&&(canEdit||visualAllowed)
    LaunchedEffect(activeNavigation,fix,now){if(visualConfirmed&&!visualAllowed)visualConfirmed=false}
    LaunchedEffect(lifecycle){lifecycle.repeatOnLifecycle(Lifecycle.State.RESUMED){try{kotlinx.coroutines.awaitCancellation()}finally{visualConfirmed=false;visualPrompt=false}}}
    val dashboardInfo=rememberDashboardInfo(dashboard,fix,native.route!=null||native.busy,externalActive)
    val motionBudget=PerformancePolicy.select(performanceMode,cockpit.motion,device,canEdit)
    LaunchedEffect(motionBudget,lifecycle){
        lifecycle.repeatOnLifecycle(Lifecycle.State.RESUMED){performance.apply(motionBudget);kotlinx.coroutines.awaitCancellation()}
    }
    LaunchedEffect(canEdit){if(!canEdit){editCockpit=false;confirmParked=false;resizeCockpit=false}}
    fun saveCockpit(next:CockpitConfig){cockpit=next.sanitized();cockpitStore.save(cockpit)}
    var query by rememberSaveable{mutableStateOf("")}
    LaunchedEffect(page,query){if(page=="Search")vm.search(query,automatic=true)}
    var savedQuery by rememberSaveable{mutableStateOf("")}
    var savedCategory by rememberSaveable{mutableStateOf("All")}
    var target by remember{mutableStateOf<Destination?>(null)}
    var editing by remember{mutableStateOf<SavedPlace?>(null)}
    var saving by remember{mutableStateOf<Destination?>(null)}
    var deleting by remember{mutableStateOf<SavedPlace?>(null)}
    var localMessage by remember{mutableStateOf<String?>(null)}
    val snackbar=remember{SnackbarHostState()}
    LaunchedEffect(message,localMessage){(message?:localMessage)?.let{snackbar.showSnackbar(it);vm.clearMessage();localMessage=null}}
    val rotationProgress=rememberOrientationProgress(motionBudget)
    val pageState=rememberSaveableStateHolder()
    CompositionLocalProvider(LocalMotionBudget provides motionBudget,LocalOrientationProgress provides rotationProgress){
    val hour=java.util.Calendar.getInstance().get(java.util.Calendar.HOUR_OF_DAY)
    val dark=darkTheme(themeMode,androidx.compose.foundation.isSystemInDarkTheme(),hour)
    SideEffect{
        val controller=androidx.core.view.WindowCompat.getInsetsController(activity.window,activity.window.decorView)
        controller.isAppearanceLightStatusBars=!dark;controller.isAppearanceLightNavigationBars=!dark
    }
    LumaTheme(palette,dark){
        Scaffold(containerColor=MaterialTheme.colorScheme.background,contentColor=MaterialTheme.colorScheme.onBackground,snackbarHost={SnackbarHost(snackbar)}){inset->
            BoxWithConstraints(Modifier.fillMaxSize().padding(inset).padding(6.dp)){
                val wide=maxWidth>=600.dp || (maxWidth>=480.dp&&maxWidth>maxHeight*1.2f)
                val pages=listOf("Cockpit","Map","Music","Apps","Saved","Settings")
                val content:@Composable (Modifier)->Unit={modifier->
                    Box(modifier.testTag("page-$page")){
                        pageState.SaveableStateProvider(page){when(page){
                            "Cockpit"->Column(Modifier.fillMaxSize(),verticalArrangement=Arrangement.spacedBy(4.dp)){
                                if(!wide)Row(Modifier.fillMaxWidth(),verticalAlignment=Alignment.CenterVertically){
                                    PinnedApps(launcherCatalog,Modifier.weight(1f))
                                    TextButton(onClick={page="Control"}){Text("Controls")}
                                }
                                CockpitScreen(
                                config=cockpit,fix=valid,native=native,guidance=guidance,media=media,dashboard=dashboard,dashboardInfo=dashboardInfo,
                                canEdit=canEdit,editEnabled=canEdit&&resizeCockpit,
                                onChange={next->if(canEdit&&resizeCockpit||next.copy(layout=cockpit.layout)==cockpit)saveCockpit(next)},
                                onCustomize={confirmParked=true},onFinishEdit={resizeCockpit=false},
                                onSearch={page="Search"},onMap={page="Map"},onMusic={page="Music"},onStop=vm::stopNative,
                                onPermission=allowNotifications,onLocation=allowLocation,
                                onPin={point->saving=Destination("Map pin","",point)},onPit={showPit=true},
                                original=original,onResume=vm::resumeAfterPit,recovery=recovery,
                                onRecover={recovery?.let{vm.startNative(it);page="Map"}},onDiscard=vm::discardRecovery,
                                onVisualSetup={requestVisualSetup(SettingsSection.COCKPIT)},pinnedName=saved.firstOrNull{it.pinned}?.name,onPinned={saved.firstOrNull{it.pinned}?.let{target=it.destination()}},modifier=Modifier.weight(1f)
                                )
                            }
                            "Apps"->AppDrawer(launcherCatalog,canEdit)
                            "Control"->ControlCentre(activity,valid,canEdit,automotiveStatus,launcherCatalog)
                            "Music"->Column(Modifier.fillMaxSize(),verticalArrangement=Arrangement.spacedBy(8.dp)){
                                NavigationIsland(native,guidance,{page="Search"},vm::stopNative,{showPit=true},original,vm::resumeAfterPit)
                                MusicPanel(media,cockpit.music,motionBudget.continuous,false,allowNotifications,Modifier.weight(1f).fillMaxWidth())
                                TextButton(onClick={confirmParked=true},enabled=canEdit){Text("Change music style")}
                            }
                            "Map"->Column(Modifier.fillMaxSize(),verticalArrangement=Arrangement.spacedBy(8.dp)){
                                if(native.route!=null||native.busy||native.error!=null)NativeGuidance(native,vm::stopNative)
                                else guidance?.let{Text(it.provider.label+" · "+it.title);Text("External route geometry unavailable")}
                                if(native.route!=null&&native.progress?.arrived!=true&&original==null){
                                    TextButton(onClick={showPit=true},enabled=!native.busy&&native.progress?.remainingM!=null){Text("Find pit stop along route")}
                                }
                                original?.let{d->
                                    Text("Original destination: "+d.name,style=MaterialTheme.typography.labelMedium)
                                    TextButton(onClick=vm::resumeAfterPit,enabled=valid!=null&&!native.busy&&!externalActive){Text("Resume original destination")}
                                }
                                LiveMap(valid,native.route,Modifier.weight(1f).fillMaxWidth()){point->saving=Destination("Map pin","",point)}
                                Button(onClick={page="Search"}){Text("Find destination")}
                            }
                            "Search"->LazyColumn(verticalArrangement=Arrangement.spacedBy(12.dp)){
                                item{Text("Find a place",style=MaterialTheme.typography.headlineMedium)}
                                item{OutlinedTextField(query,{query=it},Modifier.fillMaxWidth(),label={Text("Destination")},singleLine=true,keyboardOptions=KeyboardOptions(imeAction=ImeAction.Search),keyboardActions=KeyboardActions(onSearch={vm.search(query)}))}
                                item{Button(onClick={vm.search(query)},enabled=query.trim().length>=3){Text(if(search.busy)"Searching…" else "Search")};Text("Suggestions appear as you type (3+ characters).",style=MaterialTheme.typography.bodySmall)}
                                if(search.busy)item{LinearProgressIndicator(Modifier.fillMaxWidth())}
                                search.error?.let{item{Text(it,color=MaterialTheme.colorScheme.error)}}
                                items(search.results){d->Card(Modifier.fillMaxWidth()){Column(Modifier.padding(16.dp)){Text(d.name,style=MaterialTheme.typography.titleLarge);Text(d.address);Row(horizontalArrangement=Arrangement.spacedBy(8.dp)){Button(onClick={target=d}){Text("Navigate")};OutlinedButton(onClick={saving=d}){Text("Save")}}}}}
                                if(search.results.isNotEmpty())item{Text("Search data © OpenStreetMap contributors · Photon",style=MaterialTheme.typography.labelSmall)}
                            }
                            "Saved"->LazyColumn(verticalArrangement=Arrangement.spacedBy(12.dp)){
                                item{Text("Saved places",style=MaterialTheme.typography.headlineMedium)}
                                item{BackupActions(onExport={exportBackup.launch("LumaOS-saved-places.json")},onImport={importBackup.launch(arrayOf("application/json","text/plain","application/octet-stream"))})}
                                item{Button(onClick={valid?.let{saving=Destination("Current location","GPS coordinates",it.point)}},enabled=valid!=null){Text("Save current location")}}
                                item{OutlinedTextField(savedQuery,{savedQuery=it},Modifier.fillMaxWidth(),label={Text("Search saved places")},singleLine=true)}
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
                            else->key(settingsSectionName){LazyColumn(Modifier.fillMaxSize().testTag("settings-list"),verticalArrangement=Arrangement.spacedBy(8.dp)){
                                item{Row(Modifier.fillMaxWidth(),verticalAlignment=Alignment.CenterVertically){
                                    if(settingsSection!=null)TextButton(onClick={settingsSectionName=""}){Text("‹ Back")}
                                    Text(settingsSection?.title?:"Settings",style=MaterialTheme.typography.headlineMedium,modifier=Modifier.weight(1f))
                                }}
                                when(settingsSection){
                                    null->items(SettingsSection.entries,key={it.name}){section->SettingsSectionTile(section){settingsSectionName=section.name}}
                                    SettingsSection.APPEARANCE->{
                                        if(!canStyle)item{OutlinedButton(onClick={requestVisualSetup(SettingsSection.APPEARANCE)},enabled=!activeNavigation){Text("Enable parked visual setup")};Text("Available while safely parked. Active navigation or detected motion locks visual changes.",style=MaterialTheme.typography.bodyMedium)}
                                        item{Text("Appearance",style=MaterialTheme.typography.titleLarge);FlowRow(horizontalArrangement=Arrangement.spacedBy(6.dp)){ThemeMode.entries.forEach{mode->FilterChip(themeMode==mode,{themeMode=mode;prefs.edit().putString("theme_mode",mode.name).apply()},{Text(mode.label)},enabled=canStyle)}};Text("Automatic night: 18:00–06:00 local time.",style=MaterialTheme.typography.bodySmall)}
                                        item{Text("Manufacturer: ${makes[make]}",style=MaterialTheme.typography.titleLarge)}
                                        items(makes){name->FilterChip(selected=makes[make]==name,onClick={make=makes.indexOf(name);palette=defaultPalettes[make];prefs.edit().putInt("make",make).putInt("palette",palette).apply()},label={Text(name)},enabled=canStyle)}
                                        item{Text("Free palettes",style=MaterialTheme.typography.titleLarge);Text("Active palette: ${palettes[palette].name}",color=MaterialTheme.colorScheme.onSurface,style=MaterialTheme.typography.bodyMedium)}
                                        items(palettes){p->SignatureSurface(Modifier.fillMaxWidth().testTag("palette-${palettes.indexOf(p)}").selectable(selected=palette==palettes.indexOf(p),enabled=canStyle,role=Role.RadioButton,onClick={palette=palettes.indexOf(p);prefs.edit().putInt("palette",palette).apply()})){Row(Modifier.fillMaxWidth().padding(12.dp),verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(9.dp)){Text(p.name,modifier=Modifier.weight(1f),style=MaterialTheme.typography.titleMedium);listOf(p.background,p.surface,p.container,p.accent,p.text).forEach{color->Surface(color=androidx.compose.ui.graphics.Color(color),shape=MaterialTheme.shapes.small,modifier=Modifier.size(18.dp)){} };if(palette==palettes.indexOf(p))Text("✓",color=MaterialTheme.colorScheme.primary)}}}
                                    }
                                    SettingsSection.COCKPIT->{
                                        item{VisualFamilyPicker(cockpit.family,canStyle,{requestVisualSetup(SettingsSection.COCKPIT)}){family->if(canStyle)saveCockpit(cockpit.copy(family=family,layout=CockpitLayout.SPLIT))}}
                                        item{DashboardSettingsPanel(dashboard,canEdit){next->if(canEdit)saveDashboard(next)}}
                                        item{OutlinedButton(onClick={confirmParked=true},enabled=canEdit){Text("Customize cockpit and music")}}
                                        if(!canEdit)item{Text("Customization requires a reliable stationary GPS fix.",style=MaterialTheme.typography.bodySmall)}
                                    }
                                    SettingsSection.NAVIGATION->{
                                        item{OfflinePanel(canEdit&&native.route==null&&!native.busy)}
                                        item{RoutePreferenceControls(options,vm::setOptions)}
                                        item{ExternalProviderControls(preferred,vm::preferExternal)}
                                        item{Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.SpaceBetween,verticalAlignment=Alignment.CenterVertically){Text("Native voice guidance");Switch(checked=voiceEnabled,onCheckedChange=vm::setVoiceEnabled)}}
                                        item{Text("English instructions use installed Android text-to-speech. External navigation speaks independently.",style=MaterialTheme.typography.bodySmall)}
                                    }
                                    SettingsSection.MUSIC->{
                                        if(!canStyle)item{OutlinedButton(onClick={requestVisualSetup(SettingsSection.MUSIC)},enabled=!activeNavigation){Text("Enable parked visual setup")}}
                                        item{Text("Player style",style=MaterialTheme.typography.titleLarge);FlowRow(horizontalArrangement=Arrangement.spacedBy(6.dp)){MusicStyle.entries.forEach{style->FilterChip(cockpit.music==style,{saveCockpit(cockpit.copy(music=style))},{Text(style.label)},enabled=canStyle)}}}
                                        item{OutlinedButton(onClick={page="Music"}){Text("Open music player")}}
                                    }
                                    SettingsSection.CONNECTIVITY->{
                                        item{OutlinedButton(onClick={page="Control"}){Text("Open control centre")}}
                                    }
                                    SettingsSection.PERFORMANCE->{
                                        item{PerformanceControls(performanceMode,device,motionBudget){mode->performanceMode=mode;prefs.edit().putString("performance",mode.name).apply()}}
                                        item{Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.SpaceBetween,verticalAlignment=Alignment.CenterVertically){Text("Animated startup");Switch(startupEnabled,{startupEnabled=it;prefs.edit().putBoolean("startup_animation",it).apply()})}}
                                    }
                                    SettingsSection.PERMISSIONS->{
                                        if(android.os.Build.VERSION.SDK_INT>=33)item{TextButton(onClick={notificationPermission.launch(Manifest.permission.POST_NOTIFICATIONS)}){Text("Allow navigation notification")}}
                                        item{Button(onClick=allowLocation){Text("Location access")}}
                                        item{Button(onClick=allowNotifications){Text("Notification access")}}
                                        item{Button(onClick=chooseHome,enabled=!BuildConfig.DEBUG){Text("Choose default launcher")}}
                                        item{OutlinedButton(onClick={context.startActivity(Intent(Settings.ACTION_HOME_SETTINGS))}){Text("Switch to another launcher")}}
                                    }
                                    SettingsSection.UPDATE->{
                                        item{UpdatePanel(canInstallNow=canEdit&&native.route==null&&!native.busy&&!externalActive)}
                                    }
                                    SettingsSection.ADVANCED->{
                                        item{BenchmarkPanel(activity,canEdit)}
                                        item{EnergyPanel(canEdit)}
                                        item{Text("LumaOS 2.0 development foundation · GPL-3.0. Source: github.com/2022Brave/LumaOS. Original StradaOS project credited in repository.")}
                                    }
                                }
                            }}
                        }}
                    }
                }
                // One stable page slot; dock changes do not move AndroidView or stale theme providers.
                val side=wide&&cockpit.dock!=DockSide.BOTTOM
                val dockHeight=if(maxWidth>=330.dp)64.dp else 56.dp
                val selectPage:(String)->Unit={p->if(p=="Settings"&&page=="Settings")settingsSectionName="";page=p}
                Box(Modifier.fillMaxSize()){
                    content(Modifier.fillMaxSize().padding(
                        start=if(side&&cockpit.dock==DockSide.LEFT)74.dp else 0.dp,
                        end=if(side&&cockpit.dock==DockSide.RIGHT)74.dp else 0.dp,
                        bottom=if(side)0.dp else dockHeight+6.dp
                    ))
                    if(side)PremiumDock(pages,page,true,selectPage,Modifier.align(if(cockpit.dock==DockSide.LEFT)Alignment.CenterStart else Alignment.CenterEnd))
                    else PremiumDock(pages,page,false,selectPage,Modifier.align(Alignment.BottomCenter))
                }
            }
        }
        target?.let{d->AlertDialog(onDismissRequest={target=null},title={Text(d.name)},text={Column{
            Text("Choose navigation provider")
            TextButton(onClick={vm.startNative(d);target=null;page="Map"},enabled=valid!=null&&!native.busy&&!externalActive){Text("LumaOS · native route")}
            if(valid==null)Text("Native navigation requires reliable GPS.",style=MaterialTheme.typography.bodySmall)
            listOf(Provider.GOOGLE,Provider.WAZE,Provider.MAPPLS).forEach{p->
                TextButton(onClick={
                    val lat=d.point.lat;val lon=d.point.lon
                    val uri=when(p){Provider.GOOGLE->Uri.parse("google.navigation:q=$lat,$lon");Provider.WAZE->Uri.parse("https://waze.com/ul?ll=$lat,$lon&navigate=yes");else->Uri.parse("geo:$lat,$lon?q=$lat,$lon")}
                    try{context.startActivity(Intent(Intent.ACTION_VIEW,uri).setPackage(p.packageName));vm.stopNative();vm.preferExternal(p);target=null}catch(e:Exception){localMessage="${p.label} is unavailable or does not accept this link."}
                }){Text(p.label)}
            }
            if(guidance!=null)Text("Stop other active navigation apps before starting native guidance.",style=MaterialTheme.typography.bodySmall)
        }},confirmButton={TextButton(onClick={target=null}){Text("Close")}})}
        if(visualPrompt&&!activeNavigation)AlertDialog(onDismissRequest={visualPrompt=false},title={Text("Parked visual setup")},text={Text("Confirm that the vehicle is safely parked or you are setting up indoors. Only visual preferences are unlocked. This does not unlock driving-sensitive actions.")},confirmButton={Button(onClick={visualPrompt=false;visualConfirmed=true;page="Settings";settingsSectionName=visualTarget.name},enabled=fix?.takeIf{it.usable(now)}?.speedKmh?.let{it in 0f..1f}?:true){Text("I am safely parked")}},dismissButton={TextButton(onClick={visualPrompt=false}){Text("Cancel")}})
        if(confirmParked&&canEdit)AlertDialog(onDismissRequest={confirmParked=false},title={Text("Vehicle parked?")},text={Text("Customize only while safely parked, not at a traffic signal.")},confirmButton={Button(onClick={confirmParked=false;editCockpit=true}){Text("I am parked")}},dismissButton={TextButton(onClick={confirmParked=false}){Text("Cancel")}})
        if(editCockpit&&canEdit)CockpitEditor(cockpit,{next->if(canEdit)saveCockpit(next)},{preset->
            if(canEdit)saveCockpit(if(preset==CockpitPreset.PERSONAL&&cockpitStore.hasPersonal())cockpitStore.load("personal_")else presetConfig(preset,cockpit))
        },{if(canEdit)cockpitStore.save(cockpit,"personal_")},{editCockpit=false;resizeCockpit=true;saveCockpit(cockpit.copy(layout=CockpitLayout.SPLIT));page="Cockpit"},{editCockpit=false;resizeCockpit=false})
        preview?.let{RouteChoicesDialog(it,vm::dismissPreview,vm::chooseRoute)}
        if(showPit)PitDialog(pit,vm::searchPit,{d->showPit=false;vm.previewPit(d)},{showPit=false;vm.dismissPit()})
        saving?.let{d->PlaceDialog(d.name,"Personal",{saving=null}){n,c->vm.save(d,n,c);saving=null}}
        editing?.let{p->PlaceDialog(p.name,p.category,{editing=null}){n,c->vm.rename(p,n,c);editing=null}}
        deleting?.let{p->AlertDialog(onDismissRequest={deleting=null},title={Text("Remove ${p.name}?")},confirmButton={TextButton(onClick={vm.delete(p);deleting=null}){Text("Remove")}},dismissButton={TextButton(onClick={deleting=null}){Text("Cancel")}})}
        LaunchedEffect(native.route,native.busy,externalActive,motionBudget.level){if(native.route!=null||native.busy||externalActive||motionBudget.level==0){showStartup=false;StartupSession.shown=true}}
        if(showStartup&&native.route==null&&!native.busy&&!externalActive&&motionBudget.level>0)androidx.compose.ui.window.Dialog(onDismissRequest={showStartup=false;StartupSession.shown=true},properties=androidx.compose.ui.window.DialogProperties(usePlatformDefaultWidth=false)){StartupReveal({showStartup=false;StartupSession.shown=true})}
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
            progress?.turnDistanceM!=null->{
                Row(verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(10.dp)){ManoeuvreIcon(manoeuvreGlyph(progress.nextInstruction));Column(Modifier.weight(1f)){Text(progress.nextInstruction,style=MaterialTheme.typography.headlineSmall);Text(formatDistance(progress.turnDistanceM)+" to next manoeuvre",style=MaterialTheme.typography.titleMedium,color=MaterialTheme.colorScheme.primary)}}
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
