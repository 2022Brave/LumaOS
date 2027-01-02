package com.lumaos.launcher.ui

import android.Manifest
import android.content.Intent
import android.os.Build
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.background
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.ui.Alignment
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import com.lumaos.launcher.*
import com.lumaos.launcher.data.*
import com.lumaos.launcher.ui.design.*
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics

@Composable fun PhoneLinkPanel(catalog:LauncherCatalog,chooseHome:()->Unit){
    PhoneLinkPanel(catalog,chooseHome,null,false,{},{})
}

@OptIn(ExperimentalLayoutApi::class)
@Composable fun PhoneLinkPanel(catalog:LauncherCatalog,chooseHome:()->Unit,pendingDestination:String?,
    reviewBlocked:Boolean,onReviewDestination:(String)->Unit,onDismissDestination:(String)->Unit){
    val context=LocalContext.current
    val state by PhoneLink.state.collectAsStateWithLifecycle()
    val prefs=remember{context.getSharedPreferences("phone_link_setup",0)}
    var phone by remember{mutableStateOf(prefs.getBoolean("phone",false))}
    var reconnect by remember{mutableStateOf(prefs.getBoolean("reconnect",true))}
    var peer by remember{mutableStateOf(prefs.getString("peer","").orEmpty())}
    var revision by remember{mutableIntStateOf(0)}
    var error by remember{mutableStateOf<String?>(null)}
    val devices=remember(revision){PhoneLink.devices(context)}
    val lifecycle=LocalLifecycleOwner.current.lifecycle
    DisposableEffect(lifecycle){
        val observer=LifecycleEventObserver{_,event->if(event==Lifecycle.Event.ON_RESUME)revision++}
        lifecycle.addObserver(observer)
        onDispose{lifecycle.removeObserver(observer)}
    }
    val permission=rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()){granted->
        revision++
        error=if(granted)null else "Nearby devices access denied. Allow it in LumaOS app permissions to use the companion data link."
    }
    fun settings(action:String){runCatching{context.startActivity(Intent(action))}.onFailure{error="This settings page is unavailable. Open your system settings."}}
    val style=LocalShellStyle.current
    Column(Modifier.fillMaxWidth().padding(8.dp).testTag("phone-layout-${style.name}"),verticalArrangement=Arrangement.spacedBy(8.dp)){
        Text(if(LocalLumaV4.current)"Phone Link" else "Phone",style=MaterialTheme.typography.headlineMedium)
        pendingDestination?.let{SharedDestinationInboxCard(it,reviewBlocked,onReviewDestination,onDismissDestination)}
        PhoneLinkConnectionStatus(state){PhoneLink.stop(context)}
        PhoneSection("Companion link"){
            Text("Pair both devices with LumaOS installed. Choose phone or head unit.",style=MaterialTheme.typography.bodyMedium)
        FlowRow(horizontalArrangement=Arrangement.spacedBy(8.dp)){
            LumaChoice("Head unit",!phone,{if(!state.running){phone=false;prefs.edit().putBoolean("phone",false).apply()}},enabled=!state.running)
            LumaChoice("Phone",phone,{if(!state.running){phone=true;prefs.edit().putBoolean("phone",true).apply()}},enabled=!state.running)
        }
        LumaToggle("Retry selected device after link loss",reconnect,{reconnect=it;prefs.edit().putBoolean("reconnect",it).apply()},Modifier.fillMaxWidth(),enabled=!state.running)
        if(!PhoneLink.hasPermission(context))FlowRow(horizontalArrangement=Arrangement.spacedBy(8.dp),verticalArrangement=Arrangement.spacedBy(8.dp)){
            LumaAction("Allow nearby devices",{if(Build.VERSION.SDK_INT>=31)permission.launch(Manifest.permission.BLUETOOTH_CONNECT)},primary=true)
            LumaAction("App permissions",{runCatching{context.startActivity(Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS,android.net.Uri.parse("package:"+context.packageName)))}.onFailure{error="Open LumaOS permissions in system settings."}})
        }
        devices.forEach{(address,name)->
            LumaChoice(name,peer==address,{if(!state.running){peer=address;prefs.edit().putString("peer",address).apply()}},Modifier.fillMaxWidth(),enabled=!state.running)
        }
        if(devices.isEmpty())Text("No Android-visible paired devices. Pair first, then refresh.")
        else if(peer.isNotBlank()&&devices.none{it.first==peer})Text("Previously selected device is no longer paired. Choose an available device.")
        FlowRow(horizontalArrangement=Arrangement.spacedBy(8.dp),verticalArrangement=Arrangement.spacedBy(8.dp)){
            LumaAction("Refresh devices",{revision++})
            if(!state.running)LumaAction("Connect",{if(!PhoneLink.start(context,phone,peer,reconnect))error="Allow Nearby devices and choose a paired device first."},enabled=PhoneLink.hasPermission(context)&&devices.any{it.first==peer},primary=true)
            LumaAction("Notification access",{settings(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS)})
        }
        }
        PhoneSection("Bluetooth audio"){
            Text("Select Blaupunkt as phone audio output. LumaOS shows track details and available controls.")
            val bindings=remember{FactoryApps(context)}
            LumaAction("Open factory Bluetooth player",{
                val id=bindings.get(FactoryRole.PHONE)
                if(id==null||!catalog.launch(id))error="Assign Factory Bluetooth below, then select Bluetooth audio."
            })
        }
        PhoneSection("Scanner through phone"){
            Text("Connect the scanner from Vehicle on the phone if the head unit cannot see it. Supported readings sync while linked.")
        }
        PhoneSection("Navigation from phone"){
            Text("Notification access on the phone can relay Google Maps notification guidance, not the live route. In Google Maps: Share → LumaOS → Send destination.")
            Text("Review it in Phone Link on the head unit. Search alone does not send a destination; the Google route is not copied.",style=MaterialTheme.typography.bodySmall)
        }
        PhoneSection("Keep LumaOS on screen"){
            val setup=remember(revision){inspectProjectionSetup(context)}
            Text(when(setup.home){
                HomeStatus.LUMAOS->"Default Home: LumaOS"
                HomeStatus.OTHER->"Default Home: LumaOS not selected"
                HomeStatus.UNKNOWN->"Default Home: not reported by this system"
            },style=MaterialTheme.typography.titleMedium,color=MaterialTheme.colorScheme.primary)
            Text("Projection receiver: "+(setup.label?:if(setup.factoryComponent!=null)"Assigned, but unavailable" else "Not detected · may be hidden by factory firmware"))
            Text("While parked, select LumaOS as the default launcher. On the phone and in the head-unit projection app, disable automatic Android Auto launch if the firmware offers that setting. Leave Bluetooth audio and calling enabled.")
            Text("LumaOS cannot block a system or factory projection receiver. It will not fight another app for screen focus, disable packages, or stop your Bluetooth audio.",style=MaterialTheme.typography.bodySmall)
            FlowRow(horizontalArrangement=Arrangement.spacedBy(8.dp),verticalArrangement=Arrangement.spacedBy(8.dp)){
                LumaAction("Default launcher",chooseHome,enabled=!BuildConfig.DEBUG)
                LumaAction("Bluetooth settings",{settings(Settings.ACTION_BLUETOOTH_SETTINGS)})
                LumaAction(if(setup.packageName!=null)"Projection app info" else "System settings",{
                    val pkg=setup.packageName
                    if(pkg==null)settings(Settings.ACTION_SETTINGS)
                    else runCatching{context.startActivity(Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS,android.net.Uri.parse("package:$pkg")))}
                        .onFailure{error="Open system Apps, then Android Auto or your projection receiver settings."}
                })
                setup.factoryComponent?.let{component->
                    LumaAction("Open projection manually",{if(!catalog.launch(component))error="Assigned projection app unavailable."})
                }
                LumaAction("Refresh setup",{revision++})
            }
            if(BuildConfig.DEBUG)Text("The test APK cannot register as your production default launcher.",style=MaterialTheme.typography.bodySmall)
        }
        Text("Some aftermarket units hide Bluetooth from Android apps. If no paired devices appear, the companion data link needs firmware support; factory Bluetooth audio may still work.",style=MaterialTheme.typography.bodySmall)
        error?.let{Text(it,color=MaterialTheme.colorScheme.error)}
        FactoryPanel(catalog,true)
    }
}
/** One glanceable link state and one direct disconnect action, without duplicate
 * status labels. Compact layouts reserve space for the actual state text. */
@Composable internal fun PhoneLinkConnectionStatus(state:PhoneLinkState,onDisconnect:()->Unit){
    val style=LocalShellStyle.current
    val identity:@Composable ()->Unit={
        val c=MaterialTheme.colorScheme
        val t=lumaTokens()
        BoxWithConstraints(Modifier.fillMaxWidth().testTag("phone-link-connection-status")){
            val compact=maxWidth<400.dp
            val button:@Composable ()->Unit={
                LumaAction("Disconnect",onDisconnect,Modifier.testTag("phone-link-disconnect"))
            }
            Column(Modifier.fillMaxWidth().padding(8.dp),verticalArrangement=Arrangement.spacedBy(8.dp)){
                Row(Modifier.fillMaxWidth().heightIn(min=64.dp),verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(12.dp)){
                    val iconSize=if(compact)48.dp else if(style==ShellStyle.EXPRESSIVE)80.dp else 64.dp
                    Box(Modifier.size(iconSize).background(if(style==ShellStyle.EXPRESSIVE)c.primary else c.primaryContainer,t.shapes.control),contentAlignment=Alignment.Center){
                        V4Glyph("Phone",Modifier.size(if(compact)28.dp else 36.dp),if(style==ShellStyle.EXPRESSIVE)c.onPrimary else c.primary)
                    }
                    Column(Modifier.weight(1f),verticalArrangement=Arrangement.spacedBy(4.dp)){
                        val connection=state.phase.label
                        Text(if(style==ShellStyle.RETRO)connection.uppercase()else connection,
                            modifier=Modifier.testTag("phone-link-phase").semantics{liveRegion=LiveRegionMode.Polite},
                            style=if(style==ShellStyle.EXPRESSIVE&&!compact)MaterialTheme.typography.headlineMedium else MaterialTheme.typography.titleLarge,
                            color=if(state.connected)c.primary else c.onSurface)
                        if(state.detail.isNotBlank()&&!state.detail.equals(connection,true))
                            Text(state.detail,style=MaterialTheme.typography.bodyMedium,color=c.onSurfaceVariant)
                    }
                    if(state.running&&!compact)button()
                }
                if(state.running&&compact)button()
            }
        }
    }
    if(style==ShellStyle.RETRO)SignatureSurface(Modifier.fillMaxWidth()){identity()}else LumaSurface(Modifier.fillMaxWidth()){identity()}
}

/** No incoming message can open a dialog, change page or start guidance. */
@OptIn(ExperimentalLayoutApi::class)
@Composable internal fun SharedDestinationInboxCard(query:String,reviewBlocked:Boolean,onReview:(String)->Unit,onDismiss:(String)->Unit){
    PhoneSection("Shared destination"){
        Column(Modifier.fillMaxWidth().testTag("shared-destination-inbox"),verticalArrangement=Arrangement.spacedBy(8.dp)){
            Text(if(reviewBlocked)"Destination waiting" else query,style=MaterialTheme.typography.titleLarge)
            Text(if(reviewBlocked)"Review when parked and after ending current guidance." else "Review before starting a new Google route.",
                style=MaterialTheme.typography.bodyMedium,color=MaterialTheme.colorScheme.onSurfaceVariant)
            FlowRow(horizontalArrangement=Arrangement.spacedBy(8.dp),verticalArrangement=Arrangement.spacedBy(4.dp)){
                LumaAction("Review destination",{onReview(query)},Modifier.heightIn(min=56.dp).testTag("shared-destination-review"),enabled=!reviewBlocked,primary=true)
                LumaAction("Dismiss",{onDismiss(query)},Modifier.heightIn(min=48.dp).testTag("shared-destination-dismiss"))
            }
        }
    }
}
@Composable private fun PhoneSection(title:String,content:@Composable ColumnScope.()->Unit){
    val body:@Composable ()->Unit={
        Column(Modifier.fillMaxWidth().padding(vertical=8.dp),verticalArrangement=Arrangement.spacedBy(9.dp)){
            Text(title,style=MaterialTheme.typography.titleLarge)
            content()
        }
    }
    if(LocalLumaV4.current){
        when(LocalShellStyle.current){
            ShellStyle.RETRO->{body();HorizontalDivider(color=MaterialTheme.colorScheme.primary.copy(alpha=.30f))}
            ShellStyle.EXPRESSIVE->SignatureSurface(Modifier.fillMaxWidth()){Box(Modifier.padding(horizontal=12.dp)){body()}}
            ShellStyle.GLASS->SignatureSurface(Modifier.fillMaxWidth()){Box(Modifier.padding(horizontal=8.dp)){body()}}
        }
    }
    else SignatureSurface(Modifier.fillMaxWidth()){Box(Modifier.padding(14.dp)){body()}}

}
