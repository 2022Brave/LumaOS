package com.lumaos.launcher.data

import android.content.Context
import com.lumaos.launcher.core.RefuelEntry
import com.lumaos.launcher.core.associateFuelPayment
import com.lumaos.launcher.core.correctRefuel
import com.luma.shared.carlink.FuelPayment
import org.json.JSONArray
import org.json.JSONObject

/** Local, explicit user entries; never writes vehicle ECU data. */
class VehicleLedgerStore(context:Context){
    private val prefs=context.applicationContext.getSharedPreferences("vehicle_ledger",Context.MODE_PRIVATE)
    private fun readEntries():List<RefuelEntry> {
        val json=JSONArray(prefs.getString("refuels","[]"))
        return List(json.length()){i->json.getJSONObject(i).let{RefuelEntry(it.getString("id"),it.getLong("at"),it.getDouble("km"),it.getDouble("litres"),it.getDouble("cost"),it.getBoolean("full"))}}.filter{it.valid()}
    }
    fun entries():List<RefuelEntry> = runCatching{readEntries()}.getOrDefault(emptyList())
    @Synchronized fun append(entry:RefuelEntry):Boolean{
        if(!entry.valid())return false
        val list=runCatching{readEntries()}.getOrElse{return false}
        if(list.size>=5000||list.any{it.id==entry.id})return false
        val ordered=(list+entry).sortedWith(compareBy<RefuelEntry>{it.timeMs}.thenBy{it.odometerKm})
        if(ordered.zipWithNext().any{(a,b)->b.odometerKm<a.odometerKm})return false
        return writeEntries(ordered)
    }
    @Synchronized fun linkExisting(manualId:String,payment:FuelPayment):Boolean{
        val list=runCatching{readEntries()}.getOrElse{return false}
        val updated=associateFuelPayment(list,manualId,payment)?:return false
        return writeEntries(updated)
    }
    @Synchronized fun correct(id:String,km:Double,litres:Double,cost:Double,full:Boolean):Boolean{
        val list=runCatching{readEntries()}.getOrElse{return false}
        val updated=correctRefuel(list,id,km,litres,cost,full)?:return false
        return writeEntries(updated)
    }
    private fun writeEntries(ordered:List<RefuelEntry>):Boolean{
        val array=JSONArray()
        ordered.forEach{array.put(JSONObject().put("id",it.id).put("at",it.timeMs).put("km",it.odometerKm).put("litres",it.litres).put("cost",it.cost).put("full",it.full))}
        return prefs.edit().putString("refuels",array.toString()).commit()
    }
    fun tank()=prefs.getString("tank","").orEmpty()
    fun reminder(key:String)=prefs.getString("due_"+key,"").orEmpty()
    fun parkingStart()=prefs.getLong("parking",0L)
    fun setParking(start:Long)=prefs.edit().putLong("parking",start).apply()
    fun saveDetails(tank:String,reminders:Map<String,String>){
        prefs.edit().putString("tank",tank).apply{reminders.forEach{(k,v)->putString("due_"+k,v)}}.apply()
    }
}
