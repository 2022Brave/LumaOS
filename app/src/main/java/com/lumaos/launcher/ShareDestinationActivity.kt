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
import com.lumaos.launcher.ui.LumaTheme

/** User-confirmed share target; accepts text only and never opens an incoming URL. */
class ShareDestinationActivity:ComponentActivity(){
    override fun onCreate(savedInstanceState:Bundle?){
        super.onCreate(savedInstanceState)
        val raw=intent?.getStringExtra(android.content.Intent.EXTRA_TEXT).orEmpty()
        setContent{LumaTheme(0){
            var query by remember{mutableStateOf(sharedMapsSearch(raw).orEmpty())}
            var message by remember{mutableStateOf<String?>(null)}
            Surface(Modifier.fillMaxSize()){
                Column(Modifier.padding(24.dp),verticalArrangement=Arrangement.spacedBy(16.dp)){
                    Text("Send to LumaOS",style=MaterialTheme.typography.headlineMedium)
                    Text("Send this destination search to your connected head unit. Review the search there before starting a new route.")
                    OutlinedTextField(query,{query=it.take(180)},label={Text("Destination or place name")},modifier=Modifier.fillMaxWidth())
                    Text("Short Google Maps links may need a place name entered here. The existing Google Maps route is not copied.")
                    Button(onClick={
                        message=if(PhoneLink.sendDestination(query.trim()))"Sent to head unit" else "Connect this phone to LumaOS using Phone link first."
                    },enabled=query.trim().length>=3,modifier=Modifier.heightIn(min=56.dp)){Text("Send destination")}
                    message?.let{Text(it)}
                    TextButton(onClick={finish()}){Text("Close")}
                }
            }
        }}
    }
}
