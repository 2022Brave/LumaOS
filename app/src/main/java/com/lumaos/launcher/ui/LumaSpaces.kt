package com.lumaos.launcher.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.gestures.draggable
import androidx.compose.foundation.gestures.rememberDraggableState
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.PagerDefaults
import androidx.compose.ui.layout.Layout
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
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.lumaos.launcher.FinanceLink
import com.lumaos.launcher.core.*
import com.lumaos.launcher.data.VehicleLedgerStore
import com.lumaos.launcher.ui.design.LumaAction
import com.lumaos.launcher.ui.design.LumaSurface
import com.lumaos.launcher.ui.design.LumaToggle
import com.lumaos.launcher.ui.design.LumaChoice
import com.lumaos.launcher.MediaSnapshot
import kotlin.math.roundToInt
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.time.YearMonth
import java.time.ZoneId
import java.util.Locale

/** The native pager never intercepts the map, playback seek or widget gestures.
 * The selector always accepts swipes; safe non-map instrument surfaces use native pager dragging.
 */
@Composable internal fun LumaSpaces(
    order:List<LumaSpace>,initial:LumaSpace,onSelected:(LumaSpace)->Unit,
    layouts:Map<LumaSpace,SpaceLayoutPreference>,onSave:(List<LumaSpace>,Map<LumaSpace,SpaceLayoutPreference>)->Unit,
    editBlocked:Boolean,knownParked:Boolean,navigationActive:Boolean,onOpenMap:()->Unit,
    guidance:@Composable ()->Unit,
    companion:@Composable (SpaceCompanion)->Unit,
    content:@Composable (LumaSpace)->Unit
){
    var edit by remember{mutableStateOf(false)}
    var confirm by remember{mutableStateOf(false)}
    var requireFix by remember{mutableStateOf(false)}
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
    fun startEdit(){
        if(editBlocked)return
        if(knownParked){requireFix=true;edit=true}else confirm=true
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
        fun go(index:Int){
            if(index !in order.indices||pager.currentPage==index)return
            scope.launch{
                // Navigation transitions snap so the native map is never moved by a pager animation.
                if(animate&&order[index]!=LumaSpace.NAVIGATION&&order[pager.currentPage]!=LumaSpace.NAVIGATION)
                    pager.animateScrollToPage(index,animationSpec=pageMotion)
                else pager.scrollToPage(index)
            }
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
                    IconButton(onClick={go(pager.currentPage-1)},enabled=pager.currentPage>0,
                        modifier=Modifier.size(48.dp).testTag("space-previous").semantics{contentDescription="Previous space"}){Text("‹",style=MaterialTheme.typography.headlineMedium)}
                    Column(Modifier.weight(1f).heightIn(min=56.dp).testTag("space-swipe-region")
                        .draggable(state=dragState,orientation=Orientation.Horizontal,onDragStarted={drag=0f},
                            onDragStopped={velocity->
                                val step=spaceSwipeStep(drag,velocity/density*direction)
                                drag=0f
                                go(spaceTarget(pager.currentPage,step,order.size))
                            }),horizontalAlignment=Alignment.CenterHorizontally,verticalArrangement=Arrangement.Center){
                        Text(if(theme==ShellStyle.RETRO)selected.label.uppercase(Locale.ROOT)else selected.label,
                            style=MaterialTheme.typography.titleMedium,maxLines=if(narrow)2 else 1,
                            textAlign=TextAlign.Center,overflow=TextOverflow.Ellipsis,color=scheme.onSurface,
                            modifier=Modifier.testTag("space-title-${selected.name}").padding(horizontal=4.dp))
                        Text("${pager.currentPage+1} / ${order.size}",style=MaterialTheme.typography.labelSmall,color=scheme.onSurfaceVariant)
                    }
                    IconButton(onClick={go(pager.currentPage+1)},enabled=pager.currentPage<order.lastIndex,
                        modifier=Modifier.size(48.dp).testTag("space-next").semantics{contentDescription="Next space"}){Text("›",style=MaterialTheme.typography.headlineMedium)}
                }
                val actions:@Composable RowScope.()->Unit={
                    TextButton(onClick=onOpenMap,modifier=Modifier.heightIn(min=48.dp).testTag("space-open-map")){Text("Map")}
                    TextButton(onClick={startEdit()},enabled=!editBlocked,modifier=Modifier.heightIn(min=48.dp).testTag("space-edit")){Text("Edit")}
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
            HorizontalPager(state=pager,userScrollEnabled=spaceSurfaceSwipeAllowed(order,pager.settledPage,layouts,animate,editBlocked),
                flingBehavior=fling,modifier=Modifier.weight(1f).fillMaxWidth(),
                key={order[it].name}){index->
                val space=order[index]
                Box(Modifier.fillMaxSize().testTag("space-panel-${space.name}")){
                    // No second native map in the pager's offscreen/precomposed pages.
                    if(space!=LumaSpace.NAVIGATION||pager.currentPage==index){
                        val preference=layouts[space]?:SpaceLayoutPreference()
                        SpacePane(space,preference,navigationActive&&space==LumaSpace.NAVIGATION,
                            primary={content(space)},companion={companion(preference.companion)})
                    }
                }
            }
        }
    }
    if(confirm)AlertDialog(onDismissRequest={confirm=false},title={Text("Confirm parked vehicle")},
        text={Text("GPS cannot confirm a stationary vehicle. Only arrange Luma Spaces while safely parked.")},
        confirmButton={TextButton(onClick={confirm=false;requireFix=false;edit=true},enabled=!editBlocked){Text("I am parked")}},
        dismissButton={TextButton(onClick={confirm=false}){Text("Cancel")}})
    if(edit&&!blocked)SpaceOrderEditor(order,layouts,onDismiss={edit=false},onSave={next,layout->
        if(!blocked&&lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED)){onSave(next,layout);edit=false}
    })
}

@Composable private fun SpaceOrderEditor(order:List<LumaSpace>,layouts:Map<LumaSpace,SpaceLayoutPreference>,onDismiss:()->Unit,onSave:(List<LumaSpace>,Map<LumaSpace,SpaceLayoutPreference>)->Unit){
    var draft by remember(order){mutableStateOf(order)}
    var draftLayouts by remember(layouts){mutableStateOf(layouts)}
    var layoutTab by remember{mutableStateOf(false)}
    var chosen by remember{mutableStateOf(LumaSpace.NAVIGATION)}
    AlertDialog(onDismissRequest=onDismiss,title={Text("Arrange Spaces")},text={
        Column(Modifier.verticalScroll(rememberScrollState()),verticalArrangement=Arrangement.spacedBy(4.dp)){
            Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.spacedBy(8.dp)){
                LumaChoice("Order",!layoutTab,{layoutTab=false},Modifier.weight(1f))
                LumaChoice("Layout",layoutTab,{layoutTab=true},Modifier.weight(1f).testTag("space-editor-layout"))
            }
            if(layoutTab){
                Text("Choose a Space",style=MaterialTheme.typography.titleSmall)
                draft.forEach{space->LumaChoice(space.label,chosen==space,{chosen=space},Modifier.fillMaxWidth())}
                val preference=draftLayouts[chosen]?:SpaceLayoutPreference()
                Text("Companion",style=MaterialTheme.typography.titleSmall)
                availableSpaceCompanions(chosen).forEach{option->
                    LumaChoice(option.label,preference.companion==option,{
                        draftLayouts=draftLayouts+(chosen to normalizeSpaceLayout(chosen,preference.copy(companion=option)))
                    },Modifier.fillMaxWidth().testTag("space-layout-${option.name}"))
                }
                if(preference.companion!=SpaceCompanion.NONE)SpaceBalance.entries.forEach{balance->
                    LumaChoice(balance.label,preference.balance==balance,{
                        draftLayouts=draftLayouts+(chosen to preference.copy(balance=balance))
                    },Modifier.fillMaxWidth())
                }
            }else (draft+LumaSpace.entries.filterNot{it in draft}).forEach{space->
                val enabled=space in draft
                val index=draft.indexOf(space)
                Row(Modifier.fillMaxWidth(),verticalAlignment=Alignment.CenterVertically){
                    LumaToggle(space.label,enabled,{draft=setSpaceEnabled(draft,space,it)},Modifier.weight(1f),enabled=space!=LumaSpace.NAVIGATION)
                    if(enabled){
                        TextButton(onClick={draft=moveSpace(draft,space,-1)},enabled=index>0,modifier=Modifier.sizeIn(minWidth=48.dp,minHeight=48.dp).semantics{contentDescription="Move ${space.label} earlier"}){Text("↑")}
                        TextButton(onClick={draft=moveSpace(draft,space,1)},enabled=index<draft.lastIndex,modifier=Modifier.sizeIn(minWidth=48.dp,minHeight=48.dp).semantics{contentDescription="Move ${space.label} later"}){Text("↓")}
                    }
                }
            }
            TextButton(onClick={if(layoutTab)draftLayouts=emptyMap() else draft=defaultSpaceOrder},modifier=Modifier.heightIn(min=48.dp)){Text("Reset")}
        }
    },confirmButton={TextButton(onClick={onSave(draft,draftLayouts)},modifier=Modifier.testTag("space-save")){Text("Save")}},
        dismissButton={TextButton(onClick=onDismiss){Text("Cancel")}})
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
            layout(w,h){a.placeRelative(0,0);second?.placeRelative(if(horizontal)first+gap else 0,if(horizontal)0 else first+gap)}
        }
    }
}

@Composable internal fun SpaceCompanionPanel(companion:SpaceCompanion,speed:Double?,media:MediaSnapshot,
    rpm:Double?,coolant:Double?,tripKm:Double?,onMusic:()->Unit){
    LumaSurface(Modifier.fillMaxSize().padding(4.dp),useOptics=false){
        Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp),
            verticalArrangement=Arrangement.spacedBy(12.dp,Alignment.CenterVertically)){
            when(companion){
                SpaceCompanion.NONE->Unit
                SpaceCompanion.SPEED->{
                    Text(speed?.takeIf{it.isFinite()&&it>=0}?.roundToInt()?.toString()?:"—",style=MaterialTheme.typography.displayLarge)
                    Text("km/h",style=MaterialTheme.typography.titleMedium)
                }
                SpaceCompanion.MEDIA->V4DrivePlayer(media,Modifier.fillMaxWidth(),onMusic)
                SpaceCompanion.VEHICLE->{
                    V4Metric(rpm?.roundToInt()?.let{"$it rpm"}?:"—","Engine speed")
                    V4Metric(coolant?.roundToInt()?.let{"$it °C"}?:"—","Coolant")
                }
                SpaceCompanion.TRIP->V4Metric(tripKm?.let{String.format(Locale.getDefault(),"%.1f km",it)}?:"—","Last GPS trip")
            }
        }
    }
}

/** One coherent hierarchy, three native instrument compositions; no invented metrics. */
@Composable internal fun SpaceReadouts(primary:Pair<String,String>,secondary:List<Pair<String,String>>,detail:String,actionLabel:String,actionEnabled:Boolean=true,onAction:()->Unit){
    val theme=LocalShellStyle.current
    val c=MaterialTheme.colorScheme
    BoxWithConstraints(Modifier.fillMaxSize().padding(horizontal=12.dp,vertical=8.dp)){
        val roomy=maxWidth>=540.dp&&LocalDensity.current.fontScale<=1.2f
        val hero:@Composable (Modifier)->Unit={m->
            Column(m,verticalArrangement=Arrangement.spacedBy(8.dp)){
                Text(primary.second,style=MaterialTheme.typography.titleMedium,color=c.onSurfaceVariant)
                Text(primary.first,style=MaterialTheme.typography.displaySmall,
                    color=if(theme==ShellStyle.RETRO)c.primary else c.onSurface)
                Text(detail,style=MaterialTheme.typography.bodyMedium,color=c.onSurfaceVariant)
                LumaAction(actionLabel,onAction,Modifier.heightIn(min=56.dp),enabled=actionEnabled,primary=true)
            }
        }
        val metric:@Composable (Pair<String,String>,Modifier)->Unit={reading,m->
            Column(m,verticalArrangement=Arrangement.spacedBy(2.dp)){
                Text(reading.first,style=MaterialTheme.typography.headlineMedium,color=c.onSurface)
                Text(reading.second,style=MaterialTheme.typography.bodySmall,color=c.onSurfaceVariant)
            }
        }
        val matrix:@Composable (Modifier)->Unit={m->
            Column(m,verticalArrangement=Arrangement.spacedBy(16.dp)){
                if(roomy){
                    for(pair in secondary.chunked(2))Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.spacedBy(12.dp)){
                        for(reading in pair)metric(reading,Modifier.weight(1f))
                        if(pair.size<2)Spacer(Modifier.weight(1f))
                    }
                }else for(reading in secondary)metric(reading,Modifier.fillMaxWidth())
            }
        }
        Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).testTag("space-readouts-${theme.name}"),
            verticalArrangement=Arrangement.spacedBy(16.dp)){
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
                        for(band in secondary.chunked(if(roomy)2 else 1)){
                            Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.spacedBy(24.dp)){
                                band.forEach{readingRow(it,Modifier.weight(1f))}
                                if(roomy&&band.size<2)Spacer(Modifier.weight(1f))
                            }
                            HorizontalDivider(color=c.outlineVariant)
                        }
                    }
                }
                ShellStyle.EXPRESSIVE->{
                    // One filled asymmetric priority plane; secondary data is unboxed.
                    val priority:@Composable (Modifier)->Unit={m->
                        Surface(m,shape=RoundedCornerShape(topStart=24.dp,topEnd=8.dp,bottomEnd=24.dp,bottomStart=24.dp),color=c.surfaceContainerHigh){
                            hero(Modifier.padding(16.dp))
                        }
                    }
                    if(roomy)Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.spacedBy(20.dp),verticalAlignment=Alignment.CenterVertically){
                        priority(Modifier.weight(1.18f))
                        matrix(Modifier.weight(1f).padding(vertical=8.dp))
                    }else{
                        priority(Modifier.fillMaxWidth())
                        matrix(Modifier.fillMaxWidth().padding(horizontal=8.dp))
                    }
                }
                ShellStyle.GLASS->{
                    // Dark open stage with one lens for supporting metrics, no opaque hero card.
                    val lens:@Composable (Modifier)->Unit={m->LumaSurface(m,useOptics=false){matrix(Modifier.fillMaxWidth().padding(16.dp))}}
                    if(roomy)Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.spacedBy(24.dp),verticalAlignment=Alignment.CenterVertically){
                        hero(Modifier.weight(1.1f).padding(horizontal=12.dp,vertical=16.dp))
                        lens(Modifier.weight(1f))
                    }else{
                        hero(Modifier.fillMaxWidth().padding(horizontal=12.dp,vertical=8.dp))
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
