package com.lumaos.launcher.data
import android.content.Context
import com.lumaos.launcher.core.*
class CockpitPreferences(context:Context){
    private val prefs=context.getSharedPreferences("luma_cockpit",Context.MODE_PRIVATE)
    private inline fun <reified E:Enum<E>> read(prefix:String,key:String,default:E):E=enumValues<E>().firstOrNull{it.name==prefs.getString(prefix+key,null)}?:default
    fun load(prefix:String=""):CockpitConfig=CockpitConfig(read(prefix,"layout",CockpitLayout.SPLIT),readMusic(prefix),read(prefix,"dock",DockSide.LEFT),prefs.getBoolean(prefix+"mapFirst",true),prefs.getFloat(prefix+"fraction",0.64f),read(prefix,"motion",MotionMode.ADAPTIVE),read(prefix,"family",VisualFamily.SIGNATURE)).sanitized()
    private fun readMusic(prefix:String):MusicStyle {
        val key=prefix+"music"
        val stored=prefs.getString(key,null)
        val style=musicStyleFromPreference(stored)
        if(stored!=null && stored!=style.name)prefs.edit().putString(key,style.name).apply()
        return style
    }
    fun save(value:CockpitConfig,prefix:String=""){
        val c=value.sanitized()
        prefs.edit().putString(prefix+"layout",c.layout.name).putString(prefix+"music",c.music.name).putString(prefix+"dock",c.dock.name).putBoolean(prefix+"mapFirst",c.mapFirst).putFloat(prefix+"fraction",c.mapFraction).putString(prefix+"motion",c.motion.name).putString(prefix+"family",c.family.name).apply()
    }
    fun hasPersonal()=prefs.contains("personal_layout")
}
