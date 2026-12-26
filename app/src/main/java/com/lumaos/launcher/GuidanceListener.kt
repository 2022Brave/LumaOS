package com.lumaos.launcher

import android.app.Notification
import android.content.Context
import android.os.Handler
import android.os.Looper
import android.service.notification.NotificationListenerService
import android.service.notification.StatusBarNotification
import android.view.View
import android.view.ViewGroup
import android.widget.FrameLayout
import android.widget.TextView
import com.lumaos.launcher.core.*
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow

object GuidanceBus {
    private val _session=MutableStateFlow(ExternalNavigationSession())
    val session=_session.asStateFlow()
    private val _connected=MutableStateFlow(false)
    val connected=_connected.asStateFlow()
    @Volatile private var refreshAction:(()->Unit)?=null
    fun bindRefresh(action:(()->Unit)?){refreshAction=action}
    fun requestRefresh(){refreshAction?.invoke()}
    fun connection(connected:Boolean){_connected.value=connected;if(!connected){refreshAction=null;snapshot(emptyList())}}
    private var preferred:Provider?=null
    private var latest:List<NotificationSample> = emptyList()
    private var phoneSample:NotificationSample?=null
    fun phoneSnapshot(sample:NotificationSample?){phoneSample=sample;publishSession()}
    private fun publishSession(){_session.value=GuidanceReducer.session(latest+listOfNotNull(phoneSample),preferred)}
    internal fun replacing(key:String,posted:NotificationSample?):List<NotificationSample> =
        mergeGuidanceEvent(latest,key,posted)
    fun prefer(provider:Provider?){preferred=provider;publishSession()}
    fun snapshot(samples:List<NotificationSample>){latest=samples;publishSession()}
}
/** A callback supersedes just its own key, even when a fresh binder snapshot is unavailable. */
internal fun mergeGuidanceEvent(previous:List<NotificationSample>,key:String,posted:NotificationSample?):List<NotificationSample>{
    val others=previous.filterNot{it.key==key}
    return if(posted==null||posted.key!=key||GuidanceReducer.parse(posted)==null)others else others+posted
}

class GuidanceListener:NotificationListenerService(){
    private val handler=Handler(Looper.getMainLooper())
    private val health=GuidanceRefreshHealth()
    private val tick=object:Runnable{
        override fun run(){
            refresh()
            MediaBridge.refresh()
            val delayMs=if(GuidanceBus.session.value.active)4000L else 15000L
            handler.postDelayed(this,delayMs)
        }
    }
    override fun onListenerConnected(){
        super.onListenerConnected()
        EventLog.record("EXT_NAV","listener_connected")
        MediaBridge.connect(this,android.content.ComponentName(this,GuidanceListener::class.java))
        GuidanceBus.connection(true)
        GuidanceBus.bindRefresh{handler.post{refresh()}}
        handler.removeCallbacks(tick)
        tick.run()
    }
    override fun onNotificationPosted(sbn:StatusBarNotification){
        if(!GuidanceBus.connected.value||Provider.fromPackage(sbn.packageName)==null)return
        publish(GuidanceBus.replacing(sbn.key,sample(sbn)))
    }
    override fun onNotificationRemoved(sbn:StatusBarNotification){
        if(!GuidanceBus.connected.value||Provider.fromPackage(sbn.packageName)==null)return
        publish(GuidanceBus.replacing(sbn.key,null))
    }
    override fun onListenerDisconnected(){
        EventLog.record("EXT_NAV","listener_disconnected")
        GuidanceBus.bindRefresh(null)
        MediaBridge.disconnect()
        handler.removeCallbacksAndMessages(null)
        health.recovered()
        GuidanceBus.connection(false)
        super.onListenerDisconnected()
    }
    override fun onDestroy(){
        GuidanceBus.bindRefresh(null)
        MediaBridge.disconnect()
        handler.removeCallbacksAndMessages(null)
        health.recovered()
        GuidanceBus.connection(false)
        super.onDestroy()
    }

    private var lastGoogleState=""
    private fun googleState(state:String){
        if(BuildConfig.DEBUG&&lastGoogleState!=state){
            lastGoogleState=state
            EventLog.record("EXT_NAV","google=$state")
        }
    }
    private fun refresh(){
        if(!GuidanceBus.connected.value)return
        val notifications=runCatching{activeNotifications}.getOrNull()
        if(notifications==null){
            googleState("read_failed")
            if(health.failed()){
                EventLog.record("EXT_NAV","active_notifications_unavailable_cleared")
                GuidanceBus.snapshot(emptyList())
            }
            return
        }
        health.recovered()
        val candidates=notifications.filter{Provider.fromPackage(it.packageName)!=null}
        val accepted=candidates.mapNotNull{sample(it)}.filter{GuidanceReducer.parse(it)!=null}
        publish(accepted)
        googleState(when {
            notifications.isEmpty()->"empty"
            candidates.none{it.packageName==Provider.GOOGLE.packageName}->"absent"
            accepted.none{it.pkg==Provider.GOOGLE.packageName}->"rejected"
            GuidanceBus.session.value.guidance?.provider!=Provider.GOOGLE->"filtered"
            else->"selected"
        })
    }
    private fun sample(sbn:StatusBarNotification)=runCatching{adaptGuidance(this,sbn)}.getOrNull()
    private fun publish(samples:List<NotificationSample>){
        val prevActive=GuidanceBus.session.value.active
        val prevProvider=GuidanceBus.session.value.guidance?.provider
        GuidanceBus.snapshot(samples)
        val nextSession=GuidanceBus.session.value
        if(nextSession.active!=prevActive||nextSession.guidance?.provider!=prevProvider){
            EventLog.record("EXT_NAV",if(nextSession.active)"active=${nextSession.guidance?.provider?.name?:"FILTERED"} count=${nextSession.activeProviders.size}" else "cleared")
        }
    }
}

/** Same adapter for callbacks and reconnect snapshots. Android postTime orders updates,
 * whereas Notification.when can be an ETA supplied by the provider. */
internal fun adaptGuidance(context:Context,sbn:StatusBarNotification):NotificationSample {
    val n=sbn.notification
    val e=n.extras
    val ongoing=(n.flags and (Notification.FLAG_ONGOING_EVENT or Notification.FLAG_FOREGROUND_SERVICE))!=0
    val summary=(n.flags and Notification.FLAG_GROUP_SUMMARY)!=0
    val titleParts=listOfNotNull(
        e?.getCharSequence(Notification.EXTRA_TITLE_BIG)?.toString(),
        e?.getCharSequence(Notification.EXTRA_TITLE)?.toString()
    ).map{it.trim()}.filter{it.isNotBlank()}.distinct()
    val detailParts=buildList{
        e?.getCharSequence(Notification.EXTRA_BIG_TEXT)?.toString()?.let(::add)
        e?.getCharSequence(Notification.EXTRA_TEXT)?.toString()?.let(::add)
        e?.getCharSequenceArray(Notification.EXTRA_TEXT_LINES)?.forEach{line->line?.toString()?.let(::add)}
        e?.getCharSequence(Notification.EXTRA_SUB_TEXT)?.toString()?.let(::add)
        e?.getCharSequence(Notification.EXTRA_INFO_TEXT)?.toString()?.let(::add)
        e?.getCharSequence(Notification.EXTRA_SUMMARY_TEXT)?.toString()?.let(::add)
    }.map{it.trim()}.filter{it.isNotBlank()}.distinct()
    var title=titleParts.firstOrNull{!isGenericNavTitle(it)}?:titleParts.firstOrNull().orEmpty()
    var detail=detailParts.filterNot{it==title}.joinToString(" · ")
    val hasStandardGuidance=!isGenericNavTitle(title)&&detail.isNotBlank()
    if(!hasStandardGuidance&&ongoing&&!summary){
        val remote=extractRemoteText(context,sbn.packageName,n)
        if(remote.isNotEmpty()){
            if(isGenericNavTitle(title)){
                title=remote.first()
                detail=(remote.drop(1)+detailParts).map{it.trim()}.filter{it.isNotBlank()&&it!=title}.distinct().joinToString(" · ")
            }else{
                detail=(detailParts+remote).map{it.trim()}.filter{it.isNotBlank()&&it!=title}.distinct().joinToString(" · ")
            }
        }
    }
    if(isGenericNavTitle(title)){
        val instruction=detail.split(" · ").firstOrNull{!isGenericNavTitle(it)}
        if(instruction!=null){
            title=instruction
            detail=detail.split(" · ").filter{it!=title}.joinToString(" · ")
        }
    }
    return NotificationSample(
        sbn.packageName,sbn.key,n.category,n.channelId,
        ongoing,summary,title,detail,sbn.postTime
    )
}

/** Safe fallback for Google Maps/Waze custom RemoteViews using public SDK inflation only. */
@Suppress("DEPRECATION")
private fun extractRemoteText(context:Context,pkg:String,notification:Notification):List<String>{
    val remote=notification.bigContentView?:notification.contentView?:return emptyList()
    return runCatching{
        val targetContext=runCatching{context.createPackageContext(pkg,Context.CONTEXT_RESTRICTED)}.getOrDefault(context)
        val root=FrameLayout(targetContext)
        val inflated=remote.apply(targetContext,root)
        val texts=ArrayList<String>(8)
        val queue=ArrayDeque<View>()
        queue.add(inflated)
        var visited=0
        while(queue.isNotEmpty()&&visited++<60&&texts.size<8){
            val v=queue.removeFirst()
            if(v.visibility!=View.VISIBLE)continue
            if(v is TextView){
                val value=v.text?.toString()?.trim().orEmpty()
                if(value.isNotBlank()&&value.length<=180&&value !in texts)texts.add(value)
            }else if(v is ViewGroup){
                for(i in 0 until v.childCount)queue.addLast(v.getChildAt(i))
            }
        }
        texts
    }.getOrDefault(emptyList())
}
