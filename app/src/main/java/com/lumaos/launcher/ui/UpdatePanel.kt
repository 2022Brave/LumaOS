package com.lumaos.launcher.ui
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.repeatOnLifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.lumaos.launcher.BuildConfig
import com.lumaos.launcher.data.*
import kotlinx.coroutines.*

@Composable fun UpdatePanel(canInstallNow:Boolean){
    val context=LocalContext.current
    val updater=remember{OtaUpdater(context)}
    val installAllowed by rememberUpdatedState(canInstallNow)
    val lifecycle=LocalLifecycleOwner.current.lifecycle
    val scope=rememberCoroutineScope()
    var state by remember{mutableStateOf(OtaState())}
    var busy by remember{mutableStateOf(false)}
    fun run(action:suspend()->OtaState){if(!busy){busy=true;scope.launch{
        try{state=action()}catch(e:CancellationException){throw e}catch(e:Exception){state=OtaState("error","Update unavailable or security validation failed. No APK installed.")}finally{busy=false}
    }}}
    LaunchedEffect(lifecycle){
        lifecycle.repeatOnLifecycle(Lifecycle.State.RESUMED){
            while(true){
                if(!busy&&(state.phase=="idle"||state.phase=="downloading"||state.phase=="downloaded")){
                    busy=true
                    try{state=updater.poll()}catch(e:CancellationException){throw e}catch(e:Exception){state=OtaState("error","Cannot read update state.")}finally{busy=false}
                }
                delay(1500)
            }
        }
    }
    Card(Modifier.fillMaxWidth(),shape=MaterialTheme.shapes.extraLarge){
        Column(Modifier.padding(16.dp),verticalArrangement=Arrangement.spacedBy(8.dp)){
            Text("LumaOS updates",style=MaterialTheme.typography.titleLarge)
            Text("Installed: "+BuildConfig.VERSION_NAME,style=MaterialTheme.typography.labelMedium)
            Text(state.detail.ifBlank{"Check for a newer signed stable release."})
            if(state.version.isNotBlank())Text("Release "+state.version)
            if(state.phase=="downloading"){
                val progress=state.fraction
                if(progress!=null)LinearProgressIndicator(progress={progress},modifier=Modifier.fillMaxWidth())else LinearProgressIndicator(Modifier.fillMaxWidth())
            }else if(busy)LinearProgressIndicator(Modifier.fillMaxWidth())
            when(state.phase){
                "available"->Button(onClick={run{updater.download()}},enabled=!busy&&!BuildConfig.DEBUG){Text("Download update")}
                "downloaded"->Button(onClick={run{
                    if(!updater.canInstall()){context.startActivity(updater.permissionIntent());state.copy(detail="Allow installation from LumaOS, then return.")}
                    else{
                        val intent=updater.installIntent()
                        if(installAllowed&&lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED)){
                            context.startActivity(intent);state.copy(detail="Verified APK. Confirm installation in Android.")
                        }else state.copy(detail="Installation deferred. Return while safely parked with navigation stopped.")
                    }
                }},enabled=!busy&&!BuildConfig.DEBUG&&canInstallNow){Text("Verify and install")}
                "downloading"->Text("You can leave this screen or turn off the display.",style=MaterialTheme.typography.bodySmall)
                else->OutlinedButton(onClick={run{updater.check()}},enabled=!busy){Text("Check for updates")}
            }
            if(state.phase in listOf("downloading","downloaded","error"))TextButton(onClick={run{updater.cancel();OtaState()}},enabled=!busy){Text("Clear update")}
            if(BuildConfig.DEBUG)Text("Development APK: stable installation disabled.",style=MaterialTheme.typography.bodySmall)
            else if(!canInstallNow)Text("Install only while safely parked and after ending navigation.",style=MaterialTheme.typography.bodySmall)
            Text("APK checksum, package, version and pinned certificate must match before Android installation.",style=MaterialTheme.typography.bodySmall)
        }
    }
}
