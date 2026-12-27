package com.lumaos.launcher.data

import android.content.Context
import com.lumaos.launcher.core.RefuelEntry
import org.json.JSONArray
import org.json.JSONObject

/** Local, explicit user entries; never writes vehicle ECU data. */
class VehicleLedgerStore(context:Context){
    private val prefs=context.applicationContext.getSharedPreferences("vehicle_ledger",Context.MODE_PRIVATE)
    fun entries():List<RefuelEntry> = runCatching{
        val json=JSONArray(prefs.getString("refuels","[]"))
        List(json.length()){i->json.getJSONObject(i).let{RefuelEntry(it.getString("id"),it.getLong("at"),it.getDouble("km"),it.getDouble("litres"),it.getDouble("cost"),it.getBoolean("full"))}}.filter{it.valid()}
    }.getOrDefault(emptyList())
    fun append(entry:RefuelEntry):Boolean{
        if(!entry.valid())return false
        val list=entries()
        if(list.size>=5000||list.any{it.id==entry.id}||list.maxByOrNull{it.timeMs}?.let{entry.timeMs<it.timeMs||entry.odometerKm<it.odometerKm}==true)return false
        val array=JSONArray()
        (list+entry).forEach{array.put(JSONObject().put("id",it.id).put("at",it.timeMs).put("km",it.odometerKm).put("litres",it.litres).put("cost",it.cost).put("full",it.full))}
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
