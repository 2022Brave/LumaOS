package com.lumaos.launcher.ui
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.lumaos.launcher.data.OfflineAssets
import kotlinx.coroutines.*

@Composable fun OfflinePanel(enabled:Boolean){
    val context=LocalContext.current
    val assets=remember{OfflineAssets.get(context)}
    val state by assets.state.collectAsStateWithLifecycle()
    val scope=rememberCoroutineScope()
    var busy by remember{mutableStateOf(false)}
    var message by remember{mutableStateOf<String?>(null)}
    val map=rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()){uri->if(uri!=null)scope.launch{
        busy=true;try{assets.importMap(uri);message="Map archive imported."}catch(e:CancellationException){throw e}catch(_:Exception){message="Map import failed. Existing archive retained."}finally{busy=false}
    }}
    val graph=rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()){uri->if(uri!=null)scope.launch{
        busy=true;try{assets.importGraph(uri);message="Road graph imported."}catch(e:CancellationException){throw e}catch(_:Exception){message="Graph import failed. Existing graph retained."}finally{busy=false}
    }}
    Card(Modifier.fillMaxWidth()){
        Column(Modifier.padding(16.dp),verticalArrangement=Arrangement.spacedBy(8.dp)){
            Text("Offline navigation",style=MaterialTheme.typography.titleLarge)
            if(!enabled)Text("Finish the active LumaOS route or calculation before replacing its map or routing data. This is independent of GPS and vehicle speed.",style=MaterialTheme.typography.bodySmall)
            Text("Import your own licensed OpenMapTiles-compatible PMTiles v3 MVT archive. Regional datasets are not bundled.")
            OutlinedButton(onClick={map.launch(arrayOf("*/*"))},enabled=enabled&&!busy&&!state.mapEnabled){Text(if(state.mapPath==null)"Import offline map" else "Replace offline map")}
            Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.SpaceBetween){Text("Use local map");Switch(state.mapEnabled,{assets.useMap(it)},enabled=enabled&&!busy&&state.mapPath!=null)}
            Text("Experimental road graph: prepared directed edges with explicit permitted turns. Not certified for road guidance.")
            OutlinedButton(onClick={graph.launch(arrayOf("application/json","text/plain","application/octet-stream"))},enabled=enabled&&!busy&&!state.graphEnabled){Text("Import experimental graph")}
            Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.SpaceBetween){Text("Offline route calculation");Switch(state.graphEnabled,{assets.useGraph(it)},enabled=enabled&&!busy&&state.graphReady)}
            Text("Offline routing does not use online fallback, live traffic or voice guidance. If no covered route exists it fails explicitly. See offline pack format in repository.",style=MaterialTheme.typography.bodySmall)
            if(busy)LinearProgressIndicator(Modifier.fillMaxWidth())
            message?.let{Text(it)}
        }
    }
}
