package com.lumaos.launcher.ui

import android.os.SystemClock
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
import kotlinx.coroutines.delay
import java.time.LocalDate
import java.time.ZoneId
import java.time.temporal.ChronoUnit
import java.util.UUID
import java.util.Locale

private fun number(value:Double?)=value?.let{String.format(Locale.getDefault(),"%.1f",it)}?:"—"
private fun amount(value:Double)=String.format(Locale.getDefault(),"₹%.2f",value)
@Composable fun V4VehicleAnalytics(onBack:()->Unit){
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
        LazyColumn(Modifier.fillMaxSize().padding(horizontal=16.dp),verticalArrangement=Arrangement.spacedBy(16.dp)){
            item{Row(Modifier.fillMaxWidth(),verticalAlignment=Alignment.CenterVertically){Text("Vehicle hub",style=MaterialTheme.typography.headlineMedium,modifier=Modifier.weight(1f));TextButton(onClick=onBack,modifier=Modifier.heightIn(min=48.dp)){Text("Engine")}}}
            item{Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.spacedBy(16.dp)){
                Column(Modifier.weight(1f)){Text(number(stats.kmPerL),style=MaterialTheme.typography.displaySmall,color=MaterialTheme.colorScheme.primary);Text("km/L · recorded")}
                Column(Modifier.weight(1f)){Text(range?.let{"$it km"}?:"—",style=MaterialTheme.typography.displaySmall);Text("Estimated range")}
            }}
            item{Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.spacedBy(16.dp)){
                Column(Modifier.weight(1f)){Text(amount(stats.monthlySpend),style=MaterialTheme.typography.headlineSmall);Text("This month")}
                Column(Modifier.weight(1f)){Text(stats.costPerKm?.let{amount(it)}?:"—",style=MaterialTheme.typography.headlineSmall);Text("Cost / km")}
            }}
            item{Text("Live economy: "+(economy?.let{"${number(it)} km/L"}?:"Unavailable")+" · requires fresh speed and fuel-rate PIDs.");Text("Recorded economy needs two full fills; range also needs tank capacity and live fuel level.",style=MaterialTheme.typography.bodySmall)}
            item{FinanceLinkPanel{payment->
                val linked=entries.firstOrNull{it.id==linkedFuelId(payment)}
                if(linked!=null)status=if(linkedFuelAmountChanged(linked,payment))"Linked refuel amount differs from current net payment (refund or adjustment). Saved measurement unchanged." else "This fuel payment is already linked to a refuel."
                else if(payment.netMinor<=0)status="Fully refunded payment; no new refuel can be linked."
                else{selectedPayment=payment;separateRefuel=false;km="";litres="";cost=java.math.BigDecimal.valueOf(payment.netMinor,2).toPlainString();editing=true;status="Payment selected. Review matching records or enter actual odometer and litres."}
            }}
            if(status.isNotBlank())item{Text(status,color=MaterialTheme.colorScheme.primary)}
            item{Button(onClick={editing=!editing;if(selectedPayment!=null){selectedPayment=null;cost=""}},modifier=Modifier.fillMaxWidth().heightIn(min=56.dp)){Text(if(editing)"Close refuel form" else "Log refuelling")}}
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
                    Row(verticalAlignment=Alignment.CenterVertically){Checkbox(full,{full=it});Text("Filled to full tank")}
                    Button(enabled=candidates.isEmpty()||separateRefuel,onClick={
                        val payment=selectedPayment
                        val entry=RefuelEntry(payment?.let{"lumafin:"+it.id}?:UUID.randomUUID().toString(),payment?.atMs?:System.currentTimeMillis(),km.toDoubleOrNull()?:Double.NaN,litres.toDoubleOrNull()?:Double.NaN,cost.toDoubleOrNull()?:Double.NaN,full)
                        if(store.append(entry)){entries=store.entries();km="";litres="";cost="";editing=false;selectedPayment=null;status="Refuel saved"}else status="Check numbers, date and odometer order; the same payment can only be linked once."
                    },modifier=Modifier.fillMaxWidth().heightIn(min=48.dp)){Text("Save refuel")}
                }
            }
            item{
                val ms=parkingElapsed(parking,wall)
                Text("Parking timer",style=MaterialTheme.typography.titleLarge)
                Text(if(ms!=null)String.format(Locale.ROOT,"%02d:%02d:%02d",ms/3600000,(ms/60000)%60,(ms/1000)%60) else if(parking>0)"Clock changed" else "Not running",style=MaterialTheme.typography.headlineLarge)
                FilledTonalButton(onClick={parking=if(parking>0)0L else System.currentTimeMillis();store.setParking(parking)},modifier=Modifier.heightIn(min=56.dp)){Text(if(parking>0)"Stop timer" else "Start parking timer")}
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
                Column{Text("${number(entry.litres)} L · ${amount(entry.cost)}",style=MaterialTheme.typography.titleMedium);Text("${number(entry.odometerKm)} km · "+(if(entry.full)"Full" else "Partial")+" · "+java.text.DateFormat.getDateInstance().format(java.util.Date(entry.timeMs)),style=MaterialTheme.typography.bodySmall);HorizontalDivider()}
            }
            item{Spacer(Modifier.height(8.dp))}
        }
    }
}
