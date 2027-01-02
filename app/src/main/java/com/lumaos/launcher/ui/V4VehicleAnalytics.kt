package com.lumaos.launcher.ui

import android.os.SystemClock
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.Canvas
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.contentDescription
import com.lumaos.launcher.ui.design.LumaSlider
import kotlin.math.roundToInt
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.shape.CutCornerShape
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.repeatOnLifecycle
import com.lumaos.launcher.ObdBridge
import com.luma.shared.carlink.FuelPayment
import com.lumaos.launcher.core.*
import com.lumaos.launcher.data.VehicleLedgerStore
import com.lumaos.launcher.ui.design.LumaAction
import com.lumaos.launcher.ui.design.LumaToggle
import com.lumaos.launcher.ui.design.LumaSurface
import kotlinx.coroutines.delay
import java.time.LocalDate
import java.time.ZoneId
import java.time.YearMonth
import java.time.format.DateTimeFormatter
import java.time.temporal.ChronoUnit
import java.util.UUID
import java.util.Locale

private fun number(value:Double?)=value?.let{String.format(Locale.getDefault(),"%.1f",it)}?:"—"
private fun amount(value:Double)=String.format(Locale.getDefault(),"₹%.2f",value)
@Composable fun V4VehicleAnalytics(trips:LocalTripState,onArmTrips:(Boolean)->Unit,onClearTrips:()->Unit,canArmTrips:Boolean,onTraceTrips:(Boolean)->Unit,canReviewTrips:Boolean,motionStatus:RoadMotionState,onCalibrateMotion:()->Unit,onDisableMotion:()->Unit,onBack:()->Unit){
    val ctx=LocalContext.current
    val store=remember(ctx){VehicleLedgerStore(ctx)}
    var entries by remember{mutableStateOf(store.entries())}
    var parking by remember{mutableLongStateOf(store.parkingStart())}
    var wall by remember{mutableLongStateOf(System.currentTimeMillis())}
    var elapsed by remember{mutableLongStateOf(SystemClock.elapsedRealtime())}
    val owner=LocalLifecycleOwner.current
    val obd by ObdBridge.state.collectAsStateWithLifecycle()
    LaunchedEffect(owner){owner.lifecycle.repeatOnLifecycle(Lifecycle.State.RESUMED){while(true){wall=System.currentTimeMillis();elapsed=SystemClock.elapsedRealtime();delay(1000)}}}
    val date=LocalDate.now()
    val month=date.withDayOfMonth(1)
    val zone=ZoneId.systemDefault()
    val stats=remember(entries,month,zone){fuelStatistics(entries,month.atStartOfDay(zone).toInstant().toEpochMilli(),month.plusMonths(1).atStartOfDay(zone).toInstant().toEpochMilli())}
    val months=remember(entries,month,zone){recordedFuelMonths(entries,YearMonth.from(month),zone)}
    val completed=remember(entries){completedFuelIntervals(entries).takeLast(4).asReversed()}
    var correcting by remember{mutableStateOf<RefuelEntry?>(null)}
    var tank by remember{mutableStateOf(store.tank())}
    var savedTank by remember{mutableStateOf(tank)}
    val reminders=listOf("Service","Insurance","PUC")
    val due=remember{mutableStateMapOf<String,String>().apply{reminders.forEach{put(it,store.reminder(it))}}}
    var status by remember{mutableStateOf("")}
    var km by remember{mutableStateOf("")};var litres by remember{mutableStateOf("")};var cost by remember{mutableStateOf("")}
    var full by remember{mutableStateOf(true)}
    var editing by remember{mutableStateOf(false)}
    var selectedPayment by remember{mutableStateOf<FuelPayment?>(null)}
    var separateRefuel by remember{mutableStateOf(false)}
    val candidates=remember(entries,selectedPayment){selectedPayment?.let{candidateRefuels(entries,it)}.orEmpty()}
    val range=estimatedFuelRange(obd.value(0x2F,elapsed),savedTank.toDoubleOrNull(),stats.kmPerL)
    val economy=instantFuelEconomy(obd.value(0x0D,elapsed),obd.value(0x5E,elapsed))
    V4Backdrop(Modifier.fillMaxSize().testTag("vehicle-hub")){
        LazyColumn(Modifier.fillMaxSize().padding(horizontal=16.dp).testTag("vehicle-hub-list"),verticalArrangement=Arrangement.spacedBy(16.dp)){
            item{Row(Modifier.fillMaxWidth(),verticalAlignment=Alignment.CenterVertically){Text("Vehicle hub",style=MaterialTheme.typography.headlineMedium,modifier=Modifier.weight(1f));TextButton(onClick=onBack,modifier=Modifier.heightIn(min=48.dp)){Text("Engine")}}}
            item{VehicleEconomyHero(number(stats.kmPerL),range?.let{"$it km"}?:"—",amount(stats.monthlySpend),stats.costPerKm?.let{amount(it)}?:"—")}
            item{Text("Live economy: "+(economy?.let{"${number(it)} km/L"}?:"Unavailable")+" · requires fresh speed and fuel-rate PIDs.");Text("Recorded economy needs two full fills; range also needs tank capacity and live fuel level.",style=MaterialTheme.typography.bodySmall)}
            item{LocalTripHistory(trips,onArmTrips,onClearTrips,canArmTrips,onTraceTrips,canReviewTrips,motionStatus,onCalibrateMotion,onDisableMotion)}
            item{FinanceLinkPanel{payment->
                val linked=entries.firstOrNull{it.id==linkedFuelId(payment)}
                if(linked!=null)status=if(linkedFuelAmountChanged(linked,payment))"Linked refuel amount differs from current net payment (refund or adjustment). Saved measurement unchanged." else "This fuel payment is already linked to a refuel."
                else if(payment.netMinor<=0)status="Fully refunded payment; no new refuel can be linked."
                else{selectedPayment=payment;separateRefuel=false;km="";litres="";cost=java.math.BigDecimal.valueOf(payment.netMinor,2).toPlainString();editing=true;status="Payment selected. Review matching records or enter actual odometer and litres."}
            }}
            if(status.isNotBlank())item{Text(status,color=MaterialTheme.colorScheme.primary)}
            item{LumaAction(if(editing)"Close refuel form" else "Log refuelling",{editing=!editing;if(selectedPayment!=null){selectedPayment=null;cost=""}},Modifier.fillMaxWidth(),primary=true)}
            if(editing)item{
                Column(verticalArrangement=Arrangement.spacedBy(8.dp)){
                    Text("Enter while parked",style=MaterialTheme.typography.titleMedium)
                    if(selectedPayment!=null)Text("Linked LumaFIN payment · actual litres and odometer required. Later refunds do not change this saved refuel automatically.")
                    if(candidates.isNotEmpty()&&!separateRefuel){
                        Text("Possible existing refuel${if(candidates.size==1)"" else "s"}",style=MaterialTheme.typography.titleMedium)
                        Text("Same amount within 12 hours. Confirm the correct record to avoid counting it twice.")
                        candidates.take(10).forEach{record->
                            OutlinedButton(onClick={
                                val payment=selectedPayment
                                if(payment!=null&&store.linkExisting(record.id,payment)){
                                    entries=store.entries();editing=false;selectedPayment=null;km="";litres="";cost="";status="Existing refuel linked; totals unchanged"
                                }else status="Could not link existing record; review latest entries."
                            },modifier=Modifier.fillMaxWidth().heightIn(min=56.dp)){
                                Text("${number(record.litres)} L · ${number(record.odometerKm)} km · ${java.text.DateFormat.getDateTimeInstance().format(java.util.Date(record.timeMs))}")
                            }
                        }
                        TextButton(onClick={separateRefuel=true}){Text("This is a different refuel")}
                    }
                    listOf(Triple("Odometer (km)",km,{s:String->km=s}),Triple("Litres",litres,{s:String->litres=s}),Triple("Total paid (₹)",cost,{s:String->cost=s})).forEach{(label,value,change)->
                        OutlinedTextField(value,change,label={Text(label)},singleLine=true,readOnly=selectedPayment!=null&&label=="Total paid (₹)",keyboardOptions=KeyboardOptions(keyboardType=KeyboardType.Decimal),modifier=Modifier.fillMaxWidth())
                    }
                    LumaToggle("Filled to full tank",full,{full=it},Modifier.fillMaxWidth())
                    Button(enabled=candidates.isEmpty()||separateRefuel,onClick={
                        val payment=selectedPayment
                        val entry=RefuelEntry(payment?.let{"lumafin:"+it.id}?:UUID.randomUUID().toString(),payment?.atMs?:System.currentTimeMillis(),km.toDoubleOrNull()?:Double.NaN,litres.toDoubleOrNull()?:Double.NaN,cost.toDoubleOrNull()?:Double.NaN,full)
                        if(store.append(entry)){entries=store.entries();km="";litres="";cost="";editing=false;selectedPayment=null;status="Refuel saved"}else status="Check numbers, date and odometer order; the same payment can only be linked once."
                    },modifier=Modifier.fillMaxWidth().heightIn(min=48.dp)){Text("Save refuel")}
                }
            }
            item{FuelRecordTrends(months,completed)}
            item{
                val ms=parkingElapsed(parking,wall)
                Text("Parking timer",style=MaterialTheme.typography.titleLarge)
                Text(if(ms!=null)String.format(Locale.ROOT,"%02d:%02d:%02d",ms/3600000,(ms/60000)%60,(ms/1000)%60) else if(parking>0)"Clock changed" else "Not running",style=MaterialTheme.typography.headlineLarge)
                LumaAction(if(parking>0)"Stop timer" else "Start parking timer",{parking=if(parking>0)0L else System.currentTimeMillis();store.setParking(parking)},primary=true)
            }
            item{Text("Vehicle details & reminders",style=MaterialTheme.typography.titleLarge)
                OutlinedTextField(tank,{tank=it},label={Text("Fuel tank capacity (L)")},keyboardOptions=KeyboardOptions(keyboardType=KeyboardType.Decimal),singleLine=true,modifier=Modifier.fillMaxWidth())
            }
            items(reminders){key->
                Column{OutlinedTextField(due[key].orEmpty(),{due[key]=it},label={Text("$key due (YYYY-MM-DD)")},singleLine=true,modifier=Modifier.fillMaxWidth())
                    val parsed=runCatching{LocalDate.parse(due[key])}.getOrNull()
                    parsed?.let{val days=ChronoUnit.DAYS.between(date,it);Text(if(days<0)"Overdue by ${-days} days" else if(days==0L)"Due today" else "Due in $days days",color=if(days<=7)MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant)}
                }
            }
            item{Button(onClick={
                val validTank=tank.isBlank()||tank.toDoubleOrNull()?.let{it.isFinite()&&it in 1.0..300.0}==true
                val validDates=due.values.all{it.isBlank()||runCatching{LocalDate.parse(it)}.isSuccess}
                if(validTank&&validDates){store.saveDetails(tank,due.toMap());savedTank=tank;status="Vehicle details saved"}else status="Check tank capacity and dates."
            },modifier=Modifier.fillMaxWidth().heightIn(min=48.dp)){Text("Save details")}
                if(status.isNotBlank())Text(status,style=MaterialTheme.typography.bodyMedium)
                Text("Reminders and manual refuel records stay on this device. LumaFIN sharing is opt-in.",style=MaterialTheme.typography.bodySmall)
            }
            item{Text("Refuel history",style=MaterialTheme.typography.titleLarge);if(entries.isEmpty())Text("No refuelling records yet.")}
            items(entries.sortedByDescending{it.timeMs},key={it.id}){entry->
                Column{
                    Row(Modifier.fillMaxWidth(),verticalAlignment=Alignment.CenterVertically){
                        Column(Modifier.weight(1f)){
                            Text("${number(entry.litres)} L · ${amount(entry.cost)}",style=MaterialTheme.typography.titleMedium)
                            Text("${number(entry.odometerKm)} km · "+(if(entry.full)"Full" else "Partial")+" · "+java.text.DateFormat.getDateInstance().format(java.util.Date(entry.timeMs)),style=MaterialTheme.typography.bodySmall)
                            if(entry.id.startsWith("lumafin:"))Text("Linked LumaFIN payment",style=MaterialTheme.typography.labelSmall,color=MaterialTheme.colorScheme.primary)
                        }
                        TextButton(onClick={correcting=entry},modifier=Modifier.heightIn(min=48.dp).testTag("refuel-correct")){Text("Correct")}
                    }
                    HorizontalDivider()
                }
            }
            item{Spacer(Modifier.height(8.dp))}
        }
    }
    correcting?.let{entry->RefuelCorrectionDialog(entry,onClose={correcting=null},onSave={km,litres,cost,full->
        if(store.correct(entry.id,km,litres,cost,full)){
            entries=store.entries();correcting=null;status="Refuel corrected. Recorded economy and spending updated.";true
        }else false
    })}
}

/** Three layouts rather than a shared recoloured statistics card. */
@Composable private fun VehicleEconomyHero(economy:String,range:String,spend:String,cost:String){
    val style=LocalShellStyle.current
    val c=MaterialTheme.colorScheme
    val values=listOf("Recorded economy · km/L" to economy,"Estimated range" to range,
        "Recorded this month" to spend,"Cost / km" to cost)
    when(style){
        ShellStyle.RETRO->Column(Modifier.fillMaxWidth(),verticalArrangement=Arrangement.spacedBy(8.dp)){
            values.forEach{(label,value)->
                Row(Modifier.fillMaxWidth(),verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(8.dp)){
                    Text(label.uppercase(Locale.ROOT),Modifier.weight(1f),style=MaterialTheme.typography.labelLarge,color=c.onSurfaceVariant)
                    Text(value,style=MaterialTheme.typography.headlineSmall,color=c.primary,fontWeight=FontWeight.Bold)
                }
                HorizontalDivider(color=c.primary.copy(alpha=.30f))
            }
        }
        ShellStyle.EXPRESSIVE->Column(Modifier.fillMaxWidth(),verticalArrangement=Arrangement.spacedBy(8.dp)){
            LumaSurface(Modifier.fillMaxWidth(),useOptics=false){
                Row(Modifier.fillMaxWidth().padding(16.dp),horizontalArrangement=Arrangement.spacedBy(8.dp)){
                    V4Metric(economy,"Recorded km/L",Modifier.weight(1f))
                    V4Metric(range,"Estimated range",Modifier.weight(1f))
                }
            }
            Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.spacedBy(8.dp)){
                V4Metric(spend,"Recorded this month",Modifier.weight(1f))
                V4Metric(cost,"Cost / km",Modifier.weight(1f))
            }
        }
        ShellStyle.GLASS->Column(Modifier.fillMaxWidth(),verticalArrangement=Arrangement.spacedBy(8.dp)){
            // Frameless hero lets the ambient background remain visible.
            Text(economy,style=MaterialTheme.typography.displayLarge,color=c.primary,fontWeight=FontWeight.Bold)
            Text("Recorded km/L",style=MaterialTheme.typography.labelLarge,color=c.onSurfaceVariant)
            BoxWithConstraints(Modifier.fillMaxWidth()){
                val cols=if(maxWidth>=600.dp)3 else 2
                Column(verticalArrangement=Arrangement.spacedBy(8.dp)){
                    values.drop(1).chunked(cols).forEach{group->
                        Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.spacedBy(8.dp)){
                            group.forEach{(label,value)->LumaSurface(Modifier.weight(1f),useOptics=false){
                                V4Metric(value,label,Modifier.fillMaxWidth().padding(8.dp))
                            }}
                            repeat(cols-group.size){Spacer(Modifier.weight(1f))}
                        }
                    }
                }
            }
        }
    }
}

@Composable private fun FuelRecordTrends(months:List<RecordedFuelMonth>,intervals:List<CompletedFuelInterval>){
    Column(Modifier.fillMaxWidth().testTag("fuel-trends"),verticalArrangement=Arrangement.spacedBy(8.dp)){
        Text("Recorded fuel trends",style=MaterialTheme.typography.titleLarge,fontWeight=FontWeight.Bold)
        Text("From your saved refuels only; synced payments are included once linked. Missing records are not zero actual spend.",style=MaterialTheme.typography.bodySmall)
        BoxWithConstraints(Modifier.fillMaxWidth()){
            val wide=maxWidth>=560.dp
            if(wide){
                Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.spacedBy(16.dp)){
                    MonthlyFuelBars(months,Modifier.weight(1f))
                    FullFillHistory(intervals,Modifier.weight(1f))
                }
            }else{
                Column(verticalArrangement=Arrangement.spacedBy(16.dp)){
                    MonthlyFuelBars(months,Modifier.fillMaxWidth())
                    FullFillHistory(intervals,Modifier.fillMaxWidth())
                }
            }
        }
    }
}

@Composable private fun MonthlyFuelBars(months:List<RecordedFuelMonth>,modifier:Modifier=Modifier){
    val c=MaterialTheme.colorScheme
    val style=LocalShellStyle.current
    val peak=months.maxOfOrNull{it.spend}?.coerceAtLeast(1.0)?:1.0
    val formatter=remember{DateTimeFormatter.ofPattern("MMM yy",Locale.getDefault())}
    val shape=if(style==ShellStyle.RETRO)CutCornerShape(2.dp)else RoundedCornerShape(if(style==ShellStyle.GLASS)8.dp else 5.dp)
    Column(modifier,verticalArrangement=Arrangement.spacedBy(8.dp)){
        Text("Six-month fuel spend",style=MaterialTheme.typography.titleMedium)
        if(months.none{it.refuelCount>0})Text("No refuels recorded in this period.",style=MaterialTheme.typography.bodyMedium,color=c.onSurfaceVariant)
        else months.forEach{month->
            Column(verticalArrangement=Arrangement.spacedBy(4.dp)){
                Row(Modifier.fillMaxWidth(),verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(8.dp)){
                    Text(month.month.format(formatter),Modifier.weight(1f),style=MaterialTheme.typography.labelLarge,maxLines=1)
                    Text(if(month.refuelCount>0)amount(month.spend) else "No records",style=MaterialTheme.typography.labelMedium.copy(fontFeatureSettings="tnum"),color=if(month.refuelCount>0)c.onSurface else c.onSurfaceVariant,maxLines=1,overflow=TextOverflow.Ellipsis)
                }
                if(month.refuelCount>0)Box(Modifier.fillMaxWidth().height(8.dp).clip(shape).background(c.surfaceContainerHighest)){
                    val target=(month.spend/peak).toFloat().coerceIn(0f,1f)
                    val fraction=if(decorativeMotionAllowed())animateFloatAsState(target,tween(240,easing=LumaContinuityEasing),label="Recorded fuel spend").value else target
                    if(fraction>0f)Box(Modifier.fillMaxWidth(fraction.coerceIn(0f,1f)).fillMaxHeight().clip(shape).background(c.primary))
                }else Spacer(Modifier.height(8.dp))
            }
        }
    }
}
@Composable private fun FullFillHistory(intervals:List<CompletedFuelInterval>,modifier:Modifier=Modifier){
    val c=MaterialTheme.colorScheme
    val dateFormat=remember{java.text.DateFormat.getDateInstance(java.text.DateFormat.SHORT)}
    Column(modifier,verticalArrangement=Arrangement.spacedBy(8.dp)){
        Text("Recent full-fill economy",style=MaterialTheme.typography.titleMedium)
        Text("Includes partial fills between two full tanks.",style=MaterialTheme.typography.bodySmall,color=c.onSurfaceVariant)
        if(intervals.isEmpty())Text("Complete two full fills to see measured intervals.",style=MaterialTheme.typography.bodyMedium,color=c.onSurfaceVariant)
        else intervals.forEach{interval->
            Column(Modifier.fillMaxWidth(),verticalArrangement=Arrangement.spacedBy(4.dp)){
                Text("${dateFormat.format(java.util.Date(interval.startMs))} – ${dateFormat.format(java.util.Date(interval.endMs))}",style=MaterialTheme.typography.labelMedium,color=c.onSurfaceVariant)
                Text("${number(interval.kmPerL)} km/L",style=MaterialTheme.typography.headlineSmall,color=c.primary,fontWeight=FontWeight.Bold)
                Text("${number(interval.distanceKm)} km · ${number(interval.litres)} L · ${amount(interval.costPerKm)}/km",style=MaterialTheme.typography.bodySmall)
                HorizontalDivider(color=c.outlineVariant)
            }
        }
    }
}

@Composable private fun RefuelCorrectionDialog(entry:RefuelEntry,onClose:()->Unit,onSave:(Double,Double,Double,Boolean)->Boolean){
    val linked=entry.id.startsWith("lumafin:")
    var km by remember(entry){mutableStateOf(entry.odometerKm.toString())}
    var litres by remember(entry){mutableStateOf(entry.litres.toString())}
    var cost by remember(entry){mutableStateOf(entry.cost.toString())}
    var full by remember(entry){mutableStateOf(entry.full)}
    var error by remember(entry){mutableStateOf(false)}
    AlertDialog(onDismissRequest=onClose,
        title={Text("Correct refuel")},
        text={Column(Modifier.verticalScroll(rememberScrollState()),verticalArrangement=Arrangement.spacedBy(8.dp)){
            Text(if(linked)"Correct measured data. Linked payment amount, date and identity are preserved." else "Correct the recorded odometer, litres or amount. The original date is preserved.",style=MaterialTheme.typography.bodyMedium)
            OutlinedTextField(km,{km=it;error=false},label={Text("Odometer (km)")},singleLine=true,keyboardOptions=KeyboardOptions(keyboardType=KeyboardType.Decimal),modifier=Modifier.fillMaxWidth().testTag("refuel-correction-km"))
            OutlinedTextField(litres,{litres=it;error=false},label={Text("Litres")},singleLine=true,keyboardOptions=KeyboardOptions(keyboardType=KeyboardType.Decimal),modifier=Modifier.fillMaxWidth())
            OutlinedTextField(cost,{cost=it;error=false},label={Text("Total paid (₹)")},singleLine=true,readOnly=linked,keyboardOptions=KeyboardOptions(keyboardType=KeyboardType.Decimal),modifier=Modifier.fillMaxWidth())
            LumaToggle("Filled to full tank",full,{full=it;error=false},Modifier.fillMaxWidth())
            if(error)Text("Check actual values and chronological odometer order. No record was changed.",color=MaterialTheme.colorScheme.error)
        }},
        confirmButton={TextButton(onClick={error=!onSave(km.toDoubleOrNull()?:Double.NaN,litres.toDoubleOrNull()?:Double.NaN,if(linked)entry.cost else cost.toDoubleOrNull()?:Double.NaN,full)},modifier=Modifier.heightIn(min=48.dp)){Text("Save correction")}},
        dismissButton={TextButton(onClick=onClose,modifier=Modifier.heightIn(min=48.dp)){Text("Cancel")}})
}

/** An opt-in local instrument log, not route guidance or an OBD odometer. */
private fun tripDuration(ms:Long):String{
    val seconds=ms/1000
    return if(seconds>=3600)"${seconds/3600}h ${(seconds%3600)/60}m" else "${seconds/60}m ${seconds%60}s"
}
@Composable private fun LocalTripHistory(state:LocalTripState,onArm:(Boolean)->Unit,onClear:()->Unit,canArm:Boolean,onTrace:(Boolean)->Unit,canReview:Boolean,motionStatus:RoadMotionState,onCalibrate:()->Unit,onDisable:()->Unit){
    val c=MaterialTheme.colorScheme
    val retro=LocalShellStyle.current==ShellStyle.RETRO
    var confirmClear by remember{mutableStateOf(false)}
    var replayId by remember{mutableStateOf<String?>(null)}
    LaunchedEffect(canReview,state.armed){if(!canReview||state.armed)replayId=null}
    Column(Modifier.fillMaxWidth().testTag("local-trip-history"),verticalArrangement=Arrangement.spacedBy(8.dp)){
        Text(if(retro)"TRIP LOG" else "Trip log",style=MaterialTheme.typography.titleLarge)
        Text(when{state.recording->"Recording device movement";state.armed->"Waiting for sustained movement";else->"Not recording"},color=c.primary,style=MaterialTheme.typography.titleMedium)
        Text("Enable while parked. Records GPS speed-derived summaries only while LumaOS stays open. Stops when the launcher leaves the foreground. No transfer or OBD odometer reading.",style=MaterialTheme.typography.bodySmall)
        if(!state.armed){
            LumaToggle("Save relative path (optional)",state.traceEnabled,onTrace,Modifier.fillMaxWidth().testTag("trip-trace-consent"),enabled=canArm)
            Text("Keeps only a relative path shape for parked review, not absolute coordinates. The shape can still reveal travel patterns. Off by default; cleared with trip history.",style=MaterialTheme.typography.bodySmall,color=c.onSurfaceVariant)
        }else if(state.traceEnabled)Text("Relative path recording enabled for this session.",style=MaterialTheme.typography.bodySmall)
        LumaAction(if(state.armed)"Stop recording" else "Enable trip recording",{onArm(!state.armed)},Modifier.fillMaxWidth().testTag("trip-recording-toggle"),enabled=state.armed||canArm,primary=state.armed)
        if(!canArm&&!state.armed)Text("Park and restore precise GPS access before enabling.",style=MaterialTheme.typography.bodySmall)
        TripMotionPanel(motionStatus,state.armed,canArm,onCalibrate,onDisable)
        if(state.history.isEmpty())Text("No completed trips recorded.",color=c.onSurfaceVariant)
        else {
            Text("Recent trips · ${state.history.size} saved",style=MaterialTheme.typography.labelLarge)
            state.history.take(10).forEach{trip->
                HorizontalDivider(color=c.outlineVariant)
                Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.spacedBy(8.dp),verticalAlignment=Alignment.CenterVertically){
                    Column(Modifier.weight(1f)){
                        Text(java.text.DateFormat.getDateTimeInstance(java.text.DateFormat.SHORT,java.text.DateFormat.SHORT).format(java.util.Date(trip.startedAtMs)),style=MaterialTheme.typography.bodyMedium)
                        Text("Moving ${tripDuration(trip.movingMs)} · crawling ${tripDuration(trip.crawlingMs)}",style=MaterialTheme.typography.bodySmall)
                        Text("Stopped ${tripDuration(trip.stoppedMs)} · uncertain ${tripDuration(trip.unknownMs)}",style=MaterialTheme.typography.bodySmall,color=c.onSurfaceVariant)
                    }
                    V4Metric(String.format(Locale.getDefault(),"%.1f km",trip.estimatedMetres/1000.0),"Estimated",Modifier.widthIn(min=84.dp,max=120.dp))
                }
                trip.motion?.let{m->
                    Text("Motion observed ${tripDuration(m.observedMs)} · ${m.impulses} possible disturbances",style=MaterialTheme.typography.bodySmall)
                    Text(String.format(Locale.getDefault(),"Dynamic acceleration RMS %.2f m/s² · peak %.2f m/s²",m.rmsMps2,m.peakMps2),style=MaterialTheme.typography.bodySmall,color=c.onSurfaceVariant)
                }
                trip.trace?.let{trace->
                    LumaAction(if(replayId==trip.id)"Close path replay" else "Review recorded path",{replayId=if(replayId==trip.id)null else trip.id},enabled=canReview&&!state.armed)
                    if(replayId==trip.id&&canReview&&!state.armed)RelativeTripReplay(trace)
                }
            }
            Text("Showing up to 10 of the latest 100 summaries. Uncertain time includes speed-band transitions and GPS gaps. Gaps are excluded from distance.",style=MaterialTheme.typography.bodySmall)
            LumaAction("Clear trip history",{confirmClear=true},enabled=!state.armed)
        }
    }
    if(confirmClear)AlertDialog(onDismissRequest={confirmClear=false},title={Text("Clear trip history?")},text={Text("Only local trip summaries will be removed; refuelling records are retained.")},
        confirmButton={TextButton(onClick={confirmClear=false;if(!state.armed)onClear()}){Text("Clear")}},dismissButton={TextButton(onClick={confirmClear=false}){Text("Cancel")}})
}

/** Historic samples, not a live map. No interpolation, timer or animation. */
@OptIn(ExperimentalLayoutApi::class)
@Composable internal fun RelativeTripReplay(trace:TripTrace){
    if(!trace.valid())return
    var sample by remember(trace){mutableIntStateOf(0)}
    var inspectRadius by remember(trace){mutableStateOf<Int?>(null)}
    val summary=remember(trace){traceSpatialSummary(trace)}?:return
    val within=remember(trace,sample,inspectRadius){inspectRadius?.let{traceSamplesWithinRadius(trace,sample,it.toDouble())}}
    val c=MaterialTheme.colorScheme
    val points=trace.points
    val minX=remember(trace){points.minOf{it.eastM}}
    val maxX=remember(trace){points.maxOf{it.eastM}}
    val minY=remember(trace){points.minOf{it.northM}}
    val maxY=remember(trace){points.maxOf{it.northM}}
    Column(Modifier.fillMaxWidth().testTag("relative-trip-replay"),verticalArrangement=Arrangement.spacedBy(8.dp)){
        Text("Recorded GPS path · schematic",style=MaterialTheme.typography.titleMedium)
        Text("Historical samples only. Breaks mark unknown movement; no map or turn guidance.",style=MaterialTheme.typography.bodySmall)
        Canvas(Modifier.fillMaxWidth().height(188.dp).background(c.surfaceContainerLow).clipToBounds().semantics{contentDescription="Relative path; selected sample ${sample+1} of ${points.size}"}){
            val inset=16.dp.toPx()
            val spanX=(maxX-minX).coerceAtLeast(1.0);val spanY=(maxY-minY).coerceAtLeast(1.0)
            val scale=minOf((size.width-2*inset).coerceAtLeast(1f)/spanX,(size.height-2*inset).coerceAtLeast(1f)/spanY)
            fun position(p:TripTracePoint)=Offset((size.width/2+(p.eastM-(minX+maxX)/2)*scale).toFloat(),(size.height/2-(p.northM-(minY+maxY)/2)*scale).toFloat())
            inspectRadius?.let{radius->
                val radiusPx=(radius*scale).toFloat()
                val centre=position(points[sample])
                drawCircle(c.primary.copy(alpha=.12f),radiusPx,centre)
                drawCircle(c.primary.copy(alpha=.75f),radiusPx,centre,style=Stroke(1.5.dp.toPx()))
                val radiusSquared=radius.toDouble()*radius
                for(point in points){
                    val dx=point.eastM-points[sample].eastM;val dy=point.northM-points[sample].northM
                    if(dx*dx+dy*dy<=radiusSquared)drawCircle(c.primary.copy(alpha=.7f),2.dp.toPx(),position(point))
                }
            }
            for(i in 1 until points.size){
                if(!points[i].breakBefore)drawLine(if(i<=sample)c.primary else c.onSurfaceVariant.copy(alpha=.5f),position(points[i-1]),position(points[i]),strokeWidth=3.dp.toPx())
            }
            drawCircle(c.onSurfaceVariant,4.dp.toPx(),position(points.first()))
            drawCircle(c.primary,6.dp.toPx(),position(points[sample]))
        }
        LumaSlider(sample.toFloat(),{sample=it.roundToInt().coerceIn(points.indices)},0f..points.lastIndex.toFloat(),"Recorded sample",Modifier.fillMaxWidth().testTag("trip-replay-scrub"))
        Text("Sample ${sample+1}/${points.size} · ${tripDuration(points[sample].elapsedMs)} since first sample",style=MaterialTheme.typography.bodyMedium)
        Text("Connected sample path: "+(summary.connectedPathMetres?.let{String.format(Locale.getDefault(),"%.0f m",it)}?:"—")+" · ${summary.segmentCount} recorded segments",
            style=MaterialTheme.typography.bodySmall,color=c.onSurfaceVariant,modifier=Modifier.testTag("trace-spatial-summary"))
        Text("Inspect around selected sample",style=MaterialTheme.typography.labelLarge)
        FlowRow(horizontalArrangement=Arrangement.spacedBy(6.dp)){
            listOf(50,100,250).forEach{radius->
                FilterChip(selected=inspectRadius==radius,onClick={inspectRadius=if(inspectRadius==radius)null else radius},
                    label={Text("$radius m")},modifier=Modifier.heightIn(min=48.dp).testTag("trip-radius-$radius"))
            }
        }
        inspectRadius?.let{radius->
            Text(within?.let{"$it recorded samples within $radius m"}?:"Area measurement unavailable",style=MaterialTheme.typography.bodyMedium,modifier=Modifier.testTag("trip-radius-count"))
            Text("Relative positions only; sample count is not travel time, traffic or a road condition.",style=MaterialTheme.typography.bodySmall,color=c.onSurfaceVariant)
        }
        if(trace.truncated)Text("Partial path: recording limit reached.",color=c.onSurfaceVariant,style=MaterialTheme.typography.bodySmall)
    }
}

@Composable internal fun TripMotionPanel(status:RoadMotionState,armed:Boolean,canCalibrate:Boolean,onCalibrate:()->Unit,onDisable:()->Unit){
    val c=MaterialTheme.colorScheme
    val retro=LocalShellStyle.current==ShellStyle.RETRO
    Column(Modifier.fillMaxWidth().testTag("trip-motion-status"),verticalArrangement=Arrangement.spacedBy(8.dp)){
        HorizontalDivider(color=c.outlineVariant)
        Text(if(retro)"MOTION OBSERVATION" else "Motion observation",style=MaterialTheme.typography.titleMedium)
        Text(status.message,style=MaterialTheme.typography.bodySmall,color=c.onSurfaceVariant)
        if(!armed&&status.phase!=RoadMotionPhase.UNAVAILABLE){
            when(status.phase){
                RoadMotionPhase.CALIBRATING->LumaAction("Cancel calibration",onDisable)
                RoadMotionPhase.READY->LumaAction("Disable motion observation",onDisable)
                else->LumaAction("Calibrate mounted sensor",onCalibrate,enabled=canCalibrate)
            }
        }
        Text("Optional: calibrate while parked, then keep the device fixed. Reports acceleration magnitude and possible disturbances, not confirmed bumps or a driving score.",style=MaterialTheme.typography.bodySmall)
    }
}
