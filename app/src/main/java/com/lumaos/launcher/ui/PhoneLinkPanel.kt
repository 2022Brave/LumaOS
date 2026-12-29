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

@OptIn(ExperimentalLayoutApi::class)
@Composable fun PhoneLinkPanel(catalog:LauncherCatalog,chooseHome:()->Unit){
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
        val identity:@Composable ()->Unit={
            val c=MaterialTheme.colorScheme
            val t=lumaTokens()
            Row(Modifier.fillMaxWidth().heightIn(min=80.dp).padding(8.dp),verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(12.dp)){
                Box(Modifier.size(if(style==ShellStyle.EXPRESSIVE)80.dp else 64.dp).background(if(style==ShellStyle.EXPRESSIVE)c.primary else c.primaryContainer,t.shapes.control),contentAlignment=Alignment.Center){
                    V4Glyph("Phone",Modifier.size(36.dp),if(style==ShellStyle.EXPRESSIVE)c.onPrimary else c.primary)
                }
                Column(Modifier.weight(1f),verticalArrangement=Arrangement.spacedBy(4.dp)){
                    val connection=if(state.connected)"Connected" else if(state.running)"Connecting" else "Not connected"
                    Text(if(style==ShellStyle.RETRO)connection.uppercase()else connection,
                        style=if(style==ShellStyle.EXPRESSIVE)MaterialTheme.typography.headlineMedium else MaterialTheme.typography.titleLarge,
                        color=if(state.connected)c.primary else c.onSurface)
                    Text(state.detail,style=MaterialTheme.typography.bodyMedium,color=c.onSurfaceVariant)
                }
            }
        }
        if(style==ShellStyle.RETRO)SignatureSurface(Modifier.fillMaxWidth()){identity()}else LumaSurface(Modifier.fillMaxWidth()){identity()}
        PhoneSection("Companion link"){
            Text("Pair both devices with LumaOS installed. Choose phone or head unit.",style=MaterialTheme.typography.bodyMedium)
        FlowRow(horizontalArrangement=Arrangement.spacedBy(8.dp)){
            LumaChoice("Head unit",!phone,{if(!state.running){phone=false;prefs.edit().putBoolean("phone",false).apply()}},enabled=!state.running)
            LumaChoice("Phone",phone,{if(!state.running){phone=true;prefs.edit().putBoolean("phone",true).apply()}},enabled=!state.running)
        }
        LumaToggle("Retry selected device after link loss",reconnect,{reconnect=it;prefs.edit().putBoolean("reconnect",it).apply()},Modifier.fillMaxWidth(),enabled=!state.running)
        Text("Disconnect to stop automatic retries.",style=MaterialTheme.typography.bodySmall)
        if(!PhoneLink.hasPermission(context))FlowRow(horizontalArrangement=Arrangement.spacedBy(8.dp)){
            Button(onClick={if(Build.VERSION.SDK_INT>=31)permission.launch(Manifest.permission.BLUETOOTH_CONNECT)},modifier=Modifier.heightIn(min=56.dp)){Text("Allow nearby devices")}
            OutlinedButton(onClick={runCatching{context.startActivity(Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS,android.net.Uri.parse("package:"+context.packageName)))}.onFailure{error="Open LumaOS permissions in system settings."}},modifier=Modifier.heightIn(min=56.dp)){Text("App permissions")}
        }
        devices.forEach{(address,name)->
            LumaChoice(name,peer==address,{if(!state.running){peer=address;prefs.edit().putString("peer",address).apply()}},Modifier.fillMaxWidth(),enabled=!state.running)
        }
        if(devices.isEmpty())Text("No Android-visible paired devices. Pair first, then refresh.")
        else if(peer.isNotBlank()&&devices.none{it.first==peer})Text("Previously selected device is no longer paired. Choose an available device.")
        FlowRow(horizontalArrangement=Arrangement.spacedBy(8.dp)){
            LumaAction("Refresh devices",{revision++})
            LumaAction(if(state.running)"Disconnect" else "Connect",{if(state.running)PhoneLink.stop(context) else if(!PhoneLink.start(context,phone,peer,reconnect))error="Allow Nearby devices and choose a paired device first."},enabled=state.running||(PhoneLink.hasPermission(context)&&devices.any{it.first==peer}),primary=true)
            LumaAction("Notification access",{settings(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS)})
        }
        }
        PhoneSection("Bluetooth audio"){
            Text("Select Blaupunkt as phone audio output. LumaOS shows track details and available controls.")
            val bindings=remember{FactoryApps(context)}
            FilledTonalButton(onClick={
                val id=bindings.get(FactoryRole.PHONE)
                if(id==null||!catalog.launch(id))error="Assign Factory Bluetooth below, then select Bluetooth audio."
            },modifier=Modifier.heightIn(min=56.dp)){Text("Open factory Bluetooth player")}
        }
        PhoneSection("Scanner through phone"){
            Text("Connect the scanner from Vehicle on the phone if the head unit cannot see it. Supported readings sync while linked.")
        }
        PhoneSection("Navigation from phone"){
            Text("Allow notifications on the phone for live turns. In Google Maps: Share → LumaOS → Send destination.")
            Text("Confirm on the head unit. Search alone does not send a destination; the Google route is not copied.",style=MaterialTheme.typography.bodySmall)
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
            FlowRow(horizontalArrangement=Arrangement.spacedBy(8.dp)){
                FilledTonalButton(onClick=chooseHome,enabled=!BuildConfig.DEBUG,modifier=Modifier.heightIn(min=56.dp)){Text("Default launcher")}
                OutlinedButton(onClick={settings(Settings.ACTION_BLUETOOTH_SETTINGS)},modifier=Modifier.heightIn(min=56.dp)){Text("Bluetooth settings")}
                OutlinedButton(onClick={
                    val pkg=setup.packageName
                    if(pkg==null)settings(Settings.ACTION_SETTINGS)
                    else runCatching{context.startActivity(Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS,android.net.Uri.parse("package:$pkg")))}
                        .onFailure{error="Open system Apps, then Android Auto or your projection receiver settings."}
                },modifier=Modifier.heightIn(min=56.dp)){Text(if(setup.packageName!=null)"Projection app info" else "System settings")}
                setup.factoryComponent?.let{component->
                    OutlinedButton(onClick={if(!catalog.launch(component))error="Assigned projection app unavailable."},modifier=Modifier.heightIn(min=56.dp)){Text("Open projection manually")}
                }
                OutlinedButton(onClick={revision++},modifier=Modifier.heightIn(min=56.dp)){Text("Refresh setup")}
            }
            if(BuildConfig.DEBUG)Text("The test APK cannot register as your production default launcher.",style=MaterialTheme.typography.bodySmall)
        }
        Text("Some aftermarket units hide Bluetooth from Android apps. If no paired devices appear, the companion data link needs firmware support; factory Bluetooth audio may still work.",style=MaterialTheme.typography.bodySmall)
        error?.let{Text(it,color=MaterialTheme.colorScheme.error)}
        FactoryPanel(catalog,true)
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
