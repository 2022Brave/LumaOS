package com.lumaos.launcher.ui

import android.Manifest
import android.content.Intent
import android.os.Build
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.lumaos.launcher.*
import com.lumaos.launcher.data.*

@OptIn(ExperimentalLayoutApi::class)
@Composable fun PhoneLinkPanel(catalog:LauncherCatalog,chooseHome:()->Unit){
    val context=LocalContext.current
    val state by PhoneLink.state.collectAsStateWithLifecycle()
    val prefs=remember{context.getSharedPreferences("phone_link_setup",0)}
    var phone by remember{mutableStateOf(prefs.getBoolean("phone",false))}
    var peer by remember{mutableStateOf(prefs.getString("peer","").orEmpty())}
    var revision by remember{mutableIntStateOf(0)}
    var error by remember{mutableStateOf<String?>(null)}
    val devices=remember(revision){PhoneLink.devices(context)}
    val permission=rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()){revision++}
    fun settings(action:String){runCatching{context.startActivity(Intent(action))}.onFailure{error="This settings page is unavailable. Open your system settings."}}
    Column(Modifier.fillMaxWidth().padding(14.dp),verticalArrangement=Arrangement.spacedBy(12.dp)){
        Text("PHONE / CONNECTION",style=MaterialTheme.typography.labelLarge)
        Text("Your phone. Your dashboard.",style=MaterialTheme.typography.headlineSmall)
        Text("Keep LumaOS on screen",style=MaterialTheme.typography.titleLarge)
        Text("Set LumaOS as Home. In your factory projection app, turn off automatic Android Auto / wireless projection launch. Keep Bluetooth calls and media audio enabled. LumaOS cannot override another app’s startup setting.",style=MaterialTheme.typography.bodyLarge)
        FlowRow(horizontalArrangement=Arrangement.spacedBy(8.dp)){
            FilledTonalButton(onClick=chooseHome,modifier=Modifier.heightIn(min=56.dp)){Text("Default launcher")}
            OutlinedButton(onClick={settings(Settings.ACTION_BLUETOOTH_SETTINGS)},modifier=Modifier.heightIn(min=56.dp)){Text("Bluetooth settings")}
        }
        OutlinedButton(onClick={
            runCatching{context.startActivity(Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS,android.net.Uri.parse("package:com.google.android.projection.gearhead")))}
                .onFailure{error="Open system Apps, then Android Auto or your projection receiver settings."}
        },modifier=Modifier.heightIn(min=56.dp)){Text("Android Auto app settings")}
        Text("Phone music",style=MaterialTheme.typography.titleLarge)
        Text("Play your playlist on the phone and choose Blaupunkt as its Bluetooth audio output. The factory Bluetooth player receives the sound. The link below brings track information and supported controls into LumaOS; it does not transfer audio or browse the phone’s playlists.")
        val bindings=remember{FactoryApps(context)}
        OutlinedButton(onClick={
            val id=bindings.get(FactoryRole.PHONE)
            if(id==null||!catalog.launch(id))error="Assign Factory Bluetooth below, then open it to select Bluetooth audio."
        },modifier=Modifier.heightIn(min=56.dp)){Text("Open factory Bluetooth player")}
        HorizontalDivider()
        Text("Link navigation & media",style=MaterialTheme.typography.titleLarge)
        Text("Install this LumaOS build on both devices. Pair them in Android Bluetooth settings. Choose Head unit here on Blaupunkt and Phone on your phone, select each other, then connect. Allow notification access on the phone. Only active Google Maps instructions and active-player metadata are shared with the selected device.")
        Text("For a searched place, use Google Maps Share → LumaOS → Send destination; confirm the search on the head unit. Searching alone in Google Maps does not publish guidance. Start navigation on the phone. Its reported turns appear over LumaOS’s map; Google Maps does not supply its route line through notifications.",style=MaterialTheme.typography.bodySmall)
        Text("Some aftermarket units hide Bluetooth from Android apps. If no paired device appears, this data link needs firmware support. Bluetooth audio may still work through the factory player.",style=MaterialTheme.typography.bodySmall)
        FlowRow(horizontalArrangement=Arrangement.spacedBy(8.dp)){
            FilterChip(!phone,{if(!state.running){phone=false;prefs.edit().putBoolean("phone",false).apply()}},label={Text("Head unit")},enabled=!state.running)
            FilterChip(phone,{if(!state.running){phone=true;prefs.edit().putBoolean("phone",true).apply()}},label={Text("Phone")},enabled=!state.running)
        }
        if(!PhoneLink.hasPermission(context))Button(onClick={if(Build.VERSION.SDK_INT>=31)permission.launch(Manifest.permission.BLUETOOTH_CONNECT)}){Text("Allow nearby devices")}
        devices.forEach{(address,name)->
            FilterChip(peer==address,{if(!state.running){peer=address;prefs.edit().putString("peer",address).apply()}},label={Text(name)},enabled=!state.running)
        }
        if(devices.isEmpty())Text("No Android-visible paired devices. Pair first, then refresh.")
        FlowRow(horizontalArrangement=Arrangement.spacedBy(8.dp)){
            OutlinedButton(onClick={revision++},modifier=Modifier.heightIn(min=56.dp)){Text("Refresh devices")}
            Button(onClick={if(state.running)PhoneLink.stop(context) else if(!PhoneLink.start(context,phone,peer))error="Allow Nearby devices and choose a paired device first."},enabled=state.running||peer.isNotBlank(),modifier=Modifier.heightIn(min=56.dp)){Text(if(state.running)"Disconnect" else "Connect")}
            OutlinedButton(onClick={settings(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS)},modifier=Modifier.heightIn(min=56.dp)){Text("Notification access")}
        }
        Text(state.detail,style=MaterialTheme.typography.titleMedium)
        error?.let{Text(it,color=MaterialTheme.colorScheme.error)}
        FactoryPanel(catalog,true)
    }
}
