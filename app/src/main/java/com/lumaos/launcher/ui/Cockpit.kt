package com.lumaos.launcher.ui
import androidx.compose.foundation.*
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.gestures.draggable
import androidx.compose.foundation.gestures.rememberDraggableState
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.lumaos.launcher.LumaViewModel
import com.lumaos.launcher.MediaSnapshot
import com.lumaos.launcher.core.*
import kotlin.math.roundToInt

@Composable
fun CockpitScreen(
    config:CockpitConfig,fix:Fix?,native:LumaViewModel.NativeState,guidance:Guidance?,media:MediaSnapshot,dashboard:DashboardSettings,dashboardInfo:DashboardInfo,
    canEdit:Boolean,editEnabled:Boolean,onChange:(CockpitConfig)->Unit,onCustomize:()->Unit,onFinishEdit:()->Unit,onSearch:()->Unit,onMap:()->Unit,
    onMusic:()->Unit,onStop:()->Unit,onPermission:()->Unit,onLocation:()->Unit,onPin:(Coordinates)->Unit,
    onPit:()->Unit,original:Destination?,onResume:()->Unit,recovery:Destination?,onRecover:()->Unit,
    onDiscard:()->Unit,pinnedName:String?,onPinned:()->Unit,modifier:Modifier=Modifier,onVisualSetup:()->Unit=onCustomize,onControls:()->Unit=onVisualSetup,sharedMap:(@Composable (Modifier)->Unit)?=null,externalActive:Boolean=guidance!=null
){
    val rich=LocalMotionBudget.current.continuous
    // Move the same composition between row/column parents instead of destroying the map.
    val paneState=rememberSaveableStateHolder()
    val latestFix by rememberUpdatedState(fix)
    val latestRoute by rememberUpdatedState(native.route)
    val latestPin by rememberUpdatedState(onPin)
    val latestMedia by rememberUpdatedState(media)
    val latestStyle by rememberUpdatedState(config.music)
    val latestRich by rememberUpdatedState(rich)
    val latestPermission by rememberUpdatedState(onPermission)
    val localMap=remember{movableContentOf<Modifier>{m->paneState.SaveableStateProvider("cockpit-map"){LiveMap(latestFix,latestRoute,m,onPin=latestPin)}}}
    val retainedMap=sharedMap?:localMap
    val retainedMedia=remember{movableContentOf<Modifier,Boolean>{m,compact->paneState.SaveableStateProvider("cockpit-media"){MusicPanel(latestMedia,latestStyle,latestRich,compact,latestPermission,m.orientationReflow(horizontal=false))}}}
    CompositionLocalProvider(LocalJoinedCockpit provides true){
    BoxWithConstraints(modifier.fillMaxSize().background(MaterialTheme.colorScheme.surfaceContainer)){
        val availableHeight=maxHeight
        val geometry=cockpitGeometry(maxWidth.value,availableHeight.value)
        val instrumentWeight=instrumentFraction(maxWidth.value)
        val short=geometry==CockpitGeometry.COMPACT_WIDE
        val wide=geometry!=CockpitGeometry.PORTRAIT
        val speed=dashboard.corrected(fix?.speedKmh)
        var localFraction by remember(config.mapFraction){mutableFloatStateOf(config.mapFraction)}
        val widthPx=with(LocalDensity.current){maxWidth.toPx()}.coerceAtLeast(1f)
        val nav: @Composable () -> Unit = {
            NavigationIsland(native,guidance,onSearch,onStop,onPit,original,onResume,compact=true,externalActive=externalActive)
        }
        val speedTile: @Composable (Modifier) -> Unit = {m->SignatureSpeed(speed,dashboardInfo.overspeed,m)}
        val mediaTile: @Composable (Modifier) -> Unit = {m->retainedMedia(m.testTag("cockpit-music-panel"),true)}
        // Protect only the edge with interactive content. Map canvases keep the full available width.
        val panel=MaterialTheme.colorScheme.surfaceContainer
        val safeStart=Modifier.background(panel).windowInsetsPadding(WindowInsets.displayCutout.only(WindowInsetsSides.Start))
        val safeEnd=Modifier.background(panel).windowInsetsPadding(WindowInsets.displayCutout.only(WindowInsetsSides.End))
        val safeBoth=Modifier.background(panel).windowInsetsPadding(WindowInsets.displayCutout.only(WindowInsetsSides.Horizontal))
        Column(Modifier.fillMaxSize(),verticalArrangement=Arrangement.spacedBy(2.dp)){
            // Only show an editing affordance while resizing; layout and style live in Settings.
            if(editEnabled)Row(Modifier.fillMaxWidth().then(safeBoth),horizontalArrangement=Arrangement.End){TextButton(onClick=onFinishEdit){Text("Done resizing")}}
            if(dashboardInfo.overspeed)Text("Personal speed threshold exceeded: ${dashboard.warningKmh} km/h",modifier=safeBoth,style=MaterialTheme.typography.labelMedium,color=MaterialTheme.colorScheme.error)
            if(recovery!=null&&native.route==null&&!native.busy){
                Row(Modifier.fillMaxWidth().then(safeBoth),verticalAlignment=Alignment.CenterVertically){
                    Text("Resume "+recovery.name,modifier=Modifier.weight(1f),maxLines=1,overflow=TextOverflow.Ellipsis)
                    TextButton(onClick=onRecover,enabled=fix!=null){Text("Resume")}
                    TextButton(onClick=onDiscard){Text("Discard")}
                }
            }
            when(config.layout){
                CockpitLayout.MAP->{Box(Modifier.fillMaxWidth().then(safeBoth)){nav()};Box(Modifier.weight(1f).fillMaxWidth()){retainedMap(Modifier.fillMaxSize())}}
                CockpitLayout.MUSIC->{Box(Modifier.fillMaxWidth().then(safeBoth)){nav()};Box(Modifier.weight(1f).fillMaxWidth().then(safeBoth)){retainedMedia(Modifier.fillMaxSize(),false)}}
                CockpitLayout.INSTRUMENTS->{Box(Modifier.fillMaxWidth().then(safeBoth)){nav()};InstrumentPanel(fix,native,Modifier.weight(1f).fillMaxWidth().then(safeBoth),dashboard,dashboardInfo.overspeed)}
                CockpitLayout.SPLIT->{
                    if(config.family!=VisualFamily.SIGNATURE){
                        FamilyCockpit(config.family,geometry,native,speed,dashboardInfo.overspeed,nav,{m->retainedMap(m)},mediaTile,pinnedName,onPinned,Modifier.weight(1f).fillMaxWidth())
                    }else if(geometry==CockpitGeometry.WIDE){
                        Row(Modifier.weight(1f).fillMaxWidth(),horizontalArrangement=Arrangement.spacedBy(2.dp)){
                            Column(Modifier.weight(instrumentWeight).fillMaxHeight().then(safeStart),verticalArrangement=Arrangement.spacedBy(2.dp)){
                                nav()
                                speedTile(Modifier.weight(1f).fillMaxWidth())
                                if(native.route!=null)CompactJourney(native,Modifier.fillMaxWidth().heightIn(min=48.dp,max=72.dp).height(64.dp))
                                if(pinnedName!=null&&native.route==null&&guidance==null)TextButton(onClick=onPinned){Text("★ "+pinnedName,maxLines=1,overflow=TextOverflow.Ellipsis)}
                            }
                            val split=((localFraction-.50f)/.23f).coerceIn(0f,1f)
                            val musicWeight=.27f-split*.09f
                            val mapWeight=1f-instrumentWeight-musicWeight
                            if(config.mapFirst)Box(Modifier.weight(mapWeight).fillMaxHeight()){retainedMap(Modifier.fillMaxSize())}
                            else Column(Modifier.weight(musicWeight).fillMaxHeight(),verticalArrangement=Arrangement.spacedBy(2.dp)){mediaTile(Modifier.weight(1f).fillMaxWidth())}
                            if(editEnabled)Box(Modifier.width(24.dp).fillMaxHeight().draggable(rememberDraggableState{delta->localFraction=(localFraction+(if(config.mapFirst)delta else -delta)/widthPx).coerceIn(.50f,.73f)},Orientation.Horizontal,onDragStopped={onChange(config.copy(mapFraction=localFraction))}),contentAlignment=Alignment.Center){Surface(Modifier.width(4.dp).height(44.dp),shape=RoundedCornerShape(4.dp),color=MaterialTheme.colorScheme.primary){}}
                            if(config.mapFirst)Column(Modifier.weight(musicWeight).fillMaxHeight().then(safeEnd),verticalArrangement=Arrangement.spacedBy(2.dp)){mediaTile(Modifier.weight(1f).fillMaxWidth())}
                            else Box(Modifier.weight(mapWeight).fillMaxHeight()){retainedMap(Modifier.fillMaxSize())}
                        }
                    }else if(wide){
                        Row(Modifier.weight(1f).fillMaxWidth(),horizontalArrangement=Arrangement.spacedBy(2.dp)){
                            val mapWeight=compactMapFraction(localFraction)
                            val mapPane: @Composable () -> Unit = {Box(Modifier.fillMaxSize()){retainedMap(Modifier.fillMaxSize())}}
                            val infoPane: @Composable () -> Unit = {
                                Column(Modifier.fillMaxSize().then(if(config.mapFirst)safeEnd else safeStart),verticalArrangement=Arrangement.spacedBy(4.dp)){
                                    nav()
                                    Row(Modifier.fillMaxWidth().height((availableHeight*.30f).coerceIn(64.dp,112.dp)),horizontalArrangement=Arrangement.spacedBy(5.dp)){
                                        speedTile(Modifier.weight(if(native.route!=null).52f else 1f).fillMaxHeight())
                                        if(native.route!=null)CompactJourney(native,Modifier.weight(.48f).fillMaxHeight())
                                    }
                                    mediaTile(Modifier.fillMaxWidth().weight(1f))
                                }
                            }
                            Box(Modifier.weight(if(config.mapFirst)mapWeight else 1-mapWeight).fillMaxHeight()){if(config.mapFirst)mapPane()else infoPane()}
                            if(editEnabled)Box(Modifier.width(24.dp).fillMaxHeight().draggable(rememberDraggableState{delta->localFraction=(localFraction+(if(config.mapFirst)delta else -delta)/widthPx).coerceIn(.50f,.73f)},Orientation.Horizontal,onDragStopped={onChange(config.copy(mapFraction=localFraction))}),contentAlignment=Alignment.Center){Surface(Modifier.width(4.dp).height(40.dp),shape=RoundedCornerShape(4.dp),color=MaterialTheme.colorScheme.primary){}}
                            Box(Modifier.weight(if(config.mapFirst)1-mapWeight else mapWeight).fillMaxHeight()){if(config.mapFirst)infoPane()else mapPane()}
                        }
                    }else{
                        Row(Modifier.fillMaxWidth().then(safeBoth).heightIn(min=72.dp),horizontalArrangement=Arrangement.spacedBy(2.dp),verticalAlignment=Alignment.CenterVertically){
                            speedTile(Modifier.width(96.dp).height(80.dp))
                            Column(Modifier.weight(1f)){nav()}
                        }
                        Box(Modifier.weight(1f).fillMaxWidth()){retainedMap(Modifier.fillMaxSize())}
                        if(native.route!=null)CompactJourney(native,Modifier.fillMaxWidth().then(safeBoth).height(46.dp))
                        mediaTile(Modifier.fillMaxWidth().then(safeBoth).height(cockpitMediaHeight(availableHeight.value).dp))
                    }
                }
            }

        }
    }
    }
}
@Composable internal fun SignatureSpeed(speed:Float?,warning:Boolean,modifier:Modifier=Modifier){
    val accent=if(warning)MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary
    val track=MaterialTheme.colorScheme.outlineVariant
    val reading=speed?.takeIf{it.isFinite()&&it>=0f}
    val arc by animateFloatAsState((reading?:0f).div(180f).coerceIn(0f,1f),animationSpec=motionSpec(),label="Speed arc")
    SignatureSurface(modifier){
        BoxWithConstraints(Modifier.fillMaxSize(),contentAlignment=Alignment.Center){
            val tileHeight=maxHeight
            val tileWidth=maxWidth
            if(tileHeight>=92.dp&&tileWidth>=96.dp){
                Canvas(Modifier.fillMaxSize().padding(8.dp)){
                    val d=size.minDimension*.86f
                    val top=androidx.compose.ui.geometry.Offset((size.width-d)/2,(size.height-d)/2)
                    val bounds=androidx.compose.ui.geometry.Size(d,d)
                    val width=if(d>140.dp.toPx())9.dp.toPx() else 6.dp.toPx()
                    val cap=androidx.compose.ui.graphics.StrokeCap.Round
                    val highlight=androidx.compose.ui.graphics.lerp(accent,androidx.compose.ui.graphics.Color.White,.40f)
                    drawArc(track,145f,250f,false,top,bounds,style=Stroke(width,cap=cap))
                    val center=androidx.compose.ui.geometry.Offset(size.width/2,size.height/2)
                    val radius=d/2
                    for(i in 0..18){
                        val angle=(145.0+250.0*i/18)*Math.PI/180
                        val dx=kotlin.math.cos(angle).toFloat();val dy=kotlin.math.sin(angle).toFloat()
                        val inner=radius*(if(i%3==0).71f else .80f)
                        val outer=radius*.88f
                        drawLine(track.copy(alpha=if(i%3==0)1f else .65f),
                            androidx.compose.ui.geometry.Offset(center.x+dx*inner,center.y+dy*inner),
                            androidx.compose.ui.geometry.Offset(center.x+dx*outer,center.y+dy*outer),
                            strokeWidth=if(i%3==0)2.dp.toPx()else 1.dp.toPx(),cap=cap)
                    }
                    if(reading!=null&&arc>0f){
                        drawArc(accent.copy(alpha=.14f),145f,250f*arc,false,top,bounds,style=Stroke(width+5.dp.toPx(),cap=cap))
                        drawArc(brush=androidx.compose.ui.graphics.Brush.linearGradient(listOf(accent,highlight),start=androidx.compose.ui.geometry.Offset(0f,size.height),end=androidx.compose.ui.geometry.Offset(size.width,0f)),startAngle=145f,sweepAngle=250f*arc,useCenter=false,topLeft=top,size=bounds,style=Stroke(width,cap=cap))
                    }
                }
            }
            Column(horizontalAlignment=Alignment.CenterHorizontally){
                Text(reading?.roundToInt()?.toString()?:"—",style=if(tileHeight>=110.dp&&tileWidth>=125.dp)MaterialTheme.typography.displayLarge else MaterialTheme.typography.headlineMedium,fontWeight=androidx.compose.ui.text.font.FontWeight.SemiBold,color=if(warning)accent else MaterialTheme.colorScheme.onSurface,maxLines=1)
                Text("km/h",style=MaterialTheme.typography.labelSmall,color=MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    }
}
@Composable internal fun CompactJourney(native:LumaViewModel.NativeState,modifier:Modifier=Modifier){
    val p=native.progress
    val valid=!native.busy&&p!=null&&confirmedRouteMatch(p)
    val seconds=if(valid)p?.remainingS else null
    val dist=if(valid)p?.remainingM else null
    val arrival=seconds?.let{java.text.DateFormat.getTimeInstance(java.text.DateFormat.SHORT).format(java.util.Date(System.currentTimeMillis()+(it*1000).toLong()))}
    SignatureSurface(modifier){
        BoxWithConstraints(Modifier.fillMaxSize().padding(horizontal=6.dp,vertical=3.dp)){
            val metrics=listOf("Remain" to (seconds?.let{"${(it/60).roundToInt()}m"}?:"—"),"Distance" to (dist?.let(::distanceLabel)?:"—"),"Arrival" to (arrival?:"—"))
            if(maxWidth<220.dp&&maxHeight>=52.dp){
                val metricStyle=if(maxHeight>=82.dp)MaterialTheme.typography.titleSmall else MaterialTheme.typography.labelMedium
                Column(Modifier.fillMaxSize(),verticalArrangement=Arrangement.SpaceEvenly){
                    metrics.forEach{(label,value)->
                        Row(Modifier.fillMaxWidth(),verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(4.dp)){
                            Text(label,Modifier.weight(1f),style=MaterialTheme.typography.labelSmall,maxLines=1,overflow=TextOverflow.Ellipsis)
                            Text(value,style=metricStyle,color=MaterialTheme.colorScheme.onSurface,maxLines=1,overflow=TextOverflow.Ellipsis)
                        }
                    }
                }
            }else{
                val valueStyle=if(maxHeight>=72.dp&&maxWidth>=240.dp)MaterialTheme.typography.titleLarge else MaterialTheme.typography.labelLarge
                Row(Modifier.fillMaxSize(),verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(3.dp)){
                    metrics.forEach{(label,value)->
                        Column(Modifier.weight(1f),horizontalAlignment=Alignment.CenterHorizontally){
                            Text(value,style=valueStyle,maxLines=1,overflow=TextOverflow.Ellipsis)
                            Text(label,style=MaterialTheme.typography.labelSmall,color=MaterialTheme.colorScheme.onSurfaceVariant,maxLines=1,overflow=TextOverflow.Ellipsis)
                        }
                    }
                }
            }
            val length=native.route?.lengthM
            if(valid&&length!=null&&p!=null){
                val accent=MaterialTheme.colorScheme.primary
                Canvas(Modifier.align(Alignment.BottomCenter).fillMaxWidth().height(2.dp)){
                    drawRect(accent.copy(alpha=.16f))
                    drawRect(accent,size=size.copy(width=size.width*(p.alongM/length).coerceIn(0.0,1.0).toFloat()))
                }
            }
        }
    }
}

@Composable fun NavigationIsland(native:LumaViewModel.NativeState,guidance:Guidance?,onSearch:()->Unit,onStop:()->Unit,onPit:()->Unit,original:Destination?,onResume:()->Unit,compact:Boolean=false,externalActive:Boolean=guidance!=null){
    val p=native.progress.takeUnless{externalActive}
    val hasNative=!externalActive&&(native.route!=null||native.busy)
    SignatureSurface(Modifier.fillMaxWidth()){
        Row(Modifier.fillMaxWidth().padding(horizontal=10.dp,vertical=6.dp),verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(5.dp)){
            val content=guidanceCapsuleContent(native,guidance,externalActive)
            val matched=p?.takeIf{hasNative&&!native.busy&&!it.arrived&&confirmedRouteMatch(it)}
            val next=matched?.let{progress->native.route?.let{followingTurn(it,progress)}}
            val accent=MaterialTheme.colorScheme.primary
            if(content.manoeuvre!=ManoeuvreGlyph.UNKNOWN){
                Surface(shape=RoundedCornerShape(16.dp),color=accent.copy(alpha=.13f)){
                    Box(Modifier.size(52.dp),contentAlignment=Alignment.Center){ManoeuvreIcon(content.manoeuvre)}
                }
            }
            BoxWithConstraints(Modifier.weight(1f).heightIn(min=if(hasNative)72.dp else 0.dp)){
                val roomy=maxWidth>=410.dp
                Row(verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(10.dp)){
                    Column(Modifier.weight(1f)){
                        content.turnDistanceM?.let{
                            Text(distanceLabel(it),style=MaterialTheme.typography.headlineSmall,color=accent,maxLines=1)
                        }
                        Text(if(content.visible)content.title else "Choose a destination",
                            style=MaterialTheme.typography.titleMedium,maxLines=if(roomy||next!=null)1 else 2,overflow=TextOverflow.Ellipsis)
                        val detail=when{
                            externalActive->listOfNotNull(guidance?.provider?.label,guidance?.detail?.takeIf{it.isNotBlank()}).joinToString(" · ")
                            native.error!=null->native.error
                            next!=null&&!roomy->"Then in "+distanceLabel(next.gapM)+" · "+next.instruction
                            else->listOfNotNull(matched?.roadRef,matched?.roadName).joinToString(" · ")
                        }
                        if(!detail.isNullOrBlank())Text(detail,style=MaterialTheme.typography.labelMedium,
                            color=MaterialTheme.colorScheme.onSurfaceVariant,maxLines=1,overflow=TextOverflow.Ellipsis)
                        if(externalActive)Text("External route line unavailable",
                            style=MaterialTheme.typography.labelSmall,color=MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines=2,overflow=TextOverflow.Ellipsis)
                        matched?.mappedLimitKmh?.let{Text("Mapped limit: $it km/h · check signs",style=MaterialTheme.typography.labelSmall,maxLines=1)}
                    }
                    if(roomy&&next!=null){
                        VerticalDivider(Modifier.height(40.dp))
                        Column(Modifier.width(128.dp)){
                            Text("Then in "+distanceLabel(next.gapM),style=MaterialTheme.typography.labelMedium,color=accent,maxLines=1)
                            Text(next.instruction,maxLines=2,overflow=TextOverflow.Ellipsis,style=MaterialTheme.typography.bodyMedium)
                        }
                        ManoeuvreIcon(next.glyph)
                    }
                }
            }
            if(hasNative&&compact){
                var actions by remember{mutableStateOf(false)}
                Box{
                    IconButton(onClick={actions=true},modifier=Modifier.size(48.dp)){Text("⋯",modifier=Modifier.semantics{contentDescription="Navigation actions"})}
                    DropdownMenu(expanded=actions,onDismissRequest={actions=false}){
                        if(original!=null)DropdownMenuItem(text={Text("Resume")},onClick={actions=false;onResume()},enabled=!native.busy)
                        else if(p?.remainingM!=null&&!p.arrived&&!native.busy)DropdownMenuItem(text={Text("Pit stop")},onClick={actions=false;onPit()})
                        DropdownMenuItem(text={Text("Stop navigation")},onClick={actions=false;onStop()})
                    }
                }
            }else if(hasNative){
                if(original!=null)TextButton(onClick=onResume,enabled=!native.busy){Text("Resume")}
                else if(p?.remainingM!=null&&!p.arrived&&!native.busy)TextButton(onClick=onPit){Text("Pit stop")}
                TextButton(onClick=onStop){Text("Stop")}
            }else TextButton(onClick=onSearch){Text("Search")}
        }
    }
}
@Composable internal fun JourneyMetrics(native:LumaViewModel.NativeState,modifier:Modifier=Modifier){
    val p=native.progress
    val valid=!native.busy&&p!=null&&confirmedRouteMatch(p)
    val sec=if(valid)p?.remainingS else null
    val remaining=sec?.let{"${(it/60).roundToInt()} min"}?:"—"
    val distance=if(valid)p?.remainingM?.let(::distanceLabel)?:"—" else "—"
    val arrival=sec?.let{java.text.DateFormat.getTimeInstance(java.text.DateFormat.SHORT).format(java.util.Date(System.currentTimeMillis()+(it*1000).toLong()))}?:"—"
    Card(modifier.padding(top=6.dp),shape=RoundedCornerShape(22.dp)){
        Column(Modifier.padding(10.dp),verticalArrangement=Arrangement.spacedBy(3.dp)){
            listOf("Remaining" to remaining,"Distance" to distance,"Arrival" to arrival).forEach{(name,value)->
                Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.SpaceBetween){Text(name,style=MaterialTheme.typography.labelMedium);Text(value,style=MaterialTheme.typography.titleMedium)}
            }
        }
    }
}
@Composable internal fun InstrumentPanel(fix:Fix?,native:LumaViewModel.NativeState,modifier:Modifier=Modifier,dashboard:DashboardSettings=DashboardSettings(),overspeed:Boolean=false){
    val speed=dashboard.corrected(fix?.speedKmh)
    val accent=if(overspeed)MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary
    val muted=MaterialTheme.colorScheme.surfaceVariant
    Column(modifier,horizontalAlignment=Alignment.CenterHorizontally,verticalArrangement=Arrangement.Center){
        Box(Modifier.weight(1f).fillMaxWidth(),contentAlignment=Alignment.Center){
            Canvas(Modifier.fillMaxSize().padding(20.dp)){
                val side=size.minDimension*0.85f
                val top=androidx.compose.ui.geometry.Offset((size.width-side)/2,(size.height-side)/2)
                val bounds=androidx.compose.ui.geometry.Size(side,side)
                drawArc(muted,140f,260f,false,top,bounds,style=Stroke(13.dp.toPx(),cap=androidx.compose.ui.graphics.StrokeCap.Round))
                if(speed!=null)drawArc(accent,140f,260f*(speed/180f).coerceIn(0f,1f),false,top,bounds,style=Stroke(13.dp.toPx(),cap=androidx.compose.ui.graphics.StrokeCap.Round))
            }
            Column(horizontalAlignment=Alignment.CenterHorizontally){Text(speed?.roundToInt()?.toString()?:"—",style=MaterialTheme.typography.displayLarge);Text("km/h");Text(fix?.let{"GPS ±${it.accuracyM.roundToInt()} m"}?:"No reliable fix",style=MaterialTheme.typography.labelMedium)}
        }
        JourneyMetrics(native,Modifier.fillMaxWidth())
    }
}
private fun distanceLabel(m:Double)=if(m>=1000)String.format(java.util.Locale.getDefault(),"%.1f km",m/1000)else "${m.roundToInt()} m"
@OptIn(ExperimentalLayoutApi::class)
@Composable fun CockpitEditor(config:CockpitConfig,onChange:(CockpitConfig)->Unit,onPreset:(CockpitPreset)->Unit,onSavePersonal:()->Unit,onResize:()->Unit,onClose:()->Unit,canResize:Boolean=true){
    AlertDialog(onDismissRequest=onClose,modifier=Modifier.widthIn(max=640.dp).fillMaxWidth(.90f),properties=androidx.compose.ui.window.DialogProperties(usePlatformDefaultWidth=false),title={Text("Customize cockpit")},text={
        Column(Modifier.verticalScroll(rememberScrollState()),verticalArrangement=Arrangement.spacedBy(2.dp)){
            Text("Visual family",style=MaterialTheme.typography.titleMedium)
            VisualFamily.entries.forEach{family->FilterChip(config.family==family,{onChange(config.copy(family=family,layout=CockpitLayout.SPLIT))},{Text(family.label)})}
            Text("Presets")
            FlowRow(horizontalArrangement=Arrangement.spacedBy(2.dp)){CockpitPreset.entries.forEach{p->OutlinedButton(onClick={onPreset(p)}){Text(p.label)}}}
            TextButton(onClick=onSavePersonal){Text("Save as Personal")}
            Text("Music style",style=MaterialTheme.typography.titleMedium)
            FlowRow(horizontalArrangement=Arrangement.spacedBy(2.dp)){MusicStyle.entries.forEach{s->FilterChip(config.music==s,{onChange(config.copy(music=s))},{Text(s.label)})}}
            Text("Dock placement")
            FlowRow(horizontalArrangement=Arrangement.spacedBy(2.dp)){DockSide.entries.forEach{s->FilterChip(config.dock==s,{onChange(config.copy(dock=s))},{Text(s.label)})}}
            Text("Cockpit layout")
            FlowRow(horizontalArrangement=Arrangement.spacedBy(2.dp)){CockpitLayout.entries.forEach{layout->FilterChip(config.layout==layout,{onChange(config.copy(layout=layout))},{Text(layout.label)})}}
            if(config.family==VisualFamily.SIGNATURE&&config.layout==CockpitLayout.SPLIT){
                Text("Landscape split")
                TextButton(onClick={onChange(config.copy(mapFirst=!config.mapFirst))}){Text("Swap map and music")}
                Slider(config.mapFraction,{onChange(config.copy(mapFraction=it))},valueRange=0.50f..0.73f)
                val orientation=androidx.compose.ui.platform.LocalConfiguration.current.orientation
                if(orientation==android.content.res.Configuration.ORIENTATION_LANDSCAPE)
                    TextButton(onClick=onResize,enabled=canResize){Text("Resize split by dragging")}
            }
            Text("Motion")
            FlowRow(horizontalArrangement=Arrangement.spacedBy(2.dp)){MotionMode.entries.forEach{m->FilterChip(config.motion==m,{onChange(config.copy(motion=m))},{Text(m.label)})}}
            Text("Visual preferences and live panel resizing are available without GPS.",style=MaterialTheme.typography.bodySmall)
        }
    },confirmButton={TextButton(onClick=onClose){Text("Done")}})
}
