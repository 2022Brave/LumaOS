package com.lumaos.launcher.data
import android.content.Context

enum class FactoryRole(val label:String){RADIO("Factory radio"),PHONE("Factory Bluetooth"),PROJECTION("Factory phone projection"),CAMERA("Factory camera")}
class FactoryApps(context:Context){
    private val prefs=context.getSharedPreferences("luma_factory_apps",Context.MODE_PRIVATE)
    fun get(role:FactoryRole)=prefs.getString(role.name,null)
    fun set(role:FactoryRole,component:String?){prefs.edit().putString(role.name,component).apply()}
}
