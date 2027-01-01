package com.lumaos.launcher

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.lumaos.launcher.core.sharedMapsSearch
import com.lumaos.launcher.core.mapsShareUri
import com.lumaos.launcher.core.normalizedSharedDestination
import com.lumaos.launcher.data.resolveSharedMap
import kotlinx.coroutines.launch
import kotlinx.coroutines.CancellationException
import com.lumaos.launcher.ui.LumaTheme

/** User-confirmed share target; accepts text only and never opens an incoming URL. */
class ShareDestinationActivity:ComponentActivity(){
    override fun onCreate(savedInstanceState:Bundle?){
        super.onCreate(savedInstanceState)
        val raw=intent?.getStringExtra(android.content.Intent.EXTRA_TEXT).orEmpty()
        setContent{LumaTheme(0){
            var query by remember{mutableStateOf(sharedMapsSearch(raw).orEmpty())}
            var message by remember{mutableStateOf<String?>(null)}
            var resolving by remember{mutableStateOf(false)}
            val scope=rememberCoroutineScope()
            Surface(Modifier.fillMaxSize()){
                Column(Modifier.padding(24.dp),verticalArrangement=Arrangement.spacedBy(16.dp)){
                    Text("Send to LumaOS",style=MaterialTheme.typography.headlineMedium)
                    Text("Send this destination search to your connected head unit. Review the search there before starting a new route.")
                    OutlinedTextField(query,{query=it.take(180)},label={Text("Destination or place name")},modifier=Modifier.fillMaxWidth())
                    Text("Only an explicit destination is shared. Your existing Google Maps route is not copied.")
                    if(mapsShareUri(raw)!=null)OutlinedButton(enabled=!resolving,onClick={
                        resolving=true
                        scope.launch{
                            try{
                                val result=resolveSharedMap(raw)
                                if(result!=null){query=result;message="Review the destination before sending."}
                                else message="This Google link did not expose a destination. Enter the place manually."
                            }catch(e:CancellationException){throw e}catch(_:Exception){message="Could not resolve this link. Enter the place manually."}
                            finally{resolving=false}
                        }
                    },modifier=Modifier.heightIn(min=48.dp)){Text(if(resolving)"Resolving…" else "Resolve Google Maps link")}
                    if(mapsShareUri(raw)!=null)Text("Resolve contacts Google over HTTPS using the shared link.",style=MaterialTheme.typography.bodySmall)
                    Button(onClick={
                        message=if(PhoneLink.sendDestination(query.trim()))"Destination queued; open Phone Link on the head unit to review." else "Connect this phone to LumaOS using Phone link first."
                    },enabled=normalizedSharedDestination(query)!=null,modifier=Modifier.heightIn(min=56.dp)){Text("Send destination")}
                    message?.let{Text(it)}
                    TextButton(onClick={if(PhoneLink.receiveDestination(query)){startActivity(android.content.Intent(this@ShareDestinationActivity,MainActivity::class.java).putExtra("open_phone_link",true));finish()}},enabled=normalizedSharedDestination(query)!=null){Text("Use on this device")}
                    TextButton(onClick={finish()}){Text("Close")}
                }
            }
        }}
    }
}
