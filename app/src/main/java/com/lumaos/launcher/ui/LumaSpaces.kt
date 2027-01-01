package com.lumaos.launcher.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.gestures.draggable
import androidx.compose.foundation.gestures.rememberDraggableState
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.rememberScrollState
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
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.time.YearMonth
import java.time.ZoneId
import java.util.Locale

/** The native pager never intercepts the map, playback seek or widget gestures.
 * Only the labelled centre of the selector accepts horizontal swipes.
 */
@Composable internal fun LumaSpaces(
    order:List<LumaSpace>,initial:LumaSpace,onSelected:(LumaSpace)->Unit,
    onOrder:(List<LumaSpace>)->Unit,editBlocked:Boolean,knownParked:Boolean,
    navigationActive:Boolean,onOpenMap:()->Unit,
    guidance:@Composable ()->Unit,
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
            // A quiet, dedicated selector: accessible buttons remain available without a swipe.
            Row(Modifier.fillMaxWidth().heightIn(min=56.dp).background(
                if(theme==ShellStyle.RETRO)scheme.surfaceContainerLowest else scheme.surfaceContainer
            ).padding(horizontal=4.dp),verticalAlignment=Alignment.CenterVertically){
                TextButton(onClick={go(pager.currentPage-1)},enabled=pager.currentPage>0,
                    modifier=Modifier.sizeIn(minWidth=48.dp,minHeight=48.dp).testTag("space-previous").semantics{contentDescription="Previous space"}){Text("‹")}
                Column(Modifier.weight(1f).heightIn(min=56.dp).testTag("space-swipe-region")
                    .draggable(
                        state=rememberDraggableState{delta->drag+=delta/density*direction},
                        orientation=Orientation.Horizontal,
                        onDragStarted={drag=0f},
                        onDragStopped={velocity->
                            val step=spaceSwipeStep(drag,velocity/density*direction)
                            drag=0f
                            go(spaceTarget(pager.currentPage,step,order.size))
                        }
                    ),horizontalAlignment=Alignment.CenterHorizontally,verticalArrangement=Arrangement.Center){
                    Text(if(theme==ShellStyle.RETRO)selected.label.uppercase(Locale.ROOT)else selected.label,
                        style=MaterialTheme.typography.titleMedium,maxLines=1,overflow=TextOverflow.Ellipsis,
                        color=scheme.onSurface,modifier=Modifier.testTag("space-title-${selected.name}"))
                    Text("${pager.currentPage+1} / ${order.size}",style=MaterialTheme.typography.labelSmall,color=scheme.onSurfaceVariant)
                }
                TextButton(onClick={go(pager.currentPage+1)},enabled=pager.currentPage<order.lastIndex,
                    modifier=Modifier.sizeIn(minWidth=48.dp,minHeight=48.dp).testTag("space-next").semantics{contentDescription="Next space"}){Text("›")}
                TextButton(onClick=onOpenMap,modifier=Modifier.heightIn(min=48.dp).testTag("space-open-map")){Text("Map")}
                TextButton(onClick={startEdit()},enabled=!editBlocked,modifier=Modifier.heightIn(min=48.dp).testTag("space-edit")){Text("Edit")}
            }
            // Guidance occupies a stable band outside the pager when any non-map Space is selected.
            if(navigationActive&&selected!=LumaSpace.NAVIGATION)guidance()
            HorizontalPager(state=pager,userScrollEnabled=false,modifier=Modifier.weight(1f).fillMaxWidth(),
                key={order[it].name}){index->
                val space=order[index]
                Box(Modifier.fillMaxSize().testTag("space-panel-${space.name}")){
                    // No second native map in the pager's offscreen/precomposed pages.
                    if(space!=LumaSpace.NAVIGATION||pager.currentPage==index)content(space)
                }
            }
        }
    }
    if(confirm)AlertDialog(onDismissRequest={confirm=false},title={Text("Confirm parked vehicle")},
        text={Text("GPS cannot confirm a stationary vehicle. Only arrange Luma Spaces while safely parked.")},
        confirmButton={TextButton(onClick={confirm=false;requireFix=false;edit=true},enabled=!editBlocked){Text("I am parked")}},
        dismissButton={TextButton(onClick={confirm=false}){Text("Cancel")}})
    if(edit&&!blocked)SpaceOrderEditor(order,onDismiss={edit=false},onSave={next->
        if(!blocked&&lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED)){onOrder(next);edit=false}
    })
}

@Composable private fun SpaceOrderEditor(order:List<LumaSpace>,onDismiss:()->Unit,onSave:(List<LumaSpace>)->Unit){
    var draft by remember(order){mutableStateOf(order)}
    AlertDialog(onDismissRequest=onDismiss,title={Text("Arrange Spaces")},text={
        Column(Modifier.verticalScroll(rememberScrollState()),verticalArrangement=Arrangement.spacedBy(4.dp)){
            Text("Choose and reorder your dashboard experiences. Navigation stays available.",style=MaterialTheme.typography.bodySmall)
            (draft+LumaSpace.entries.filterNot{it in draft}).forEach{space->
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
            TextButton(onClick={draft=defaultSpaceOrder},modifier=Modifier.heightIn(min=48.dp)){Text("Reset")}
        }
    },confirmButton={TextButton(onClick={onSave(draft)},modifier=Modifier.testTag("space-save")){Text("Save")}},
        dismissButton={TextButton(onClick=onDismiss){Text("Cancel")}})
}

/** Readout layouts use an instrument band in VFD, an asymmetric hierarchy in Expressive,
 * and a single static optical plane in Glass. No decorative synthetic data or capture. */
@Composable internal fun SpaceReadouts(primary:Pair<String,String>,secondary:List<Pair<String,String>>,detail:String,actionLabel:String,actionEnabled:Boolean=true,onAction:()->Unit){
    val theme=LocalShellStyle.current
    val c=MaterialTheme.colorScheme
    BoxWithConstraints(Modifier.fillMaxSize().padding(12.dp)){
        val wide=maxWidth>=540.dp&&maxHeight>=220.dp
        val main:@Composable ()->Unit={
            Column(verticalArrangement=Arrangement.spacedBy(8.dp)){
                Text(primary.first,style=MaterialTheme.typography.displaySmall,color=c.onSurface)
                Text(primary.second,style=MaterialTheme.typography.titleMedium,color=c.onSurfaceVariant)
                Text(detail,style=MaterialTheme.typography.bodyMedium,color=c.onSurfaceVariant)
                LumaAction(actionLabel,onAction,Modifier.heightIn(min=56.dp),enabled=actionEnabled,primary=true)
            }
        }
        val metrics:@Composable ()->Unit={
            Column(verticalArrangement=Arrangement.spacedBy(12.dp)){
                secondary.forEach{(value,label)->
                    Column{
                        Text(value,style=MaterialTheme.typography.headlineMedium,color=c.onSurface)
                        Text(label,style=MaterialTheme.typography.bodyMedium,color=c.onSurfaceVariant)
                        if(theme==ShellStyle.RETRO)HorizontalDivider()
                    }
                }
            }
        }
        val body:@Composable ()->Unit={
            Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(12.dp),verticalArrangement=Arrangement.spacedBy(16.dp)){
                if(wide) Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.spacedBy(24.dp)){
                    Box(Modifier.weight(if(theme==ShellStyle.EXPRESSIVE)1.45f else 1f)){main()}
                    Box(Modifier.weight(1f)){metrics()}
                }else{main();metrics()}
            }
        }
        if(theme==ShellStyle.RETRO)Box(Modifier.fillMaxSize().background(c.surfaceContainerLowest)){body()}
        else LumaSurface(Modifier.fillMaxSize(),useOptics=false){body()}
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
