package com.lumaos.launcher.ui

import android.content.SharedPreferences
import androidx.compose.foundation.*
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.graphics.Color
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.animation.core.Animatable
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.dp
import com.lumaos.launcher.LumaViewModel
import com.lumaos.launcher.MediaSnapshot
import com.lumaos.launcher.core.*
import com.lumaos.launcher.ui.design.*
import kotlin.math.roundToInt

fun loadCanvas(prefs:SharedPreferences,portrait:Boolean,style:ShellStyle=ShellStyle.EXPRESSIVE,surface:CanvasSurface=CanvasSurface.MAP):CanvasLayout{
    val preset=CanvasPreset.valueOf(style.name)
    val defaults=CanvasLayout.default(preset,surface,portrait)
    val hasSurface=CanvasWidget.entries.any{prefs.contains(canvasKey(surface,preset,portrait,it)+"x")}
    val hasShared=CanvasWidget.entries.any{prefs.contains("canvas_${style.name}_${portrait}_${it.name}_x")||prefs.contains("canvas_${portrait}_${it.name}_x")}
    val widgets=defaults.widgets.keys.associateWith{w->
        val current=canvasKey(surface,preset,portrait,w)
        val themed="canvas_${style.name}_${portrait}_${w.name}_"
        val legacy="canvas_${portrait}_${w.name}_"
        val k=if(hasSurface)current else if(prefs.contains(themed+"x"))themed else legacy
        val d=defaults.widgets.getValue(w)
        CanvasRect(prefs.getFloat(k+"x",d.x),prefs.getFloat(k+"y",d.y),prefs.getFloat(k+"w",d.width),prefs.getFloat(k+"h",d.height)).sanitized(w)
    }
    val prefix="canvas_${surface.name}_${preset.name}_${portrait}_"
    val hidden=if(surface==CanvasSurface.DRIVE)widgets.keys.filter{w->w!=CanvasWidget.TURN&&prefs.getBoolean(prefix+w.name+"_hidden",w in defaults.hidden)}.toSet() else emptySet()
    val mapViewport=if(surface==CanvasSurface.DRIVE)DriveMapViewport(prefs.getFloat(prefix+"map_width",1f),prefs.getFloat(prefix+"map_height",1f),prefs.getFloat(prefix+"map_x",.5f),prefs.getFloat(prefix+"map_y",0f)).sanitized() else DriveMapViewport()
    val opacity=prefs.getFloat(prefix+"glass_opacity",.84f).takeIf{it.isFinite()}?.coerceIn(.78f,.95f)?:.84f
    val layout=if(widgets.any{(w,r)->w !in hidden&&widgets.any{(other,q)->w!=other&&other !in hidden&&r.intersects(q)}})defaults.copy(mapViewport=mapViewport,glassOpacity=opacity) else CanvasLayout(widgets,hidden,mapViewport,opacity)
    if(!hasSurface&&hasShared)saveCanvas(prefs,portrait,layout,style,surface)
    return layout
}
fun saveCanvas(prefs:SharedPreferences,portrait:Boolean,layout:CanvasLayout,style:ShellStyle=ShellStyle.EXPRESSIVE,surface:CanvasSurface=CanvasSurface.MAP){
    val preset=CanvasPreset.valueOf(style.name)
    prefs.edit().apply{
        layout.widgets.forEach{(w,r)->val k=canvasKey(surface,preset,portrait,w);putFloat(k+"x",r.x);putFloat(k+"y",r.y);putFloat(k+"w",r.width);putFloat(k+"h",r.height);putBoolean(k+"hidden",w in layout.hidden)}
        if(surface==CanvasSurface.DRIVE){
            val prefix="canvas_${surface.name}_${preset.name}_${portrait}_"
            val viewport=layout.mapViewport.sanitized()
            putFloat(prefix+"map_width",viewport.width);putFloat(prefix+"map_height",viewport.height);putFloat(prefix+"map_x",viewport.horizontal);putFloat(prefix+"map_y",viewport.vertical);putFloat(prefix+"glass_opacity",layout.glassOpacity.coerceIn(.78f,.95f))
        }
    }.apply()
}
private fun driveMediaKey(portrait:Boolean,style:ShellStyle)="drive_media_${style.name}_${portrait}"
fun loadDriveMedia(prefs:SharedPreferences,portrait:Boolean,style:ShellStyle):DriveMediaLayout {
    val key=driveMediaKey(portrait,style)
    val placement=runCatching{DriveMediaPlacement.valueOf(prefs.getString(key+"_placement","AUTO")?:"AUTO")}.getOrDefault(DriveMediaPlacement.AUTO)
    val content=runCatching{DriveMediaContent.valueOf(prefs.getString(key+"_content","AUTO")?:"AUTO")}.getOrDefault(DriveMediaContent.AUTO)
    return DriveMediaLayout(placement,prefs.getFloat(key+"_fraction",.35f),content).sanitized()
}
fun saveDriveMedia(prefs:SharedPreferences,portrait:Boolean,style:ShellStyle,layout:DriveMediaLayout){
    val key=driveMediaKey(portrait,style)
    val clean=layout.sanitized()
    prefs.edit().putString(key+"_placement",clean.placement.name).putFloat(key+"_fraction",clean.fraction)
        .putString(key+"_content",clean.content.name).apply()
}
data class DriveTelemetry(val rpm:Float?=null,val coolant:Float?=null,val economy:Double?=null,val historicalCostPerKm:Double?=null)

/** Independent OBD-based readings remain useful without Google Maps. Never pass a
 * route-derived quantity or historic cost rate into the map-unavailable readout. */
internal fun DriveTelemetry.independentReadings(layout:CanvasLayout,driveMode:Boolean):DriveTelemetry{
    if(!driveMode)return DriveTelemetry()
    val engine=layout.isVisible(CanvasWidget.ENGINE)
    val trip=layout.isVisible(CanvasWidget.TRIP)
    return DriveTelemetry(
        rpm=if(engine)rpm?.takeIf{it.isFinite()&&it>=0f}else null,
        coolant=if(engine)coolant?.takeIf{it.isFinite()&&it in -40f..215f}else null,
        economy=if(trip)economy?.takeIf{it.isFinite()&&it>0.0}else null
    )
}


@Composable fun V4MapOverlay(native:LumaViewModel.NativeState,guidance:Guidance?,speed:Float?,onSearch:()->Unit,onStop:()->Unit,onSaved:()->Unit,layout:CanvasLayout,controlsVisible:Boolean,modifier:Modifier=Modifier,externalActive:Boolean=false,driveMode:Boolean=false,rpm:Float?=null,coolant:Float?=null,telemetry:DriveTelemetry=DriveTelemetry(rpm,coolant),onRetry:(()->Unit)?=null,unavailable:BaseMapController?=null,unavailableExtra:@Composable (()->Unit)?=null){
    if(unavailable!=null){
        UnavailableMapInstrument(unavailable,native,guidance,speed,onSearch,onStop,onSaved,layout,controlsVisible,modifier,externalActive,driveMode,telemetry,onRetry,unavailableExtra)
        return
    }
    BoxWithConstraints(modifier.fillMaxSize()){
        val active=native.route!=null||native.busy||native.error!=null||guidance!=null||externalActive
        val c=MaterialTheme.colorScheme
        val style=LocalShellStyle.current
        // Keep the native map's 48dp control rail separate from editable widgets.
        val rail=if(controlsVisible)64.dp else 0.dp
        val canvasW=(maxWidth-rail).coerceAtLeast(1.dp)
        val canvasH=maxHeight
        val fontScale=LocalDensity.current.fontScale.coerceAtLeast(1f)
        val showJourney=native.route!=null&&layout.isVisible(CanvasWidget.JOURNEY)
        val showGauge=(active||driveMode)&&layout.isVisible(CanvasWidget.SPEED)
        val showEngine=driveMode&&layout.isVisible(CanvasWidget.ENGINE)&&(telemetry.rpm!=null||telemetry.coolant!=null)
        val confirmed=native.progress?.takeIf{!native.busy&&confirmedRouteMatch(it)}
        val estimatedRemainingCost=confirmed?.remainingM?.takeIf{it.isFinite()&&it>=0}?.let{m->telemetry.historicalCostPerKm?.let{m/1000.0*it}}?.takeIf{it.isFinite()&&it>=0}
        val showTrip=driveMode&&layout.isVisible(CanvasWidget.TRIP)&&(telemetry.economy!=null||estimatedRemainingCost!=null||confirmed!=null)
        val visible=buildSet{
            if(active)add(CanvasWidget.TURN)
            if(showJourney)add(CanvasWidget.JOURNEY)
            if(showGauge)add(CanvasWidget.SPEED)
            if(showEngine)add(CanvasWidget.ENGINE)
            if(showTrip)add(CanvasWidget.TRIP)
        }
        val minHeights=mapOf(
            CanvasWidget.TURN to (if(externalActive)152f else 120f)*fontScale,
            CanvasWidget.JOURNEY to 100f*fontScale,
            CanvasWidget.SPEED to (if(driveMode)112f else 88f)*fontScale,
            CanvasWidget.ENGINE to 88f*fontScale,CanvasWidget.TRIP to 100f*fontScale
        )
        val minWidths=mapOf(
            CanvasWidget.TURN to (if(externalActive)264f else 248f)*fontScale,
            CanvasWidget.JOURNEY to 240f*fontScale,
            CanvasWidget.SPEED to (if(driveMode)112f else 88f)*fontScale,
            CanvasWidget.ENGINE to 156f*fontScale,CanvasWidget.TRIP to 200f*fontScale
        )
        val fullLayout=layout.fitForDisplay(canvasW.value,canvasH.value,minHeights,minWidths,visible)
        val displayLayout=fullLayout?:layout.fitForDisplay(canvasW.value,canvasH.value,minHeights,minWidths,visible-setOf(CanvasWidget.ENGINE,CanvasWidget.TRIP))
        val compact=displayLayout==null
        val fitted=displayLayout?:layout
        val gaugeSize=if(driveMode)132.dp else 96.dp
        val integratedSpeed=compact&&showJourney&&showGauge&&canvasH<340.dp
        val instrument:@Composable (Modifier)->Unit={m->
            val speedLimit=confirmed?.mappedLimitKmh
            V4Glass(m.background(c.surface.copy(alpha=.96f),lumaTokens().shapes.panel)){
                if(driveMode||style==ShellStyle.RETRO) Box(Modifier.fillMaxSize()){
                    V4Gauge(speed,180f,"km/h",Modifier.fillMaxSize().testTag(if(driveMode)"drive-speed" else "map-speed"))
                    speedLimit?.let{limit->Text("Limit ${limit.toInt()}",Modifier.align(Alignment.TopEnd).padding(6.dp),style=MaterialTheme.typography.labelSmall,color=c.onSurface)}
                }
                else Column(Modifier.fillMaxWidth().padding(8.dp),horizontalAlignment=Alignment.CenterHorizontally){
                    Text(speed?.roundToInt()?.toString()?:"—",style=MaterialTheme.typography.headlineMedium,fontWeight=androidx.compose.ui.text.font.FontWeight.Bold,color=c.primary,maxLines=1)
                    Text("km/h",style=MaterialTheme.typography.labelSmall)
                }
            }
        }
        if(active){
            val turn=fitted.widgets.getValue(CanvasWidget.TURN)
            if(compact) V4Turn(native,guidance,onSearch,onStop,Modifier.align(Alignment.TopStart).padding(start=8.dp,top=8.dp,end=if(controlsVisible)64.dp else 8.dp).fillMaxWidth(),externalActive,onRetry)
            else V4Turn(native,guidance,onSearch,onStop,Modifier.offset(canvasW*turn.x,canvasH*turn.y).width(canvasW*turn.width).height(canvasH*turn.height),externalActive,onRetry)
        }else if(controlsVisible){
            Row(Modifier.align(Alignment.TopStart).padding(start=8.dp,end=64.dp,top=8.dp),horizontalArrangement=Arrangement.spacedBy(8.dp)){
                LumaAction("Find destination",onSearch,Modifier.heightIn(min=56.dp).testTag("v4-find-destination"),primary=true)
                if(canvasW>=320.dp)LumaAction("Saved places",onSaved,Modifier.heightIn(min=56.dp))
            }
            if(canvasW<320.dp)LumaAction("Saved places",onSaved,Modifier.align(Alignment.TopStart).padding(start=8.dp,top=72.dp).heightIn(min=48.dp))
        }
        if(compact){
            if(showJourney)V4Journey(native,Modifier.align(Alignment.BottomStart).padding(start=8.dp,end=rail+8.dp,bottom=8.dp).widthIn(max=560.dp).fillMaxWidth(),showSpeed=integratedSpeed,speed=speed,driveMode=driveMode)
            if(showGauge&&!integratedSpeed){
                val bottom=if(showJourney)100.dp else 8.dp
                val size=minOf(gaugeSize,maxOf(88.dp,canvasH*.34f))
                instrument(Modifier.align(if(style==ShellStyle.RETRO)Alignment.BottomStart else Alignment.BottomEnd).padding(start=8.dp,end=rail+8.dp,bottom=bottom).size(size,if(driveMode)size else 80.dp))
            }
        }else{
            val trip=fitted.widgets.getValue(CanvasWidget.JOURNEY)
            val gauge=fitted.widgets.getValue(CanvasWidget.SPEED)
            if(showJourney)V4Journey(native,Modifier.offset(canvasW*trip.x,canvasH*trip.y).width(canvasW*trip.width).height(canvasH*trip.height))
            if(showGauge)instrument(Modifier.offset(canvasW*gauge.x,canvasH*gauge.y).width(canvasW*gauge.width).height(canvasH*gauge.height))
        }
        // Optional widgets yield to essential navigation on constrained layouts.
        if(fullLayout!=null){
            fun frame(kind:CanvasWidget):Modifier{
                val r=fitted.widgets.getValue(kind)
                return Modifier.offset(canvasW*r.x,canvasH*r.y).size(canvasW*r.width,canvasH*r.height)
            }
            if(showEngine)V4Glass(frame(CanvasWidget.ENGINE).testTag("drive-engine")){
                Row(Modifier.fillMaxSize().padding(8.dp),horizontalArrangement=Arrangement.spacedBy(8.dp),verticalAlignment=Alignment.CenterVertically){
                    telemetry.rpm?.let{V4Metric(it.roundToInt().toString(),"RPM",Modifier.weight(1f))}
                    telemetry.coolant?.let{V4Metric("${it.roundToInt()} °C","Coolant",Modifier.weight(1f))}
                }
            }
            if(showTrip)V4Glass(frame(CanvasWidget.TRIP).testTag("drive-trip")){
                Column(Modifier.fillMaxSize().padding(8.dp),verticalArrangement=Arrangement.Center){
                    confirmed?.let{p->Text(String.format(java.util.Locale.getDefault(),"%.1f km · Route covered",p.alongM/1000.0),style=MaterialTheme.typography.labelMedium,maxLines=1)}
                    telemetry.economy?.let{Text(String.format(java.util.Locale.getDefault(),"%.1f km/L · Live",it),style=MaterialTheme.typography.bodyMedium,maxLines=1)}
                    estimatedRemainingCost?.let{Text(String.format(java.util.Locale.getDefault(),"₹%.0f · Est. remaining fuel",it),style=MaterialTheme.typography.labelMedium,maxLines=1)}
                }
            }
        }
    }
}
/** When Google cannot render, fixed readable regions replace floating map overlays.
 * The underlying ProviderMap slot stays mounted; no fake map or route is rendered.
 * Existing canvas preferences apply again immediately after provider recovery. */
@OptIn(ExperimentalLayoutApi::class)
@Composable private fun UnavailableMapInstrument(
    controller:BaseMapController,native:LumaViewModel.NativeState,guidance:Guidance?,speed:Float?,
    onSearch:()->Unit,onStop:()->Unit,onSaved:()->Unit,layout:CanvasLayout,controlsVisible:Boolean,
    modifier:Modifier,externalActive:Boolean,driveMode:Boolean,telemetry:DriveTelemetry,onRetry:(()->Unit)?,extra:@Composable (()->Unit)?
){
    val c=MaterialTheme.colorScheme
    val active=native.route!=null||native.busy||native.error!=null||guidance!=null||externalActive
    val showSpeed=(active||driveMode)&&layout.isVisible(CanvasWidget.SPEED)
    val showJourney=native.route!=null&&layout.isVisible(CanvasWidget.JOURNEY)
    val independent=telemetry.independentReadings(layout,driveMode)
    BoxWithConstraints(modifier.fillMaxSize().testTag("unavailable-map-instrument")){
        val beside=maxWidth>=340.dp||(maxWidth>=260.dp&&maxHeight<260.dp)
        val gaugeSize=when{
            active||maxHeight<220.dp->96.dp
            beside&&maxWidth>=400.dp->minOf(176.dp,maxHeight*.47f).coerceAtLeast(108.dp)
            maxHeight>=350.dp->148.dp
            else->108.dp
        }
        val broadReadouts=maxWidth>=350.dp&&LocalDensity.current.fontScale<=1.2f
        val gauge:@Composable ()->Unit={
            V4Gauge(speed,180f,"km/h",Modifier.size(gaugeSize)
                .testTag(if(driveMode)"drive-speed" else "map-speed"))
        }
        val message:@Composable ()->Unit={
            Column(Modifier.fillMaxWidth().testTag("google-map-status-panel"),verticalArrangement=Arrangement.spacedBy(4.dp)){
                Text("Google Maps unavailable",style=MaterialTheme.typography.titleMedium,color=c.onSurface)
                Text(controller.availability.message,style=MaterialTheme.typography.bodySmall,color=c.onSurfaceVariant)
                LumaAction("Retry Google Maps",controller::retry,Modifier.heightIn(min=48.dp).testTag("google-map-retry"))
            }
        }
        val actions:@Composable ()->Unit={
            if(!active&&controlsVisible)FlowRow(horizontalArrangement=Arrangement.spacedBy(8.dp),verticalArrangement=Arrangement.spacedBy(4.dp)){
                LumaAction("Find destination",onSearch,Modifier.heightIn(min=48.dp).testTag("v4-find-destination"),primary=true)
                LumaAction("Saved places",onSaved,Modifier.heightIn(min=48.dp))
            }
        }
        Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(8.dp),
            verticalArrangement=Arrangement.spacedBy(8.dp)){
            if(active)V4Turn(native,guidance,onSearch,onStop,Modifier.fillMaxWidth(),externalActive,onRetry)
            if(showJourney)V4Journey(native,Modifier.fillMaxWidth(),showSpeed=showSpeed,speed=speed,driveMode=driveMode)
            if(beside){
                Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.spacedBy(12.dp),verticalAlignment=Alignment.CenterVertically){
                    Column(Modifier.weight(1f),verticalArrangement=Arrangement.spacedBy(8.dp)){message();actions()}
                    if(showSpeed&&!showJourney)gauge()
                }
            }else{
                if(showSpeed&&!showJourney)Box(Modifier.fillMaxWidth(),contentAlignment=Alignment.Center){gauge()}
                message()
                actions()
            }
            extra?.invoke()
            // Navigation and recovery controls lead. Independent fresh readings are
            // below them and never imply that route estimation is available.
            val readings=buildList<Triple<String,String,String>>{
                independent.rpm?.let{add(Triple(it.roundToInt().toString(),"RPM","unavailable-rpm"))}
                independent.coolant?.let{add(Triple("${it.roundToInt()} °C","Coolant","unavailable-coolant"))}
                independent.economy?.let{add(Triple(String.format(java.util.Locale.getDefault(),"%.1f km/L",it),"Live fuel economy","unavailable-economy"))}
            }
            if(readings.isNotEmpty()){
                HorizontalDivider(color=c.outlineVariant)
                if(broadReadouts)Row(Modifier.fillMaxWidth().testTag("unavailable-live-telemetry"),horizontalArrangement=Arrangement.spacedBy(16.dp)){
                    for((value,label,tag) in readings)V4Metric(value,label,Modifier.weight(1f).testTag(tag))
                }else Column(Modifier.fillMaxWidth().testTag("unavailable-live-telemetry"),verticalArrangement=Arrangement.spacedBy(8.dp)){
                    for((value,label,tag) in readings)V4Metric(value,label,Modifier.fillMaxWidth().testTag(tag))
                }
            }
        }
    }
}

/** A reserved media region prevents the transport from covering the map's editable guidance widgets.
 * The native map stays below both regions and is never recreated for media changes. */
@Composable fun V4DriveOverlay(native:LumaViewModel.NativeState,guidance:Guidance?,speed:Float?,onSearch:()->Unit,
    onStop:()->Unit,onSaved:()->Unit,layout:CanvasLayout,controlsVisible:Boolean,media:MediaSnapshot,onMusic:()->Unit,
    modifier:Modifier=Modifier,externalActive:Boolean=false,rpm:Float?=null,coolant:Float?=null,rightHandDrive:Boolean=true,mediaLayout:DriveMediaLayout=DriveMediaLayout(),telemetry:DriveTelemetry=DriveTelemetry(rpm,coolant),onRetry:(()->Unit)?=null,referenceHeight:Float?=null,unavailable:BaseMapController?=null){
    BoxWithConstraints(modifier.fillMaxSize().testTag("v4-drive-overlay")){
        val region=resolveDriveMediaRegion(maxWidth.value,referenceHeight?:maxHeight.value,mediaLayout,rightHandDrive)
        val side=region.side
        val presentation=resolveDriveMediaPresentation(region,maxHeight.value,mediaLayout)
        val map:@Composable (Modifier)->Unit={m->
            V4MapOverlay(native,guidance,speed,onSearch,onStop,onSaved,layout,controlsVisible,m,externalActive,true,rpm,coolant,telemetry,onRetry,unavailable)
        }
        val player:@Composable (Modifier)->Unit={m->
            if(presentation==DriveMediaPresentation.STACKED&&media.packageName!=null){
                Column(m.testTag("drive-media-player"),verticalArrangement=Arrangement.spacedBy(4.dp)){
                    V4Glass(Modifier.fillMaxWidth().heightIn(min=48.dp).clickable(onClick=onMusic).testTag("drive-media-track")){
                        Column(Modifier.padding(8.dp)){
                            Text(media.title.ifBlank{"Now playing"},style=MaterialTheme.typography.titleMedium,maxLines=1,overflow=androidx.compose.ui.text.style.TextOverflow.Ellipsis)
                            Text(media.artist.ifBlank{"Connected audio"},style=MaterialTheme.typography.labelMedium,maxLines=1,overflow=androidx.compose.ui.text.style.TextOverflow.Ellipsis)
                        }
                    }
                    V4DrivePlayer(media,Modifier.fillMaxWidth(),onMusic,inlineTrack=false)
                }
            }else V4DrivePlayer(media,m.testTag("drive-media-player"),onMusic,inlineTrack=presentation==DriveMediaPresentation.INLINE)
        }
        if(side){
            Row(Modifier.fillMaxSize(),horizontalArrangement=Arrangement.spacedBy(8.dp),verticalAlignment=Alignment.Bottom){
                if(!region.right)player(Modifier.width(region.width.dp).padding(bottom=8.dp))
                map(Modifier.weight(1f).fillMaxHeight())
                if(region.right)player(Modifier.width(region.width.dp).padding(bottom=8.dp))
            }
        }else{
            Column(Modifier.fillMaxSize(),verticalArrangement=Arrangement.spacedBy(8.dp),
                horizontalAlignment=if(region.right)Alignment.End else Alignment.Start){
                map(Modifier.weight(1f).fillMaxWidth())
                player(Modifier.padding(horizontal=8.dp).width(region.width.dp))
            }
        }
    }
}

private enum class CanvasInspector(val label:String){LAYOUT("Layout"),WIDGETS("Widgets"),MEDIA("Media")}

/** Parked editor only. One selector exposes actual categories instead of a long card list. */
@Composable private fun CanvasInspectorBar(section:CanvasInspector,onSelect:(CanvasInspector)->Unit,style:ShellStyle,enabled:Boolean){
    val c=MaterialTheme.colorScheme
    val shape=when(style){
        ShellStyle.RETRO->MaterialTheme.shapes.extraSmall
        ShellStyle.EXPRESSIVE->MaterialTheme.shapes.medium
        ShellStyle.GLASS->MaterialTheme.shapes.large
    }
    Row(Modifier.fillMaxWidth().clip(shape)
        .background(if(style==ShellStyle.RETRO)c.surfaceContainerLowest else c.surfaceContainerLow)
        .selectableGroup(),horizontalArrangement=Arrangement.spacedBy(if(style==ShellStyle.EXPRESSIVE)4.dp else 0.dp)){
        CanvasInspector.entries.forEach{item->
            val active=section==item
            val fill=if(style==ShellStyle.EXPRESSIVE&&active)c.primary else Color.Transparent
            val ink=if(style==ShellStyle.EXPRESSIVE&&active)c.onPrimary else if(active)c.primary else c.onSurface
            Box(Modifier.weight(1f).heightIn(min=48.dp)
                .clip(if(style==ShellStyle.EXPRESSIVE)MaterialTheme.shapes.medium else MaterialTheme.shapes.extraSmall)
                .background(fill)
                .selectable(active,enabled=enabled,role=Role.Tab,onClick={onSelect(item)})
                .testTag("canvas-section-${item.name}"),contentAlignment=Alignment.Center){
                Text(if(style==ShellStyle.RETRO)item.label.uppercase() else item.label,
                    color=ink,style=MaterialTheme.typography.labelLarge,modifier=Modifier.padding(horizontal=4.dp,vertical=8.dp))
                if(style!=ShellStyle.EXPRESSIVE&&active)Box(Modifier.align(Alignment.BottomCenter)
                    .fillMaxWidth(if(style==ShellStyle.GLASS).55f else 1f).height(2.dp).background(c.primary))
            }
        }
    }
}
@Composable fun V4CanvasEditor(layout:CanvasLayout,onChange:(CanvasLayout)->Unit,onSave:()->Unit,modifier:Modifier=Modifier,onCancel:()->Unit=onSave,surface:CanvasSurface=CanvasSurface.MAP,portrait:Boolean=false,mediaLayout:DriveMediaLayout=DriveMediaLayout(),onMediaChange:(DriveMediaLayout)->Unit={},rightHandDrive:Boolean=true){
    var mediaDraft by remember(mediaLayout,surface,portrait){mutableStateOf(mediaLayout)}
    var draft by remember(layout,surface,portrait){mutableStateOf(layout)}
    var selected by remember(surface,portrait){mutableStateOf(CanvasWidget.TURN)}
    var section by remember(surface,portrait){mutableStateOf(if(surface==CanvasSurface.DRIVE)CanvasInspector.LAYOUT else CanvasInspector.WIDGETS)}
    var blocked by remember{mutableStateOf(false)}
    var drag by remember(layout,surface,portrait){mutableStateOf<Pair<CanvasWidget,CanvasRect>?>(null)}
    var settle by remember(layout,surface,portrait){mutableStateOf<Pair<CanvasRect,CanvasRect>?>(null)}
    var dropNotice by remember{mutableStateOf<String?>(null)}
    val settleProgress=remember{Animatable(1f)}
    val settleSpec=motionSpec<Float>()
    val settleAllowed=decorativeMotionAllowed()
    LaunchedEffect(settle,settleAllowed){
        if(settle!=null&&settleAllowed){settleProgress.snapTo(0f);settleProgress.animateTo(1f,settleSpec)}
        settle=null
    }
    val widgets=draft.widgets.keys.toList()
    val c=MaterialTheme.colorScheme
    val style=LocalShellStyle.current
    val preset=CanvasPreset.valueOf(style.name)
    val configuration=androidx.compose.ui.platform.LocalConfiguration.current
    val referenceWidth=configuration.screenWidthDp.toFloat().coerceAtLeast(1f)
    val referenceHeight=(configuration.screenHeightDp-72).toFloat().coerceAtLeast(1f)
    val mediaRegion=resolveDriveMediaRegion(referenceWidth,referenceHeight,mediaDraft,rightHandDrive)
    val mediaPresentation=resolveDriveMediaPresentation(mediaRegion,referenceHeight,mediaDraft)
    val widthRange=driveMediaWidthRange(referenceWidth,mediaRegion.side)
    val previewMediaHeight=if(mediaPresentation==DriveMediaPresentation.STACKED)152f else 96f
    val refWidgetW=(referenceWidth-if(surface==CanvasSurface.DRIVE&&mediaRegion.side)mediaRegion.width+8f else 0f).coerceAtLeast(1f)
    val refWidgetH=(referenceHeight-if(surface==CanvasSurface.DRIVE&&!mediaRegion.side)previewMediaHeight+8f else 0f).coerceAtLeast(1f)
    fun applyEdit(kind:CanvasWidget,rect:CanvasRect){
        val next=rect.sanitized(kind)
        val old=draft.widgets.getValue(kind)
        val changed=draft.changed(kind,next)
        blocked=changed==draft&&next!=old
        draft=changed;dropNotice=null
    }
    V4Backdrop(modifier.fillMaxSize().testTag("v4-canvas")){
        Column(Modifier.fillMaxSize().padding(8.dp).testTag("canvas-theme-${style.name}"),verticalArrangement=Arrangement.spacedBy(8.dp)){
        Row(Modifier.fillMaxWidth(),verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(8.dp)){
            Column(Modifier.weight(1f)){
                Text(surface.label+" layout",style=MaterialTheme.typography.titleLarge)
                Text("${if(portrait)"Portrait" else "Landscape"} · edit while parked",style=MaterialTheme.typography.bodySmall)
            }
        }
        BoxWithConstraints(Modifier.weight(1f).fillMaxWidth()){
            val wide=maxWidth>=540.dp&&maxWidth>maxHeight
            val preview:@Composable (Modifier)->Unit={m->
                val shape=lumaTokens().shapes.panel
                val finish=when(style){
                    ShellStyle.RETRO->Modifier.border(1.dp,c.primary.copy(alpha=.55f),shape)
                    ShellStyle.EXPRESSIVE->Modifier
                    ShellStyle.GLASS->Modifier.waterDropFinish(c.primary,LocalV4Glow.current).border(1.dp,c.outlineVariant,shape)
                }
                BoxWithConstraints(m.clip(shape).background(c.surfaceContainerLow).then(finish).testTag("canvas-preview")){
                val showMedia=surface==CanvasSurface.DRIVE
                val playerFraction=(mediaRegion.width/referenceWidth).coerceIn(.1f,1f)
                val playerW=maxWidth*playerFraction
                val playerH=maxHeight*(previewMediaHeight/referenceHeight).coerceIn(.10f,.55f)
                val gapW=maxWidth*(8f/referenceWidth).coerceIn(0f,.10f)
                val gapH=maxHeight*(8f/referenceHeight).coerceIn(0f,.10f)
                val w=if(showMedia&&mediaRegion.side)maxWidth-playerW-gapW else maxWidth
                val h=if(showMedia&&!mediaRegion.side)maxHeight-playerH-gapH else maxHeight
                val mapX=if(showMedia&&mediaRegion.side&&!mediaRegion.right)playerW+gapW else 0.dp
                val density=LocalDensity.current
                val widthPx=with(density){w.toPx()};val heightPx=with(density){h.toPx()}
                if(showMedia){
                    val map=draft.mapViewport.sanitized()
                    val (fitW,fitH)=map.fit(referenceWidth,referenceHeight)
                    val wf=(fitW/referenceWidth).coerceIn(0f,1f);val hf=(fitH/referenceHeight).coerceIn(0f,1f)
                    Box(Modifier.offset(maxWidth*(1f-wf)*map.horizontal,maxHeight*(1f-hf)*map.vertical).size(maxWidth*wf,maxHeight*hf).background(if(style==ShellStyle.RETRO)c.surfaceContainerLowest else if(style==ShellStyle.GLASS)c.surface.copy(alpha=.65f) else c.surfaceContainerHigh),contentAlignment=Alignment.Center){Text(if(style==ShellStyle.RETRO)"MAP" else "Map",color=c.onSurfaceVariant,style=MaterialTheme.typography.labelSmall)}
                }
                Canvas(Modifier.fillMaxSize()){
                    // Full instrument grid in VFD; quieter alignment guides elsewhere, only when useful.
                    val show=style!=ShellStyle.GLASS||drag!=null
                    if(show){
                        val columns=if(style==ShellStyle.RETRO||drag!=null)12 else 4
                        val rows=if(style==ShellStyle.RETRO||drag!=null)8 else 3
                        val ink=if(style==ShellStyle.RETRO)c.primary.copy(alpha=.14f) else c.outlineVariant.copy(alpha=.40f)
                        for(i in 1 until columns)drawLine(ink,Offset(size.width*i/columns,0f),Offset(size.width*i/columns,size.height))
                        for(i in 1 until rows)drawLine(ink,Offset(0f,size.height*i/rows),Offset(size.width,size.height*i/rows))
                    }
                }
                val proposed=drag?.let{(kind,rect)->dropCanvasWidget(draft,kind,snapCanvasRect(rect,kind,refWidgetW,refWidgetH))}
                val finishDrop by rememberUpdatedState<(CanvasWidget,CanvasRect)->Unit>({kind,rect->
                    val snapped=snapCanvasRect(rect,kind,refWidgetW,refWidgetH)
                    val result=dropCanvasWidget(draft,kind,snapped)
                    blocked=result.outcome==CanvasDropOutcome.BLOCKED
                    dropNotice=if(result.outcome==CanvasDropOutcome.SWAPPED)"Widget positions swapped." else null
                    if(result.outcome==CanvasDropOutcome.MOVED||result.outcome==CanvasDropOutcome.SWAPPED){
                        draft=result.layout
                        if(settleAllowed)settle=rect to draft.widgets.getValue(kind)
                    }
                    drag=null
                })
                draft.widgets.filterKeys{draft.isVisible(it)}.forEach{(kind,r)->
                    val active=selected==kind
                    val widgetShape=MaterialTheme.shapes.small
                    val fill=when(style){
                        ShellStyle.RETRO->c.surfaceContainerLowest
                        ShellStyle.EXPRESSIVE->if(active)c.primary else c.surfaceContainerHighest
                        ShellStyle.GLASS->if(active)c.primaryContainer.copy(alpha=.88f) else c.surface.copy(alpha=.82f)
                    }
                    val ink=if(style==ShellStyle.EXPRESSIVE&&active)c.onPrimary else if(style==ShellStyle.RETRO)c.primary else c.onSurface
                    val finish=when(style){
                        ShellStyle.RETRO->Modifier.border(if(active)2.dp else 1.dp,c.primary.copy(alpha=if(active)1f else .6f),widgetShape)
                        ShellStyle.EXPRESSIVE->Modifier
                        ShellStyle.GLASS->Modifier.waterDropFinish(c.primary,LocalV4Glow.current*.6f)
                            .border(if(active)2.dp else 1.dp,if(active)c.primary else c.outlineVariant,widgetShape)
                    }
                    Box(Modifier.offset(mapX+w*r.x,h*r.y).size(w*r.width,h*r.height)
                    .clip(widgetShape).background(fill).then(finish).clickable{selected=kind;section=CanvasInspector.WIDGETS;blocked=false;dropNotice=null}
                    .pointerInput(kind,widthPx,heightPx,layout,surface,portrait){
                        detectDragGestures(onDragStart={selected=kind;blocked=false;dropNotice=null;settle=null;drag=kind to draft.widgets.getValue(kind)},
                            onDragCancel={drag=null},
                            onDragEnd={drag?.takeIf{it.first==kind}?.let{finishDrop(kind,it.second)};drag=null}){event,amount->
                            event.consume()
                            drag?.takeIf{it.first==kind}?.let{(_,rect)->drag=kind to moveCanvasRect(rect,amount.x,amount.y,widthPx,heightPx).sanitized(kind)}
                        }
                    }.testTag("canvas-widget-${kind.name}"),contentAlignment=Alignment.Center){
                    Text(if(style==ShellStyle.RETRO)kind.label.uppercase() else kind.label,color=ink,style=MaterialTheme.typography.labelMedium,maxLines=2,textAlign=androidx.compose.ui.text.style.TextAlign.Center)
                }}
                // A paint-only ghost follows the pointer; committed touch geometry stays fixed until release.
                drag?.let{(_,r)->
                    val color=if(proposed?.outcome==CanvasDropOutcome.BLOCKED)c.error else c.primary
                    Box(Modifier.offset(mapX+w*r.x,h*r.y).size(w*r.width,h*r.height)
                        .background(color.copy(alpha=.20f),MaterialTheme.shapes.small)
                        .border(2.dp,color,MaterialTheme.shapes.small))
                }
                settle?.let{(from,to)->
                    Canvas(Modifier.fillMaxSize()){
                        val progress=settleProgress.value.coerceIn(0f,1f)
                        val x=from.x+(to.x-from.x)*progress;val y=from.y+(to.y-from.y)*progress
                        drawRect(c.primary.copy(alpha=(1f-progress)*.75f),topLeft=Offset(mapX.toPx()+widthPx*x,heightPx*y),
                            size=Size(widthPx*to.width,heightPx*to.height),style=Stroke(2.dp.toPx()))
                    }
                }
                if(showMedia)Box(Modifier.align(if(mediaRegion.right)Alignment.BottomEnd else Alignment.BottomStart)
                    .size(playerW,playerH).clip(MaterialTheme.shapes.small).background(c.primaryContainer)
                    .border(1.dp,c.primary,MaterialTheme.shapes.small).testTag("drive-media-preview"),contentAlignment=Alignment.Center){
                    Column(horizontalAlignment=Alignment.CenterHorizontally){
                        if(mediaPresentation==DriveMediaPresentation.STACKED)Text("Track",color=c.onPrimaryContainer,style=MaterialTheme.typography.labelSmall,maxLines=1)
                        Text(if(mediaPresentation==DriveMediaPresentation.INLINE)"Track  ·  ◀  ▶  ▶|" else "◀   ▶   ▶|",color=c.onPrimaryContainer,style=MaterialTheme.typography.labelMedium,maxLines=1)
                    }
                }
            }}
            val editor:@Composable (Modifier)->Unit={m->Column(m,verticalArrangement=Arrangement.spacedBy(8.dp)){
                if(surface==CanvasSurface.DRIVE)CanvasInspectorBar(section,{section=it},style,drag==null)
                key(section){Column(Modifier.weight(1f).fillMaxWidth().verticalScroll(rememberScrollState())
                    .testTag("canvas-inspector-${section.name}"),verticalArrangement=Arrangement.spacedBy(8.dp)){
                if(surface==CanvasSurface.DRIVE&&section==CanvasInspector.LAYOUT){
                    Text("Layout presets",style=MaterialTheme.typography.titleMedium)
                    val choosePreset:(DrivePreset)->Unit={kind->
                        draft=CanvasLayout.drivePreset(kind,preset,portrait)
                        mediaDraft=when(kind){
                            DrivePreset.MUSIC->DriveMediaLayout(DriveMediaPlacement.BOTTOM,.70f,DriveMediaContent.TRACK)
                            DrivePreset.NAVIGATION,DrivePreset.MINIMAL->DriveMediaLayout(DriveMediaPlacement.AUTO,.35f,DriveMediaContent.CONTROLS)
                            else->DriveMediaLayout()
                        }
                        blocked=false;dropNotice=null
                    }
                    BoxWithConstraints(Modifier.fillMaxWidth()){
                        val pair=maxWidth>=300.dp&&LocalDensity.current.fontScale<=1.3f&&style!=ShellStyle.RETRO
                        Column(verticalArrangement=Arrangement.spacedBy(4.dp)){
                            if(pair)DrivePreset.entries.chunked(2).forEach{group->
                                Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.spacedBy(4.dp)){
                                    group.forEach{kind->LumaAction(kind.label,{choosePreset(kind)},Modifier.weight(1f))}
                                    if(group.size==1)Spacer(Modifier.weight(1f))
                                }
                            }else DrivePreset.entries.forEach{kind->LumaAction(kind.label,{choosePreset(kind)},Modifier.fillMaxWidth())}
                        }
                    }
                    Text("Map viewport",style=MaterialTheme.typography.titleMedium)
                    Text("Width ${(draft.mapViewport.width*100).roundToInt()}%")
                    LumaSlider(draft.mapViewport.width,{draft=draft.copy(mapViewport=draft.mapViewport.copy(width=it).sanitized())},.5f..1f,"Map width",Modifier.fillMaxWidth().testTag("drive-map-width"))
                    Text("Height ${(draft.mapViewport.height*100).roundToInt()}%")
                    LumaSlider(draft.mapViewport.height,{draft=draft.copy(mapViewport=draft.mapViewport.copy(height=it).sanitized())},.5f..1f,"Map height",Modifier.fillMaxWidth().testTag("drive-map-height"))
                    if(draft.mapViewport.width<1f)LumaSlider(draft.mapViewport.horizontal,{draft=draft.copy(mapViewport=draft.mapViewport.copy(horizontal=it).sanitized())},0f..1f,"Map horizontal position",Modifier.fillMaxWidth())
                    if(draft.mapViewport.height<1f)LumaSlider(draft.mapViewport.vertical,{draft=draft.copy(mapViewport=draft.mapViewport.copy(vertical=it).sanitized())},0f..1f,"Map vertical position",Modifier.fillMaxWidth())
                    Text("Map dimensions respect minimum readable size on compact screens.",style=MaterialTheme.typography.bodySmall)
                    if(preset==CanvasPreset.GLASS){
                        Text("Glass opacity ${(draft.glassOpacity*100).roundToInt()}%")
                        LumaSlider(draft.glassOpacity,{draft=draft.copy(glassOpacity=it)},.78f.. .95f,"Glass opacity",Modifier.fillMaxWidth())
                    }
                }
                if(section==CanvasInspector.WIDGETS){
                Text("Select widget",style=MaterialTheme.typography.titleMedium)
                widgets.forEach{w->LumaChoice(w.label,selected==w,{selected=w;blocked=false},Modifier.fillMaxWidth())}
                if(surface==CanvasSurface.DRIVE&&selected!=CanvasWidget.TURN){
                    LumaToggle("Show ${selected.label}",draft.isVisible(selected),{enabled->
                        val next=draft.setVisible(selected,enabled)
                        blocked=enabled&&!next.isVisible(selected);draft=next
                    },Modifier.fillMaxWidth())
                }
                val r=draft.widgets.getValue(selected)
                Text("Width ${(r.width*100).roundToInt()}%")
                LumaSlider(r.width,{applyEdit(selected,r.copy(width=it))},selected.minWidth..selected.maxWidth,"Widget width",Modifier.fillMaxWidth().testTag("canvas-width"))
                Text("Height ${(r.height*100).roundToInt()}%")
                LumaSlider(r.height,{applyEdit(selected,r.copy(height=it))},.18f.. .55f,"Widget height",Modifier.fillMaxWidth().testTag("canvas-height"))
                Text("Position · drag on preview or nudge")
                if(drag!=null)Text("Release to place or swap; cancel preserves the original.",style=MaterialTheme.typography.bodySmall)
                Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.spacedBy(4.dp)){
                    listOf("←" to (-8f/refWidgetW to 0f),"↑" to (0f to -8f/refWidgetH),"↓" to (0f to 8f/refWidgetH),"→" to (8f/refWidgetW to 0f)).forEach{(label,delta)->
                        OutlinedButton(onClick={applyEdit(selected,r.copy(x=r.x+delta.first,y=r.y+delta.second))},
                            modifier=Modifier.weight(1f).heightIn(min=48.dp).semantics{contentDescription=when(label){"←"->"Move left";"↑"->"Move up";"↓"->"Move down";else->"Move right"}},contentPadding=PaddingValues(0.dp)){Text(label)}
                    }
                }
                val swapTargets=widgets.filter{it!=selected&&swapCanvasPositions(draft,selected,it).outcome==CanvasDropOutcome.SWAPPED}
                swapTargets.forEach{other->LumaAction("Swap position with ${other.label}",{
                    draft=swapCanvasPositions(draft,selected,other).layout;blocked=false;dropNotice="Widget positions swapped."
                },Modifier.fillMaxWidth().testTag("canvas-swap-${other.name}"))}
                dropNotice?.let{Text(it,color=c.primary,style=MaterialTheme.typography.bodySmall)}
                if(blocked)Text("Move blocked by another widget. Reposition it or reduce its size.",color=c.error,style=MaterialTheme.typography.bodySmall)
                }
                if(surface==CanvasSurface.DRIVE&&section==CanvasInspector.MEDIA){
                    Text("Drive media",style=MaterialTheme.typography.titleLarge)
                    DriveMediaPlacement.entries.forEach{placement->
                        LumaChoice(placement.label,mediaDraft.placement==placement,{mediaDraft=mediaDraft.copy(placement=placement)},Modifier.fillMaxWidth().testTag("media-placement-${placement.name}"))
                    }
                    Text("Player width · ${mediaRegion.width.roundToInt()} dp")
                    if(widthRange.adjustable)LumaSlider(mediaRegion.width,{mediaDraft=mediaDraft.copy(fraction=widthRange.fraction(it))},
                        widthRange.minimum..widthRange.maximum,"Drive media width",Modifier.fillMaxWidth().testTag("drive-media-width"))
                    else Text("Fixed at minimum usable controls for this viewport.",style=MaterialTheme.typography.bodySmall)
                    Text("Media detail",style=MaterialTheme.typography.titleMedium)
                    DriveMediaContent.entries.forEach{content->
                        LumaChoice(content.label,mediaDraft.content==content,{mediaDraft=mediaDraft.copy(content=content)},Modifier.fillMaxWidth().testTag("media-content-${content.name}"))
                    }
                    Text("Preview: ${mediaPresentation.label}. Left/right moves to the bottom on narrow displays. Track info yields to the map and large transport controls on short screens. Optional engine and trip widgets appear only with supported readings and sufficient space.",style=MaterialTheme.typography.bodySmall)
                }
                Text("Changes apply only to this screen, theme and orientation. On smaller displays LumaOS may safely enlarge widgets or use a compact layout.",style=MaterialTheme.typography.bodySmall)
                }}
            }}
            if(wide)Row(Modifier.fillMaxSize(),horizontalArrangement=Arrangement.spacedBy(16.dp)){preview(Modifier.weight(1.4f).fillMaxHeight());editor(Modifier.weight(1f).fillMaxHeight())}
            else Column(Modifier.fillMaxSize(),verticalArrangement=Arrangement.spacedBy(8.dp)){preview(Modifier.fillMaxWidth().weight(.85f));editor(Modifier.fillMaxWidth().weight(1.15f))}
        }
        Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.SpaceBetween,verticalAlignment=Alignment.CenterVertically){
            TextButton(onClick={draft=CanvasLayout.default(preset,surface,portrait);mediaDraft=DriveMediaLayout();blocked=false;drag=null;settle=null;dropNotice=null},modifier=Modifier.heightIn(min=48.dp)){Text("Reset")}
            TextButton(onClick=onCancel,modifier=Modifier.heightIn(min=48.dp)){Text("Cancel")}
            LumaAction("Save layout",{onChange(draft);if(surface==CanvasSurface.DRIVE)onMediaChange(mediaDraft);onSave()},enabled=drag==null,primary=true)
        }
        }
    }
}
