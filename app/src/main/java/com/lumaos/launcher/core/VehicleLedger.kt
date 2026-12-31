package com.lumaos.launcher.core

import kotlin.math.roundToInt
import java.time.Instant
import java.time.YearMonth
import java.time.ZoneId

data class RefuelEntry(val id:String,val timeMs:Long,val odometerKm:Double,val litres:Double,val cost:Double,val full:Boolean){
    fun valid()=id.isNotBlank()&&timeMs>0&&odometerKm.isFinite()&&odometerKm in 0.0..10_000_000.0&&litres.isFinite()&&litres in 0.01..300.0&&cost.isFinite()&&cost in 0.0..100_000.0
}
data class FuelStatistics(val kmPerL:Double?,val costPerKm:Double?,val monthlySpend:Double,val completedKm:Double)
data class CompletedFuelInterval(val startMs:Long,val endMs:Long,val distanceKm:Double,val litres:Double,val cost:Double){
    val kmPerL:Double get()=distanceKm/litres
    val costPerKm:Double get()=cost/distanceKm
}
data class RecordedFuelMonth(val month:YearMonth,val spend:Double,val refuelCount:Int)

/** Only completed full-to-full intervals. Partial fills contribute litres and paid cost. */
fun completedFuelIntervals(entries:List<RefuelEntry>):List<CompletedFuelInterval>{
    val ordered=entries.filter{it.valid()}.sortedWith(compareBy<RefuelEntry>{it.timeMs}.thenBy{it.odometerKm})
    var start:RefuelEntry?=null
    var litres=0.0;var cost=0.0
    var previous:RefuelEntry?=null
    val completed=mutableListOf<CompletedFuelInterval>()
    for(entry in ordered){
        if(previous?.let{entry.odometerKm<it.odometerKm}==true){start=null;litres=0.0;cost=0.0}
        previous=entry
        if(start!=null){litres+=entry.litres;cost+=entry.cost}
        if(entry.full){
            val first=start
            if(first!=null){
                val km=entry.odometerKm-first.odometerKm
                if(km>0&&litres>0)completed+=CompletedFuelInterval(first.timeMs,entry.timeMs,km,litres,cost)
            }
            start=entry;litres=0.0;cost=0.0
        }
    }
    return completed
}
fun fuelStatistics(entries:List<RefuelEntry>,monthStart:Long,monthEnd:Long):FuelStatistics{
    val ordered=entries.filter{it.valid()}
    val completed=completedFuelIntervals(ordered)
    val distance=completed.sumOf{it.distanceKm};val totalLitres=completed.sumOf{it.litres};val totalCost=completed.sumOf{it.cost}
    return FuelStatistics(if(totalLitres>0)distance/totalLitres else null,if(distance>0)totalCost/distance else null,ordered.filter{it.timeMs in monthStart until monthEnd}.sumOf{it.cost},distance)
}
/** Empty months describe missing records, never a claim that no fuel was purchased. */
fun recordedFuelMonths(entries:List<RefuelEntry>,lastMonth:YearMonth,zone:ZoneId,months:Int=6):List<RecordedFuelMonth>{
    require(months in 1..12)
    val valid=entries.filter{it.valid()}.groupBy{YearMonth.from(Instant.ofEpochMilli(it.timeMs).atZone(zone))}
    return (months-1 downTo 0).map{offset->
        val month=lastMonth.minusMonths(offset.toLong())
        val records=valid[month].orEmpty()
        RecordedFuelMonth(month,records.sumOf{it.cost},records.size)
    }
}
/** Preserve source, timestamp and identity; linked payment cost stays reconciled to the
 * saved payment. Reject a change that would make the chronological odometer run backward. */
fun correctRefuel(entries:List<RefuelEntry>,id:String,km:Double,litres:Double,cost:Double,full:Boolean):List<RefuelEntry>?{
    if(entries.count{it.id==id}!=1||entries.any{!it.valid()})return null
    val original=entries.first{it.id==id}
    val corrected=original.copy(odometerKm=km,litres=litres,cost=cost,full=full)
    if(!corrected.valid()||original.id.startsWith("lumafin:")&&cost!=original.cost)return null
    val ordered=entries.map{if(it.id==id)corrected else it}
        .sortedWith(compareBy<RefuelEntry>{it.timeMs}.thenBy{it.odometerKm})
    return ordered.takeIf{list->list.zipWithNext().none{(a,b)->b.odometerKm<a.odometerKm}}
}
fun estimatedFuelRange(level:Float?,tank:Double?,economy:Double?):Int?{
    if(level==null||!level.isFinite()||level !in 0f..100f||tank==null||!tank.isFinite()||tank !in 1.0..300.0||economy==null||!economy.isFinite()||economy<=0)return null
    return (level/100.0*tank*economy).takeIf{it.isFinite()&&it<=10000}?.roundToInt()
}
fun instantFuelEconomy(speed:Float?,rate:Float?):Double?{
    if(speed==null||rate==null||!speed.isFinite()||!rate.isFinite()||speed<=0||rate<=0)return null
    return (speed.toDouble()/rate).takeIf{it.isFinite()&&it<=200}
}
fun parkingElapsed(start:Long,now:Long)=if(start>0&&now>=start)now-start else null
val defaultHomeOrder=listOf("Map","Phone","Music","Cockpit","Vehicle","Apps")
fun normalizeHomeOrder(raw:List<String>)=(raw.filter{it in defaultHomeOrder}.distinct()+defaultHomeOrder).distinct()
fun moveHomeTile(order:List<String>,at:Int,delta:Int):List<String>{
    val normalized=normalizeHomeOrder(order);val to=at+delta
    if(at !in normalized.indices||to !in normalized.indices)return normalized
    return normalized.toMutableList().apply{add(to,removeAt(at))}
}
