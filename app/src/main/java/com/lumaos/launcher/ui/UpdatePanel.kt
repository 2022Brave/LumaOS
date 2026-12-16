package com.lumaos.launcher.ui
import android.content.Intent
import androidx.compose.foundation.layout.*
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.ui.Alignment
import androidx.compose.ui.platform.testTag
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import kotlin.math.roundToInt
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

@Composable fun UpdatePanel(controller:OtaController,installBlock:String?,onStopNative:(()->Unit)?=null){
    val context=LocalContext.current
    val updater=controller.updater
    val currentBlock by rememberUpdatedState(installBlock)
    var confirmInstall by remember{mutableStateOf(false)}
    val lifecycle=LocalLifecycleOwner.current.lifecycle
    val scope=rememberCoroutineScope()
    val state by controller.state.collectAsStateWithLifecycle()
    val busy by controller.busy.collectAsStateWithLifecycle()
    fun run(action:suspend()->OtaState){scope.launch{controller.perform{action()}}}
    val animatedProgress by animateFloatAsState(state.fraction?.coerceIn(0f,1f)?:0f,animationSpec=motionSpec(),label="OTA progress")
    Card(Modifier.fillMaxWidth(),shape=MaterialTheme.shapes.extraLarge){
        Column(Modifier.padding(16.dp),verticalArrangement=Arrangement.spacedBy(8.dp)){
            Text("LumaOS updates",style=MaterialTheme.typography.titleLarge)
            Text("Installed: "+BuildConfig.VERSION_NAME,style=MaterialTheme.typography.labelMedium)
            Row(Modifier.fillMaxWidth().padding(vertical=8.dp),verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(14.dp)){
                Box(Modifier.size(76.dp),contentAlignment=Alignment.Center){
                    if(busy&&state.phase!="downloading"||state.phase=="downloading"&&state.fraction==null){
                        CircularProgressIndicator(Modifier.fillMaxSize().padding(4.dp),strokeWidth=4.dp)
                    }else{
                        CircularProgressIndicator(progress={animatedProgress.coerceIn(0f,1f)},modifier=Modifier.fillMaxSize().padding(4.dp),strokeWidth=4.dp)
                        Text(if(state.phase=="downloaded"||state.phase=="verified")"100%" else if(state.phase=="downloading")"${((state.fraction?:0f)*100).roundToInt()}%" else "↓",style=MaterialTheme.typography.titleMedium)
                    }
                }
                Column(Modifier.weight(1f)){
                    AnimatedContent(if(busy&&state.phase!="downloading")"Working…" else when(state.phase){
                        "downloading"->"Downloading";"downloaded"->"Ready to verify";"verified"->"Verified · ready to install";"available"->"Update available";"current"->"Up to date";"error"->"Update needs attention";else->"Software updates"
                    },label="OTA status"){label->Text(label,style=MaterialTheme.typography.titleMedium)}
                    if(state.version.isNotBlank())Text("Release "+state.version,style=MaterialTheme.typography.labelMedium)
                    Text(state.detail.ifBlank{"Check for a newer signed stable release."},style=MaterialTheme.typography.bodySmall)
                }
            }
            when(state.phase){
                "available"->Button(onClick={run{updater.download()}},enabled=!busy&&!BuildConfig.DEBUG){Text("Download update")}
                "downloaded"->Button(onClick={run{
                    updater.installIntent()
                    if(currentBlock==null)confirmInstall=true
                    state.copy(phase="verified",detail="Checksum, package and certificate verified.")
                }},enabled=!busy&&!BuildConfig.DEBUG){Text("Verify and install")}
                "verified"->{
                    Button(onClick={confirmInstall=true},enabled=!busy&&!BuildConfig.DEBUG&&currentBlock==null){Text("Install verified update")}
                    if(currentBlock!=null)Text("Update ready. Install when safely stationary and navigation has ended.",style=MaterialTheme.typography.bodySmall)
                }
                "downloading"->Text("You can leave this screen or turn off the display.",style=MaterialTheme.typography.bodySmall)
                else->OutlinedButton(onClick={run{updater.check()}},enabled=!busy){Text("Check for updates")}
            }
            if(state.phase in listOf("downloading","downloaded","verified","error"))TextButton(onClick={run{confirmInstall=false;updater.cancel();OtaState()}},enabled=!busy){Text("Clear update")}
            if(BuildConfig.DEBUG)Text("Development APK: stable installation disabled.",style=MaterialTheme.typography.bodySmall)
            else {
                installBlock?.let{Text(it,style=MaterialTheme.typography.bodySmall)}
                if(installBlock!=null&&onStopNative!=null)OutlinedButton(onClick=onStopNative){Text("Stop LumaOS navigation")}
                Text("No GPS fix is required. Confirm you are safely stationary before installing.",style=MaterialTheme.typography.bodySmall)
            }
            Text("APK checksum, package, version and pinned certificate must match before Android installation.",style=MaterialTheme.typography.bodySmall)
        }
    }
    if(confirmInstall&&state.phase=="verified")AlertDialog(
        onDismissRequest={confirmInstall=false},
        title={Text("Install verified update?")},
        text={Text(currentBlock?:"Confirm that you are safely stationary and not driving. Android will ask you to approve the installation.")},
        confirmButton={Button(onClick={
            confirmInstall=false
            run{
                // Re-verify at the actual installation request, including checksum and pinned certificate.
                val intent=updater.installIntent()
                if(currentBlock!=null||!lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED)){
                    state.copy(detail=currentBlock?:"Return to LumaOS to install.")
                }else if(!updater.canInstall()){
                    context.startActivity(updater.permissionIntent())
                    state.copy(detail="Allow installation from LumaOS, then return and tap Install verified update.")
                }else{
                    context.startActivity(intent)
                    state.copy(detail="Verified APK. Confirm installation in Android.")
                }
            }
        },enabled=currentBlock==null&&!busy){Text("I am stationary — install")}},
        dismissButton={TextButton(onClick={confirmInstall=false}){Text("Cancel")}}
    )

}
