package com.lumaos.launcher.core

import com.luma.shared.carlink.FuelPayment
import kotlin.math.abs
import kotlin.math.roundToLong

/** Offer only exact-amount, nearby-time manual records. The user chooses; no
 * transaction is automatically imported or inferred as litres/odometer. */
fun linkedFuelId(payment:FuelPayment)="lumafin:"+payment.id
fun candidateRefuels(entries:List<RefuelEntry>,payment:FuelPayment):List<RefuelEntry>{
    if(!payment.valid()||payment.netMinor<=0||entries.any{it.id==linkedFuelId(payment)})return emptyList()
    return entries.filter{it.valid()&&!it.id.startsWith("lumafin:")&&
        abs(it.timeMs-payment.atMs)<=12*60*60*1000L&&
        (it.cost*100).roundToLong()==payment.netMinor}
        .sortedBy{abs(it.timeMs-payment.atMs)}
}
fun associateFuelPayment(entries:List<RefuelEntry>,manualId:String,payment:FuelPayment):List<RefuelEntry>?{
    if(candidateRefuels(entries,payment).none{it.id==manualId})return null
    return entries.map{if(it.id==manualId)it.copy(id=linkedFuelId(payment))else it}
}
/** Reconciled amounts may change after refunds; flag the difference rather than
 * rewriting historical measured refuelling or counting a second payment. */
fun linkedFuelAmountChanged(entry:RefuelEntry,payment:FuelPayment):Boolean=
    payment.valid()&&entry.id==linkedFuelId(payment)&&(entry.cost*100).roundToLong()!=payment.netMinor
