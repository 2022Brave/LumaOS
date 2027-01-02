package com.lumaos.launcher.ui

import androidx.compose.foundation.background
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.gestures.draggable
import androidx.compose.foundation.gestures.rememberDraggableState
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.PagerDefaults
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.Constraints
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.repeatOnLifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.lumaos.launcher.FinanceLink
import com.lumaos.launcher.core.*
import com.lumaos.launcher.data.VehicleLedgerStore
import com.lumaos.launcher.ui.design.LumaAction
import com.lumaos.launcher.ui.design.LumaSurface
import com.lumaos.launcher.MediaSnapshot
import kotlin.math.roundToInt
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import java.time.YearMonth
import java.time.ZoneId
import java.util.Locale

/** The native pager never intercepts the map, playback seek or widget gestures.
 * The selector always accepts swipes; safe non-map instrument surfaces use native pager dragging.
 */
@Composable internal fun LumaSpaces(
    order:List<LumaSpace>,initial:LumaSpace,onSelected:(LumaSpace)->Unit,
    layouts:Map<LumaSpace,SpaceLayoutPreference>,onSave:(SpaceWorkspace,Map<Int,NamedSpaceProfile>)->Unit,
    editBlocked:Boolean,knownParked:Boolean,navigationActive:Boolean,onOpenMap:()->Unit,
    canvasProfile:String="spaces",guidance:@Composable ()->Unit,
    companion:@Composable (SpaceCompanion)->Unit,
    content:@Composable (LumaSpace)->Unit
){
    val context=LocalContext.current
    val gridPrefs=context.getSharedPreferences("luma_spaces_grid_v1",android.content.Context.MODE_PRIVATE)
    val uiPrefs=context.getSharedPreferences("luma_ui",android.content.Context.MODE_PRIVATE)
    // Lazily migrate existing canvases. An explicitly empty v2 map never resurrects old tiles.
    var grids by remember(canvasProfile){mutableStateOf(
        restoreSpaceGridMap(uiPrefs.getString(spaceGridMapKey(canvasProfile),null))?:
        LumaSpace.entries.filter{it!=LumaSpace.NAVIGATION}.mapNotNull{space->
            restoreSpaceGrid(gridPrefs.getString(canvasProfile+"_"+space.name,null))?.let{space to it}
        }.toMap())}
    var profiles by remember(canvasProfile){mutableStateOf((1..SPACE_PROFILE_SLOTS).mapNotNull{slot->
        restoreNamedSpaceProfile(uiPrefs.getString(spaceProfileKey(canvasProfile,slot),null))?.let{slot to it}
    }.toMap())}
    var canvasEdit by remember{mutableStateOf<LumaSpace?>(null)}
    var edit by remember{mutableStateOf(false)}
    var confirm by remember{mutableStateOf(false)}
    var requireFix by remember{mutableStateOf(false)}
    var paneSize by remember{mutableStateOf(IntSize.Zero)}
    val viewportDensity=LocalDensity.current
    val lifecycle=LocalLifecycleOwner.current.lifecycle
    val blocked=editBlocked||(requireFix&&!knownParked)
    LaunchedEffect(blocked,editBlocked){if(blocked)edit=false;if(editBlocked)confirm=false}
    DisposableEffect(lifecycle){
        val observer=LifecycleEventObserver{_,event->
            if(event==Lifecycle.Event.ON_STOP){edit=false;confirm=false}
        }
        lifecycle.addObserver(observer)
        onDispose{lifecycle.removeObserver(observer)}
    }
    fun startEdit(canvas:LumaSpace?=null){
        if(editBlocked)return
        canvasEdit=canvas
        confirm=true
    }
    key(order){
        val pager=rememberPagerState(initialPage=order.indexOf(initial).coerceAtLeast(0)){order.size}
        val scope=rememberCoroutineScope()
        val animate=interactionMotionAllowed()&&!navigationActive
        val pageMotion=motionSpec<Float>()
        val fling=PagerDefaults.flingBehavior(state=pager,snapAnimationSpec=pageMotion)
        val direction=if(LocalLayoutDirection.current==LayoutDirection.Rtl)-1f else 1f
        val density=LocalDensity.current.density
        var drag by remember{mutableFloatStateOf(0f)}
        var pageJob by remember{mutableStateOf<Job?>(null)}
        var requestedPage by remember{mutableIntStateOf(pager.currentPage)}
        fun targetPage()=if(pageJob?.isActive==true)requestedPage else pager.currentPage
        fun go(index:Int){
            if(index !in order.indices||targetPage()==index)return
            pageJob?.cancel()
            requestedPage=index
            pageJob=scope.launch{
                if(spacePageAnimationAllowed(order,pager.currentPage,index,animate))
                    pager.animateScrollToPage(index,animationSpec=pageMotion)
                else pager.scrollToPage(index)
            }
        }
        // A saved profile may change selection without changing page order.
        LaunchedEffect(initial){
            val index=order.indexOf(initial).coerceAtLeast(0)
            if(pager.settledPage!=index){pageJob?.cancel();pager.scrollToPage(index)}
        }
        LaunchedEffect(pager.settledPage){onSelected(order[pager.settledPage.coerceIn(order.indices)])}
        Column(Modifier.fillMaxSize().testTag("luma-spaces")){
            val selected=order[pager.currentPage.coerceIn(order.indices)]
            val theme=LocalShellStyle.current
            val scheme=MaterialTheme.colorScheme
            // Keep the whole title available on compact displays, including large font settings.
            // Arrows and Map/Edit remain independent accessible actions.
            BoxWithConstraints(Modifier.fillMaxWidth().background(
                if(theme==ShellStyle.RETRO)scheme.surfaceContainerLowest else scheme.surfaceContainer
            ).padding(horizontal=4.dp)){
                val narrow=maxWidth<460.dp||LocalDensity.current.fontScale>1.2f&&maxWidth<640.dp
                val dragState=rememberDraggableState{delta->drag+=delta/density*direction}
                val selector:@Composable RowScope.()->Unit={
                    IconButton(onClick={go(targetPage()-1)},enabled=targetPage()>0,
                        modifier=Modifier.size(48.dp).testTag("space-previous").semantics{contentDescription="Previous space"}){Text("‹",style=MaterialTheme.typography.headlineMedium)}
                    Column(Modifier.weight(1f).heightIn(min=56.dp).testTag("space-swipe-region")
                        .draggable(state=dragState,orientation=Orientation.Horizontal,onDragStarted={drag=0f},
                            onDragStopped={velocity->
                                val step=spaceSwipeStep(drag,velocity/density*direction)
                                drag=0f
                                go(spaceTarget(targetPage(),step,order.size))
                            }),horizontalAlignment=Alignment.CenterHorizontally,verticalArrangement=Arrangement.Center){
                        Text(if(theme==ShellStyle.RETRO)selected.label.uppercase(Locale.ROOT)else selected.label,
                            style=MaterialTheme.typography.titleMedium,maxLines=if(narrow)2 else 1,
                            textAlign=TextAlign.Center,overflow=TextOverflow.Ellipsis,color=scheme.onSurface,
                            modifier=Modifier.testTag("space-title-${selected.name}").padding(horizontal=4.dp))
                        // One paint-only position rail, not another swipe target. Raw drag follows the
                        // finger; map/driver state and actual page selection remain untouched.
                        Box(Modifier.padding(top=5.dp).width(64.dp).height(6.dp)
                            .semantics{stateDescription="Space ${pager.currentPage+1} of ${order.size}"}
                            .testTag("space-position-rail").drawBehind{
                                val count=order.size.coerceAtLeast(1)
                                val progress=spaceSelectorPosition(pager.currentPage,pager.currentPageOffsetFraction,
                                    drag,count,animate&&!editBlocked)
                                val segment=size.width/count
                                val rtl=direction<0f
                                val pos=if(rtl)(count-1)-progress else progress
                                val radius=if(theme==ShellStyle.RETRO)0f else size.height/2f
                                drawRoundRect(scheme.onSurfaceVariant.copy(alpha=.24f),cornerRadius=CornerRadius(radius))
                                drawRoundRect(scheme.primary,topLeft=Offset(segment*pos,0f),
                                    size=Size(segment,size.height),cornerRadius=CornerRadius(radius))
                            })
                    }
                    IconButton(onClick={go(targetPage()+1)},enabled=targetPage()<order.lastIndex,
                        modifier=Modifier.size(48.dp).testTag("space-next").semantics{contentDescription="Next space"}){Text("›",style=MaterialTheme.typography.headlineMedium)}
                }
                val actions:@Composable RowScope.()->Unit={
                    TextButton(onClick=onOpenMap,modifier=Modifier.heightIn(min=48.dp).testTag("space-open-map")){Text("Map")}
                    TextButton(onClick={startEdit()},enabled=!editBlocked,modifier=Modifier.heightIn(min=48.dp).testTag("space-edit")){Text("Edit")}
                    if(selected!=LumaSpace.NAVIGATION)TextButton(onClick={startEdit(selected)},enabled=!editBlocked,
                        modifier=Modifier.heightIn(min=48.dp).testTag("space-canvas-edit")){Text("Canvas")}
                }
                if(narrow)Column(Modifier.fillMaxWidth().testTag("space-selector-compact")){
                    Row(Modifier.fillMaxWidth(),verticalAlignment=Alignment.CenterVertically,content=selector)
                    Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.SpaceEvenly,verticalAlignment=Alignment.CenterVertically,content=actions)
                }else Row(Modifier.fillMaxWidth().testTag("space-selector-wide"),verticalAlignment=Alignment.CenterVertically){
                    selector();actions()
                }
            }
            // Guidance occupies a stable band outside the pager when any non-map Space is selected.
            if(navigationActive&&selected!=LumaSpace.NAVIGATION)guidance()
            HorizontalPager(state=pager,userScrollEnabled=selected !in grids&&spaceSurfaceSwipeAllowed(order,pager.settledPage,layouts,animate,editBlocked),
                flingBehavior=fling,modifier=Modifier.weight(1f).fillMaxWidth().onSizeChanged{paneSize=it},
                key={order[it].name}){index->
                val space=order[index]
                Box(Modifier.fillMaxSize().testTag("space-panel-${space.name}")){
                    // No second native map in the pager's offscreen/precomposed pages.
                    if(space!=LumaSpace.NAVIGATION||pager.currentPage==index){
                        val preference=layouts[space]?:SpaceLayoutPreference()
                        val original:@Composable ()->Unit={
                            SpacePane(space,preference,navigationActive&&space==LumaSpace.NAVIGATION,
                                primary={content(space)},companion={companion(preference.companion)})
                        }
                        val grid=grids[space]
                        if(grid!=null&&space!=LumaSpace.NAVIGATION)SpaceGridCanvas(grid,primary={content(space)},companion=companion,fallback=original)
                        else original()
                    }
                }
            }
        }
    }
    if(confirm)AlertDialog(onDismissRequest={confirm=false},title={Text("Confirm parked vehicle")},
        text={Text("Only arrange Luma Spaces while safely parked. Detected motion or active guidance cancels unsaved changes.")},
        confirmButton={TextButton(onClick={confirm=false;requireFix=knownParked;edit=true},enabled=!editBlocked){Text("I am parked")}},
        dismissButton={TextButton(onClick={confirm=false}){Text("Cancel")}})
    val editingCanvas=canvasEdit
    if(edit&&!blocked&&editingCanvas!=null&&editingCanvas!=LumaSpace.NAVIGATION){
        SpaceGridEditor(editingCanvas,grids[editingCanvas]?:defaultSpaceGrid(editingCanvas,canvasProfile.contains("portrait")),
            viewportWidthDp=paneSize.width/viewportDensity.density,viewportHeightDp=paneSize.height/viewportDensity.density,viewportFontScale=viewportDensity.fontScale,
            onDismiss={edit=false},onSave={rects->
                if(!blocked&&lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED)){
                    if(validSpaceGrid(rects)){
                        grids=grids+(editingCanvas to rects)
                        uiPrefs.edit().putString(spaceGridMapKey(canvasProfile),encodeSpaceGridMap(grids)).apply()
                        edit=false
                    }
                }
            },onReset={
                if(!blocked&&lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED)){
                    grids=grids-editingCanvas
                    uiPrefs.edit().putString(spaceGridMapKey(canvasProfile),encodeSpaceGridMap(grids)).apply()
                    edit=false
                }
            })
    }else if(edit&&!blocked)SpaceWorkspaceEditor(order,layouts,initial,grids,profiles,
        paneSize.width/viewportDensity.density,paneSize.height/viewportDensity.density,viewportDensity.fontScale,
        onDismiss={edit=false},onSave={workspace,bank->
        if(!blocked&&lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED)){
            onSave(workspace,bank);grids=workspace.grids;profiles=bank;edit=false
        }
    })
}

/** Maintain the primary composition across split and full-size measurements. */
@Composable internal fun SpacePane(space:LumaSpace,preference:SpaceLayoutPreference,forceFull:Boolean,
    primary:@Composable ()->Unit,companion:@Composable ()->Unit){
    BoxWithConstraints(Modifier.fillMaxSize()){
        val split=resolveSpaceSplit(space,preference,maxWidth.value,maxHeight.value,LocalDensity.current.fontScale,forceFull)
        Layout(content={
            Box(Modifier.fillMaxSize().testTag("space-primary-pane")){primary()}
            if(split!=null)Box(Modifier.fillMaxSize().testTag("space-companion-pane")){companion()}
        },modifier=Modifier.fillMaxSize().testTag("space-split-${split?.axis?.name?:"FULL"}")){measurables,constraints->
            val w=constraints.maxWidth;val h=constraints.maxHeight
            val gap=12.dp.roundToPx()
            val horizontal=split?.axis==SpaceSplitAxis.HORIZONTAL
            val first=if(split==null)0 else (((if(horizontal)w else h)-gap)*split.primaryFraction).roundToInt()
            val a=measurables[0].measure(Constraints.fixed(
                if(split!=null&&horizontal)first else w,if(split!=null&&!horizontal)first else h))
            val second=if(split==null)null else measurables[1].measure(Constraints.fixed(
                if(horizontal)w-gap-first else w,if(horizontal)h else h-gap-first))
            layout(w,h){
                val reverse=split!=null&&preference.placement==SpacePlacement.COMPANION_FIRST
                val other=if(horizontal)w-gap-first else h-gap-first
                // Keep primary composition identity intact; swap only physical placement.
                a.placeRelative(if(reverse&&horizontal)other+gap else 0,if(reverse&&!horizontal)other+gap else 0)
                second?.placeRelative(if(!reverse&&horizontal)first+gap else 0,if(!reverse&&!horizontal)first+gap else 0)
            }
        }
    }
}

@Composable internal fun SpaceCompanionPanel(companion:SpaceCompanion,speed:Double?,media:MediaSnapshot,
    rpm:Double?,coolant:Double?,tripKm:Double?,weather:String?=null,onMusic:()->Unit){
    val theme=LocalShellStyle.current
    val scheme=MaterialTheme.colorScheme
    val stage:@Composable ()->Unit={
        Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(
            horizontal=if(theme==ShellStyle.RETRO)12.dp else 16.dp,vertical=16.dp),
            verticalArrangement=Arrangement.spacedBy(if(theme==ShellStyle.RETRO)16.dp else 12.dp,Alignment.CenterVertically),
            horizontalAlignment=if(theme==ShellStyle.GLASS&&companion!=SpaceCompanion.MEDIA)Alignment.CenterHorizontally else Alignment.Start){
            when(companion){
                SpaceCompanion.NONE->Unit
                SpaceCompanion.SPEED->{
                    CompanionReading(speed?.takeIf{it.isFinite()&&it>=0}?.roundToInt()?.toString()?:"—","km/h",hero=true)
                }
                SpaceCompanion.MEDIA->{
                    if(media.packageName==null){
                        Text("No audio playing",style=MaterialTheme.typography.titleMedium)
                    }else{
                        Text(if(media.fromPhone)"Phone audio" else media.appName.ifBlank{"Music & audio"},style=MaterialTheme.typography.labelSmall,color=MaterialTheme.colorScheme.onSurfaceVariant,maxLines=1,overflow=TextOverflow.Ellipsis)
                        Text(media.title.ifBlank{"Now playing"},style=MaterialTheme.typography.titleLarge,maxLines=2,overflow=TextOverflow.Ellipsis)
                        if(media.artist.isNotBlank())Text(media.artist,style=MaterialTheme.typography.bodyMedium,maxLines=2,overflow=TextOverflow.Ellipsis)
                    }
                    V4DrivePlayer(media,Modifier.fillMaxWidth(),onMusic)
                    if(media.packageName!=null)LumaAction("Open player",onMusic,Modifier.fillMaxWidth())
                }
                SpaceCompanion.VEHICLE->{
                    CompanionReading(rpm?.takeIf{it.isFinite()&&it>=0}?.roundToInt()?.let{"$it rpm"}?:"—","Engine speed")
                    if(theme==ShellStyle.RETRO)HorizontalDivider(color=scheme.onSurfaceVariant.copy(alpha=.3f))
                    CompanionReading(coolant?.takeIf{it.isFinite()}?.roundToInt()?.let{"$it °C"}?:"—","Coolant")
                }
                SpaceCompanion.TRIP->CompanionReading(tripKm?.takeIf{it.isFinite()&&it>=0}?.let{String.format(Locale.getDefault(),"%.1f km",it)}?:"—","Last GPS trip",hero=true)
                SpaceCompanion.WEATHER->{
                    Text(weather?.takeIf{it.isNotBlank()}?:"—",style=MaterialTheme.typography.headlineMedium,maxLines=3,overflow=TextOverflow.Ellipsis)
                    Text(if(weather.isNullOrBlank())"Weather unavailable" else "Online weather",style=MaterialTheme.typography.bodyMedium)
                }
                SpaceCompanion.CLOCK->{
                    val context=LocalContext.current
                    val lifecycle=LocalLifecycleOwner.current.lifecycle
                    val now by produceState(System.currentTimeMillis(),lifecycle){
                        // Minute cadence only while composed and started; immediate refresh on return.
                        lifecycle.repeatOnLifecycle(Lifecycle.State.STARTED){
                            while(true){
                                value=System.currentTimeMillis()
                                delay((60_000L-System.currentTimeMillis()%60_000L).coerceIn(250L,60_000L))
                            }
                        }
                    }
                    val date=java.util.Date(now)
                    CompanionReading(android.text.format.DateFormat.getTimeFormat(context).format(date),
                        android.text.format.DateFormat.getMediumDateFormat(context).format(date),hero=true,
                        valueModifier=Modifier.testTag("space-clock-time"))
                }
            }
        }
    }
    val frame=Modifier.fillMaxSize().testTag("space-companion-material-${theme.name}")
    when(theme){
        // Integrated receiver plane. Functional instrument line, no floating card border.
        ShellStyle.RETRO->Box(frame.background(scheme.background).drawBehind{
            val x=if(layoutDirection==LayoutDirection.Rtl)size.width-1.dp.toPx() else 1.dp.toPx()
            drawLine(scheme.primary.copy(alpha=.48f),Offset(x,0f),Offset(x,size.height),1.dp.toPx())
        }){stage()}
        // Asymmetric solid tonal panel; content aligned to the action/instrument edge.
        ShellStyle.EXPRESSIVE->LumaSurface(frame.padding(4.dp),
            shape=RoundedCornerShape(topStart=32.dp,topEnd=12.dp,bottomStart=12.dp,bottomEnd=32.dp),useOptics=false){stage()}
        // The companion occupies its own pane on the app-owned Spaces backdrop. Never
        // capture adjacent map/foreground text; quality policy supplies static fallback.
        ShellStyle.GLASS->LumaSurface(frame.padding(4.dp),shape=RoundedCornerShape(28.dp),useOptics=true){stage()}
    }
}

/** Instrument values update immediately; theme changes alter placement and hierarchy. */
@Composable private fun CompanionReading(value:String,label:String,hero:Boolean=false,valueModifier:Modifier=Modifier){
    val theme=LocalShellStyle.current
    val c=MaterialTheme.colorScheme
    val valueStyle=(if(hero)MaterialTheme.typography.displaySmall else MaterialTheme.typography.headlineMedium)
        .copy(fontFeatureSettings="tnum")
    val labelStyle=MaterialTheme.typography.bodyMedium
    val align=if(theme==ShellStyle.GLASS)TextAlign.Center else TextAlign.Start
    Column(Modifier.fillMaxWidth(),horizontalAlignment=if(theme==ShellStyle.GLASS)Alignment.CenterHorizontally else Alignment.Start,
        verticalArrangement=Arrangement.spacedBy(if(theme==ShellStyle.RETRO)4.dp else 6.dp)){
        if(theme==ShellStyle.RETRO)Text(label,style=labelStyle,color=c.onSurfaceVariant)
        Text(value,modifier=valueModifier,style=valueStyle,color=if(theme==ShellStyle.RETRO)c.primary else c.onSurface,
            textAlign=align)
        if(theme!=ShellStyle.RETRO)Text(label,style=labelStyle,color=c.onSurfaceVariant,textAlign=align)
    }
}

/** One coherent hierarchy, three native instrument compositions; no invented metrics. */
@Composable internal fun SpaceReadouts(primary:Pair<String,String>,secondary:List<Pair<String,String>>,detail:String,actionLabel:String,actionEnabled:Boolean=true,onAction:()->Unit){
    val theme=LocalShellStyle.current
    val c=MaterialTheme.colorScheme
    BoxWithConstraints(Modifier.fillMaxSize().padding(horizontal=12.dp,vertical=8.dp)){
        val readable=LocalDensity.current.fontScale<=1.2f
        val roomy=maxWidth>=540.dp&&readable
        val compactWide=!roomy&&maxWidth>=350.dp&&readable
        val compact=compactWide&&maxHeight<=340.dp
        // At actual API28 split size, stacked hero + 2x2 metrics left the second
        // band below the dock. Use one narrow readout column beside the hero.
        val compactSide=compact&&maxWidth>=400.dp
        val hero:@Composable (Modifier)->Unit={m->
            Column(m,verticalArrangement=Arrangement.spacedBy(if(compact)4.dp else 8.dp)){
                Text(primary.second,style=MaterialTheme.typography.titleMedium,color=c.onSurfaceVariant)
                Text(primary.first,style=if(compact)MaterialTheme.typography.headlineMedium else MaterialTheme.typography.displaySmall,
                    color=if(theme==ShellStyle.RETRO)c.primary else c.onSurface)
                Text(detail,style=MaterialTheme.typography.bodyMedium,color=c.onSurfaceVariant)
                LumaAction(actionLabel,onAction,Modifier.heightIn(min=if(compact)48.dp else 56.dp),enabled=actionEnabled,primary=true)
            }
        }
        val metric:@Composable (Pair<String,String>,Modifier)->Unit={reading,m->
            Column(m,verticalArrangement=Arrangement.spacedBy(2.dp)){
                Text(reading.first,style=if(compactSide)MaterialTheme.typography.titleLarge else MaterialTheme.typography.headlineMedium,color=c.onSurface)
                Text(reading.second,style=MaterialTheme.typography.bodySmall,color=c.onSurfaceVariant)
            }
        }
        val matrix:@Composable (Modifier)->Unit={m->
            Column(m,verticalArrangement=Arrangement.spacedBy(if(compact)8.dp else 16.dp)){
                if((roomy||compactWide)&&!compactSide){
                    for(pair in secondary.chunked(2))Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.spacedBy(12.dp)){
                        for(reading in pair)metric(reading,Modifier.weight(1f))
                        if(pair.size<2)Spacer(Modifier.weight(1f))
                    }
                }else for(reading in secondary)metric(reading,Modifier.fillMaxWidth())
            }
        }
        Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).testTag("space-readouts-${theme.name}"),
            verticalArrangement=Arrangement.spacedBy(if(compact)8.dp else 16.dp)){
            when(theme){
                ShellStyle.RETRO->{
                    // Physical receiver: one divided instrument plane, two observation
                    // channels per band on wide screens, full rows at larger font scales.
                    val readingRow:@Composable (Pair<String,String>,Modifier)->Unit={reading,m->
                        Row(m.heightIn(min=40.dp),verticalAlignment=Alignment.CenterVertically){
                            Text(reading.second,Modifier.weight(1f),style=MaterialTheme.typography.bodyMedium,color=c.onSurfaceVariant)
                            Spacer(Modifier.width(8.dp))
                            Text(reading.first,style=MaterialTheme.typography.titleMedium,color=c.primary,textAlign=TextAlign.End)
                        }
                    }
                    Column(Modifier.fillMaxWidth().background(c.surfaceContainerLowest).padding(12.dp),verticalArrangement=Arrangement.spacedBy(4.dp)){
                        hero(Modifier.fillMaxWidth())
                        HorizontalDivider(color=c.outlineVariant)
                        for(band in secondary.chunked(if(roomy||compactWide)2 else 1)){
                            Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.spacedBy(24.dp)){
                                band.forEach{readingRow(it,Modifier.weight(1f))}
                                if((roomy||compactWide)&&band.size<2)Spacer(Modifier.weight(1f))
                            }
                            HorizontalDivider(color=c.outlineVariant)
                        }
                    }
                }
                ShellStyle.EXPRESSIVE->{
                    // One filled asymmetric priority plane; secondary data is unboxed.
                    val priority:@Composable (Modifier)->Unit={m->
                        Surface(m,shape=RoundedCornerShape(topStart=24.dp,topEnd=8.dp,bottomEnd=24.dp,bottomStart=24.dp),color=c.surfaceContainerHigh){
                            hero(Modifier.padding(if(compact)8.dp else 16.dp))
                        }
                    }
                    if(roomy||compactSide)Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.spacedBy(if(compactSide)8.dp else 20.dp),verticalAlignment=Alignment.CenterVertically){
                        priority(Modifier.weight(if(compactSide)1.08f else 1.18f))
                        matrix(Modifier.weight(1f).padding(vertical=if(compactSide)0.dp else 8.dp))
                    }else{
                        priority(Modifier.fillMaxWidth())
                        matrix(Modifier.fillMaxWidth().padding(horizontal=8.dp))
                    }
                }
                ShellStyle.GLASS->{
                    // Dark open stage with one lens for supporting metrics, no opaque hero card.
                    val lens:@Composable (Modifier)->Unit={m->LumaSurface(m,useOptics=false){matrix(Modifier.fillMaxWidth().padding(if(compact)8.dp else 16.dp))}}
                    if(roomy||compactSide)Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.spacedBy(if(compactSide)8.dp else 24.dp),verticalAlignment=Alignment.CenterVertically){
                        hero(Modifier.weight(1.1f).padding(horizontal=if(compactSide)4.dp else 12.dp,vertical=if(compactSide)4.dp else 16.dp))
                        lens(Modifier.weight(1f))
                    }else{
                        hero(Modifier.fillMaxWidth().padding(horizontal=12.dp,vertical=if(compact)2.dp else 8.dp))
                        lens(Modifier.fillMaxWidth())
                    }
                }
            }
        }
    }
}

private fun decimal(value:Double?):String=value?.takeIf{it.isFinite()}?.let{String.format(Locale.getDefault(),"%.1f",it)}?:"—"
private fun money(value:Double?):String=value?.takeIf{it.isFinite()}?.let{String.format(Locale.getDefault(),"₹%.2f",it)}?:"—"

@Composable internal fun RoadSpace(trips:LocalTripState,motion:RoadMotionState,allowDetails:Boolean,onOpen:()->Unit){
    val last=trips.history.firstOrNull()
    val summary=last?.motion
    SpaceReadouts(
        (summary?.let{decimal(it.rmsMps2)+" m/s²"}?: "—") to "Last trip · mounted-device motion",
        listOf((summary?.impulses?.toString()?:"—") to "Possible disturbances",
            (last?.let{decimal(it.estimatedMetres/1000)+" km"}?:"—") to "GPS-estimated distance",
            (last?.let{(it.crawlingMs/60000).toString()+" min"}?:"—") to "Observed crawling",
            (summary?.let{(it.observedMs/1000).toString()+" s"}?:"—") to "Motion sample coverage"),
        motion.message+" · Estimates, not a road-safety assessment.",
        "Trip history",allowDetails,onOpen
    )
}

@Composable internal fun FinanceSpace(trips:LocalTripState,allowDetails:Boolean,onOpen:()->Unit){
    val context=LocalContext.current
    val link by FinanceLink.state.collectAsStateWithLifecycle()
    val stats by produceState<FuelStatistics?>(null,context){
        value=withContext(Dispatchers.IO){
            val month=YearMonth.now()
            val zone=ZoneId.systemDefault()
            val start=month.atDay(1).atStartOfDay(zone).toInstant().toEpochMilli()
            val end=month.plusMonths(1).atDay(1).atStartOfDay(zone).toInstant().toEpochMilli()
            val entries=VehicleLedgerStore(context).entries()
            entries.takeIf{it.isNotEmpty()}?.let{fuelStatistics(it,start,end)}
        }
    }
    val last=trips.history.firstOrNull()
    val estimate=last?.let{trip->stats?.costPerKm?.let{rate->trip.estimatedMetres/1000*rate}}
    SpaceReadouts(
        money(estimate) to "Last trip · estimated fuel cost",
        listOf(money(stats?.monthlySpend) to "Recorded monthly fuel spend",
            (stats?.kmPerL?.let{decimal(it)+" km/L"}?:"—") to "Recorded fuel economy",
            (if(link.connected)"Connected" else "Not connected") to "LumaFIN link"),
        "Estimate uses GPS trip distance and completed full-to-full fuel records; not verified vehicle mileage or a payment.",
        "Fuel ledger",allowDetails,onOpen
    )
}
