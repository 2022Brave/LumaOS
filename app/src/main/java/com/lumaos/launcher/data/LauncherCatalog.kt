package com.lumaos.launcher.data

import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.drawable.Drawable
import android.util.Xml
import org.xmlpull.v1.XmlPullParser
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

data class Launchable(val component:String,val label:String,val packageName:String,val icon:Bitmap?)
data class IconPack(val packageName:String,val label:String)
class LauncherCatalog(context:Context){
    private val app=context.applicationContext
    private val pm=app.packageManager
    private val prefs=app.getSharedPreferences("luma_apps",Context.MODE_PRIVATE)
    fun pinned()=prefs.getStringSet("pinned",emptySet()).orEmpty().toSet()
    fun hidden()=prefs.getStringSet("hidden",emptySet()).orEmpty().toSet()
    fun pack()=prefs.getString("pack","").orEmpty()
    fun setPack(value:String){prefs.edit().putString("pack",value).apply()}
    fun preferredMusic():String?=prefs.getString("preferred_music",null)?.takeIf{it.isNotBlank()}
    fun setPreferredMusic(component:String?){prefs.edit().putString("preferred_music",component).apply()}
    fun recent():List<String> = prefs.getString("recent_list","")
        .orEmpty().split('\n').map{it.trim()}.filter{it.isNotBlank()}.distinct().take(6)
    private fun recordRecent(id:String){
        val next=(listOf(id)+recent().filterNot{it==id}).take(6)
        prefs.edit().putString("recent_list",next.joinToString("\n")).apply()
    }
    fun pin(id:String){val p=pinned().toMutableSet();if(!p.remove(id)){if(p.size>=8)return;p.add(id)};prefs.edit().putStringSet("pinned",p).apply()}
    fun hide(id:String){val h=hidden().toMutableSet();if(!h.remove(id))h.add(id);prefs.edit().putStringSet("hidden",h).apply()}
    suspend fun packs():List<IconPack> = withContext(Dispatchers.IO){
        listOf("org.adw.launcher.THEMES","com.novalauncher.THEME","com.anddoes.launcher.THEME").flatMap{action->
            pm.queryIntentActivities(Intent(action),0).map{IconPack(it.activityInfo.packageName,it.loadLabel(pm).toString())}
        }.distinctBy{it.packageName}.sortedBy{it.label.lowercase()}
    }
    private fun appFilter(pack:String):Map<String,String>{
        if(pack.isBlank())return emptyMap()
        return runCatching{
            val res=pm.getResourcesForApplication(pack)
            val id=res.getIdentifier("appfilter","xml",pack)
            val output=mutableMapOf<String,String>()
            fun parse(parser:XmlPullParser){
                var event=parser.eventType
                var visited=0
                while(event!=XmlPullParser.END_DOCUMENT&&visited++<100000&&output.size<20000){
                    if(event==XmlPullParser.START_TAG&&parser.name=="item"){
                        val component=parser.getAttributeValue(null,"component")?.removePrefix("ComponentInfo{")?.removeSuffix("}")
                        val drawable=parser.getAttributeValue(null,"drawable")
                        val normalized=component?.let{ComponentName.unflattenFromString(it)?.flattenToString()}
                        if(normalized!=null&&!drawable.isNullOrBlank()&&drawable.length<=128)output[normalized]=drawable
                    }
                    event=parser.next()
                }
            }
            if(id!=0)res.getXml(id).use{parse(it)}else res.assets.open("appfilter.xml").use{input->val parser=Xml.newPullParser();parser.setInput(input,"UTF-8");parse(parser)}
            output
        }.getOrDefault(emptyMap())
    }
    private fun bitmap(drawable:Drawable?):Bitmap?=runCatching{
        if(drawable==null)return@runCatching null
        val b=Bitmap.createBitmap(96,96,Bitmap.Config.ARGB_8888)
        drawable.setBounds(0,0,96,96);drawable.draw(Canvas(b));b
    }.getOrNull()
    @Volatile private var lastApps:Pair<String,List<Launchable>>?=null
    fun cachedApps():List<Launchable>?=lastApps?.takeIf{it.first==pack()}?.second
    suspend fun apps():List<Launchable> = withContext(Dispatchers.IO){
        val chosen=pack()
        val mapping=appFilter(chosen)
        val res=if(chosen.isBlank())null else runCatching{pm.getResourcesForApplication(chosen)}.getOrNull()
        pm.queryIntentActivities(Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER),0)
            .filter{it.activityInfo.packageName!=app.packageName&&it.activityInfo.exported&&it.activityInfo.enabled}
            .distinctBy{it.activityInfo.packageName+"/"+it.activityInfo.name}
            .sortedBy{it.loadLabel(pm).toString().lowercase()}
            .take(500).map{info->
                val activity=info.activityInfo
                val id=ComponentName(activity.packageName,activity.name).flattenToString()
                val custom=mapping[id]?.let{name->runCatching{
                    val drawableId=res?.getIdentifier(name,"drawable",chosen)?:0
                    if(drawableId!=0)res?.getDrawable(drawableId,null)else null
                }.getOrNull()}
                Launchable(id,info.loadLabel(pm).toString(),activity.packageName,bitmap(custom?:runCatching{info.loadIcon(pm)}.getOrNull()))
            }.also{lastApps=chosen to it}
    }
    fun launch(id:String):Boolean=runCatching{
        val component=ComponentName.unflattenFromString(id)?:return false
        app.startActivity(Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER).setComponent(component).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
        recordRecent(id)
        true
    }.getOrDefault(false)
}
