package com.lumaos.launcher

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.lumaos.launcher.core.*
import com.lumaos.launcher.data.resolveSharedMap
import com.lumaos.launcher.ui.*
import com.lumaos.launcher.ui.design.LumaAction
import kotlinx.coroutines.launch
import kotlinx.coroutines.CancellationException

/** Retain an explicit share across configuration changes, never persist destination text. */
internal class DestinationShareDraft:ViewModel(){
    val query=mutableStateOf("")
    val requestId=mutableStateOf<String?>(null)
    val message=mutableStateOf<String?>(null)
    private var initialized=false
    fun initialize(raw:String){
        if(initialized)return
        query.value=sharedMapsSearch(raw).orEmpty()
        initialized=true
    }
}

/** User-confirmed share target; accepts text only and never opens an incoming URL. */
class ShareDestinationActivity:ComponentActivity(){
    override fun onCreate(savedInstanceState:Bundle?){
        super.onCreate(savedInstanceState)
        val raw=intent?.getStringExtra(android.content.Intent.EXTRA_TEXT).orEmpty()
        val draft=ViewModelProvider(this)[DestinationShareDraft::class.java]
        draft.initialize(raw)
        setContent{
            val prefs=remember{getSharedPreferences("luma_ui",0)}
            val style=remember{if(!prefs.getBoolean("v4_design_selected",false))ShellStyle.EXPRESSIVE else ShellStyle.entries.firstOrNull{it.name==prefs.getString("shell_style",null)}?:ShellStyle.EXPRESSIVE}
            val palette=remember{prefs.getInt("palette",0).coerceIn(palettes.indices)}
            val mode=remember{ThemeMode.entries.firstOrNull{it.name==prefs.getString("theme_mode",null)}?:ThemeMode.DARK}
            val dark=darkTheme(mode,isSystemInDarkTheme(),java.util.Calendar.getInstance().get(java.util.Calendar.HOUR_OF_DAY))
            LumaTheme(palette,dark,style){
                var query by draft.query
                var message by draft.message
                var requestId by draft.requestId
                var resolving by remember{mutableStateOf(false)}
                val delivery by PhoneLink.destinationDelivery.collectAsStateWithLifecycle()
                val scope=rememberCoroutineScope()
                val valid=normalizedSharedDestination(query)!=null
                Surface(Modifier.fillMaxSize()){
                    Column(Modifier.fillMaxSize().windowInsetsPadding(WindowInsets.safeDrawing).imePadding()
                        .verticalScroll(rememberScrollState()).padding(16.dp),verticalArrangement=Arrangement.spacedBy(12.dp)){
                        Text("Send to LumaOS",style=MaterialTheme.typography.headlineMedium)
                        Text("Share a destination with your connected head unit. Review it there before starting a new route.")
                        OutlinedTextField(query,{
                            query=it.take(180);requestId=null;message=null
                        },label={Text("Destination or place name")},modifier=Modifier.fillMaxWidth(),enabled=!delivery.phase.pending&&!resolving)
                        Text("Your existing Google Maps route is not copied.",style=MaterialTheme.typography.bodySmall)
                        if(mapsShareUri(raw)!=null){
                            LumaAction(if(resolving)"Resolving…" else "Resolve Google Maps link",{
                                resolving=true;requestId=null;message=null
                                scope.launch{
                                    try{
                                        val result=resolveSharedMap(raw)
                                        if(result!=null){query=result;message="Review the destination before sending."}
                                        else message="This Google link did not expose a destination. Enter the place manually."
                                    }catch(e:CancellationException){throw e}catch(_:Exception){message="Could not resolve this link. Enter the place manually."}
                                    finally{resolving=false}
                                }
                            },Modifier.heightIn(min=48.dp),enabled=!resolving&&!delivery.phase.pending)
                            Text("Resolve contacts Google over HTTPS using the shared link.",style=MaterialTheme.typography.bodySmall)
                        }
                        LumaAction(if(delivery.phase.pending)"Waiting for delivery" else "Send destination",{
                            message=null
                            val id=PhoneLink.sendDestinationTracked(query)
                            requestId=id
                            if(id==null)message=if(PhoneLink.destinationDelivery.value.phase.pending)"Another destination is awaiting delivery." else "Connect this phone to LumaOS using Phone Link first."
                        },Modifier.heightIn(min=56.dp).testTag("send-destination"),enabled=valid&&!resolving&&!delivery.phase.pending,primary=true)
                        if(delivery.id!=null&&delivery.id==requestId)DestinationDeliveryFeedback(delivery.phase)
                        else if(delivery.phase.pending)Text("A destination is awaiting delivery.")
                        else if(requestId!=null)Text("This delivery is no longer tracked. Check Phone Link.")
                        message?.let{Text(it)}
                        TextButton(onClick={if(PhoneLink.receiveDestination(query)){startActivity(android.content.Intent(this@ShareDestinationActivity,MainActivity::class.java).putExtra("open_phone_link",true));finish()}},enabled=valid&&!resolving&&!delivery.phase.pending,modifier=Modifier.heightIn(min=48.dp)){Text("Use on this device")}
                        TextButton(onClick={finish()},modifier=Modifier.heightIn(min=48.dp)){Text("Close")}
                    }
                }
            }
        }
    }
}

/** Wording is intentionally limited to the observed transport/inbox outcome. */
@Composable
internal fun DestinationDeliveryFeedback(phase:DestinationDeliveryPhase){
    val label=when(phase){
        DestinationDeliveryPhase.IDLE->return
        DestinationDeliveryPhase.SENDING->"Sending destination…"
        DestinationDeliveryPhase.AWAITING_RECEIPT->"Waiting for head unit receipt."
        DestinationDeliveryPhase.RECEIVED->"Head unit confirmed receipt. Review in Phone Link before starting guidance."
        DestinationDeliveryPhase.REJECTED->"Head unit declined this destination. Check the destination and try again."
        DestinationDeliveryPhase.SENT_WITHOUT_RECEIPT->"Sent to an older LumaOS build. Receipt unavailable; check Phone Link."
        DestinationDeliveryPhase.NOT_CONFIRMED->"Delivery not confirmed. Check Phone Link before retrying."
    }
    Text(label,modifier=Modifier.testTag("destination-delivery-feedback").semantics{liveRegion=LiveRegionMode.Polite},
        style=MaterialTheme.typography.bodyMedium,color=if(phase==DestinationDeliveryPhase.REJECTED)MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurface)
}
