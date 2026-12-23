package com.lumaos.launcher.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.lumaos.launcher.LumaViewModel
import com.lumaos.launcher.core.*
import kotlin.math.roundToInt

/** A truthful, compact representation shared by every non-map destination.
 * External sessions contain notification guidance only; they never invent route geometry or ETA. */
internal data class GuidanceCapsuleContent(
    val visible:Boolean,
    val title:String="",
    val detail:String="",
    val manoeuvre:ManoeuvreGlyph=ManoeuvreGlyph.UNKNOWN,
    val turnDistanceM:Double?=null,
    val remainingM:Double?=null,
    val remainingS:Double?=null,
    val external:Boolean=false,
    val externalTelemetry:ExternalTelemetry=ExternalTelemetry()
)

internal fun guidanceCapsuleContent(
    native:LumaViewModel.NativeState,
    guidance:Guidance?,
    externalActive:Boolean
):GuidanceCapsuleContent{
    if(externalActive){
        return GuidanceCapsuleContent(
            visible=true,
            title=guidance?.title?:"Selected source not reporting guidance",
            detail=guidance?.detail?.takeIf{it.isNotBlank()}
                ?:guidance?.provider?.let{"${it.label} · instructions only"}
                ?:"External navigation active",
            manoeuvre=guidance?.let(::externalManoeuvreGlyph)?:ManoeuvreGlyph.UNKNOWN,
            external=true,
            externalTelemetry=guidance?.let(::parseExternalTelemetry)?:ExternalTelemetry()
        )
    }
    val hasRoute=native.route!=null||native.busy
    if(!hasRoute)return GuidanceCapsuleContent(false)
    val p=native.progress
    val reliable=p?.takeIf{!native.busy&&confirmedRouteMatch(it)&&!it.arrived}
    val title=when{
        native.busy->if(native.route!=null)"Recalculating route…" else "Calculating route…"
        p?.arrived==true->"Arrived"
        p?.gpsLost==true->"GPS unavailable — guidance paused"
        p?.offRoute==true->"Off route — recalculating when possible"
        p?.matchAmbiguous==true->"Confirming road position"
        reliable?.turnDistanceM!=null->reliable.nextInstruction
        else->"Waiting for route match"
    }
    return GuidanceCapsuleContent(
        visible=true,
        title=title,
        detail=native.error.orEmpty(),
        manoeuvre=if(reliable?.turnDistanceM!=null)progressManoeuvre(reliable) else if(p?.arrived==true)ManoeuvreGlyph.ARRIVAL else ManoeuvreGlyph.UNKNOWN,
        turnDistanceM=reliable?.turnDistanceM,
        remainingM=reliable?.remainingM,
        remainingS=reliable?.remainingS
    )
}

@Composable
internal fun PersistentGuidanceCapsule(
    native:LumaViewModel.NativeState,
    guidance:Guidance?,
    externalActive:Boolean,
    onOpenMap:()->Unit,
    modifier:Modifier=Modifier,
    activeProviders:Set<Provider> = emptySet(),
    onSelectProvider:((Provider?)->Unit)?=null
){
    val content=guidanceCapsuleContent(native,guidance,externalActive)
    if(!content.visible)return
    val switchTarget=if(externalActive&&guidance==null)activeProviders.firstOrNull() else null
    SignatureSurface(modifier.testTag("persistent-guidance").clickable(role=Role.Button,onClick=onOpenMap)){
        BoxWithConstraints(Modifier.fillMaxWidth().heightIn(min=64.dp,max=80.dp).padding(horizontal=10.dp,vertical=6.dp)){
            val roomy=maxWidth>=520.dp
            Row(Modifier.fillMaxSize(),verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(8.dp)){
                Surface(
                    modifier=Modifier.size(48.dp),
                    shape=RoundedCornerShape(14.dp),
                    color=MaterialTheme.colorScheme.primaryContainer
                ){
                    Box(contentAlignment=Alignment.Center){
                        if(content.manoeuvre!=ManoeuvreGlyph.UNKNOWN)ManoeuvreIcon(content.manoeuvre)
                        else Text(if(content.external)"EXT" else "GPS",style=MaterialTheme.typography.labelSmall,color=MaterialTheme.colorScheme.onPrimaryContainer)
                    }
                }
                Column(Modifier.weight(1f),verticalArrangement=Arrangement.Center){
                    Row(verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(6.dp)){
                        content.turnDistanceM?.let{Text(capsuleDistanceLabel(it),style=MaterialTheme.typography.titleMedium,color=MaterialTheme.colorScheme.primary,maxLines=1)}
                        Text(content.title,modifier=Modifier.weight(1f),style=MaterialTheme.typography.titleMedium,maxLines=1,overflow=TextOverflow.Ellipsis)
                    }
                    val summary=when{
                        content.external->{
                            val eta=content.externalTelemetry.etaLabel?.takeIf{!roomy&&!content.detail.contains(it,ignoreCase=true)}
                            listOfNotNull(content.detail.takeIf{it.isNotBlank()},eta?.let{"ETA $it"}).joinToString(" · ")
                        }
                        content.remainingM!=null&&content.remainingS!=null->capsuleDistanceLabel(content.remainingM)+" · "+(content.remainingS/60.0).roundToInt()+" min remaining"
                        else->content.detail
                    }
                    if(summary.isNotBlank())Text(summary,style=MaterialTheme.typography.labelMedium,color=MaterialTheme.colorScheme.onSurfaceVariant,maxLines=1,overflow=TextOverflow.Ellipsis)
                }
                if(switchTarget!=null&&onSelectProvider!=null){
                    FilledTonalButton(onClick={onSelectProvider(null)},contentPadding=PaddingValues(horizontal=10.dp,vertical=4.dp)){
                        Text("Use ${switchTarget.label.substringBefore(' ')}",maxLines=1)
                    }
                }else if(roomy&&content.remainingS!=null){
                    Column(horizontalAlignment=Alignment.End){
                        Text(capsuleArrivalLabel(content.remainingS),style=MaterialTheme.typography.titleMedium,maxLines=1)
                        Text("estimated arrival",style=MaterialTheme.typography.labelSmall,color=MaterialTheme.colorScheme.onSurfaceVariant,maxLines=1)
                    }
                }else if(roomy&&content.external&&!content.externalTelemetry.etaLabel.isNullOrBlank()){
                    Column(horizontalAlignment=Alignment.End){
                        Text(content.externalTelemetry.etaLabel.orEmpty(),style=MaterialTheme.typography.titleMedium,maxLines=1)
                        Text(content.externalTelemetry.durationLabel?:"provider ETA",style=MaterialTheme.typography.labelSmall,color=MaterialTheme.colorScheme.onSurfaceVariant,maxLines=1)
                    }
                }
            }
        }
    }
}

private fun capsuleDistanceLabel(m:Double)=if(m>=1000)String.format(java.util.Locale.getDefault(),"%.1f km",m/1000) else "${m.roundToInt()} m"
private fun capsuleArrivalLabel(seconds:Double):String=java.text.DateFormat.getTimeInstance(java.text.DateFormat.SHORT)
    .format(java.util.Date(System.currentTimeMillis()+(seconds*1000).toLong()))
