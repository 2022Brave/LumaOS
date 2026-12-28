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
import com.lumaos.launcher.core.BuildEdition
import com.lumaos.launcher.data.*
import kotlinx.coroutines.*

@Composable fun UpdatePanel(controller:OtaController,navigating:Boolean){
    val context=LocalContext.current
    val updater=controller.updater
    val currentNavigation by rememberUpdatedState(navigating)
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
            Text("Installed: ${BuildConfig.VERSION_NAME} · ${BuildEdition.parse(BuildConfig.LUMA_EDITION).label} (code ${BuildConfig.VERSION_CODE})",style=MaterialTheme.typography.labelMedium)
            Row(Modifier.fillMaxWidth().padding(vertical=8.dp),verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(14.dp)){
                Box(Modifier.size(76.dp),contentAlignment=Alignment.Center){
                    if(busy&&state.phase!="downloading"||state.phase=="downloading"&&state.fraction==null){
                        CircularProgressIndicator(Modifier.fillMaxSize().padding(4.dp),strokeWidth=4.dp)
                    }else{
                        CircularProgressIndicator(progress={animatedProgress.coerceIn(0f,1f)},modifier=Modifier.fillMaxSize().padding(4.dp),strokeWidth=4.dp)
                        Text(when(state.phase){"verified","current"->"✓";"error"->"!";"downloaded"->"100%";"downloading"->state.fraction?.let{"${(it*100).toInt()}%"}?:"…";else->"↓"},style=MaterialTheme.typography.titleMedium)
                    }
                }
                Column(Modifier.weight(1f)){
                    // Explicit feedback stages, not animated layout replacement. Keep the heading in one slot.
                    val label=if(busy&&state.phase!="downloading")"Working…" else when(state.phase){
                        "downloading"->state.transferStatus.ifBlank{"Downloading"};"downloaded"->"Ready to verify";"verified"->"Verified · ready to install";"available"->"Update available";"current"->"Up to date";"error"->"Update needs attention";else->"Software updates"
                    }
                    Text(label,style=MaterialTheme.typography.titleMedium)
                    if(state.phase=="verified")Text("Integrity checks passed",color=MaterialTheme.colorScheme.primary,style=MaterialTheme.typography.labelMedium)
                    if(state.version.isNotBlank())Text("Release "+state.version,style=MaterialTheme.typography.labelMedium)
                    if(state.phase=="downloading"&&state.totalBytes>0){
                        val mb=state.receivedBytes/1_000_000.0
                        val total=state.totalBytes/1_000_000.0
                        Text(String.format(java.util.Locale.getDefault(),"%.1f / %.1f MB",mb,total),style=MaterialTheme.typography.labelMedium)
                    }
                    Text(state.detail.ifBlank{"Check for a newer signed stable release."},style=MaterialTheme.typography.bodySmall)
                }
            }
            if(state.releaseNotes.isNotBlank()&&state.phase in listOf("available","downloading","downloaded","verified")){
                SignatureSurface(Modifier.fillMaxWidth()){
                    Column(Modifier.padding(10.dp),verticalArrangement=Arrangement.spacedBy(3.dp)){
                        Text("What's new",style=MaterialTheme.typography.labelMedium,color=MaterialTheme.colorScheme.primary)
                        Text(state.releaseNotes,style=MaterialTheme.typography.bodySmall,maxLines=8)
                    }
                }
            }
            Row(horizontalArrangement=Arrangement.spacedBy(8.dp),verticalAlignment=Alignment.CenterVertically){
                when(state.phase){
                    "available"->Button(onClick={run{updater.download()}},enabled=!busy&&!BuildConfig.DEBUG){Text("Download update")}
                    "downloaded"->Button(onClick={run{
                        updater.installIntent()
                        confirmInstall=true
                        state.copy(phase="verified",detail="Checksum, package and certificate verified.",releaseNotes=state.releaseNotes)
                    }},enabled=!busy&&!BuildConfig.DEBUG){Text("Verify and install")}
                    "verified"->{
                        Button(onClick={confirmInstall=true},enabled=!busy&&!BuildConfig.DEBUG){Text("Install verified update")}
                    }
                    "error"->Button(onClick={run{updater.check()}},enabled=!busy){Text("Retry check")}
                    "downloading"->Text("Continues via Android DownloadManager if you leave or turn off the screen.",style=MaterialTheme.typography.bodySmall,modifier=Modifier.weight(1f))
                    else->OutlinedButton(onClick={run{updater.check()}},enabled=!busy){Text("Check for updates")}
                }
                if(state.phase in listOf("downloading","downloaded","verified","error")){
                    TextButton(onClick={run{confirmInstall=false;updater.cancel();OtaState()}},enabled=!busy){Text("Clear update")}
                }
            }
            if(BuildConfig.DEBUG)Text("Development APK: stable installation disabled.",style=MaterialTheme.typography.bodySmall)
            else {
                Text("Updates are available regardless of GPS or vehicle speed. Installation may restart LumaOS and interrupt guidance.",style=MaterialTheme.typography.bodySmall)
            }
            Text("APK checksum, package, version and pinned certificate must match before Android installation.",style=MaterialTheme.typography.bodySmall)
        }
    }
    if(confirmInstall&&state.phase=="verified")AlertDialog(
        onDismissRequest={confirmInstall=false},
        title={Text("Install verified update?")},
        text={Text(com.lumaos.launcher.core.updateInstallNotice(currentNavigation))},
        confirmButton={Button(onClick={
            confirmInstall=false
            run{
                // Re-verify at the actual installation request, including checksum and pinned certificate.
                val intent=updater.installIntent()
                if(!lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED)){
                    state.copy(detail="Return to LumaOS to install.")
                }else if(!updater.canInstall()){
                    context.startActivity(updater.permissionIntent())
                    state.copy(detail="Allow installation from LumaOS, then return and tap Install verified update.")
                }else{
                    context.startActivity(intent)
                    state.copy(detail="Verified APK. Confirm installation in Android.")
                }
            }
        },enabled=!busy){Text("Install update")}},
        dismissButton={TextButton(onClick={confirmInstall=false}){Text("Cancel")}}
    )

}
