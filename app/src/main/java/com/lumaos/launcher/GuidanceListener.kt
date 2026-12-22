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
    fun prefer(provider:Provider?){preferred=provider;_session.value=GuidanceReducer.session(latest,preferred)}
    fun snapshot(samples:List<NotificationSample>){latest=samples;_session.value=GuidanceReducer.session(samples,preferred)}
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
    override fun onNotificationPosted(sbn:StatusBarNotification){if(Provider.fromPackage(sbn.packageName)!=null)refresh()}
    override fun onNotificationRemoved(sbn:StatusBarNotification){if(Provider.fromPackage(sbn.packageName)!=null)refresh(sbn.key)}
    override fun onListenerDisconnected(){
        EventLog.record("EXT_NAV","listener_disconnected")
        GuidanceBus.bindRefresh(null)
        MediaBridge.disconnect()
        handler.removeCallbacks(tick)
        health.recovered()
        GuidanceBus.connection(false)
        super.onListenerDisconnected()
    }
    override fun onDestroy(){
        GuidanceBus.bindRefresh(null)
        MediaBridge.disconnect()
        handler.removeCallbacks(tick)
        health.recovered()
        GuidanceBus.connection(false)
        super.onDestroy()
    }
    private var lastLoggedKey:String=""
    private fun refresh(excluded:String?=null){
        val notifications=runCatching{activeNotifications}.getOrNull()
        if(notifications==null){
            if(health.failed()){
                EventLog.record("EXT_NAV","active_notifications_unavailable_cleared")
                GuidanceBus.snapshot(emptyList())
            }
            return
        }
        health.recovered()
        val nowWall=System.currentTimeMillis()
        val samples=notifications.filter{it.key!=excluded&&Provider.fromPackage(it.packageName)!=null}.map{sbn->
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
            var title=titleParts.firstOrNull().orEmpty()
            var detail=detailParts.filterNot{it==title}.joinToString(" · ")
            val hasStandardGuidance=!isGenericNavTitle(title)&&detail.isNotBlank()
            var remoteCount=0
            if(!hasStandardGuidance&&ongoing&&!summary){
                val remote=extractRemoteText(sbn.packageName,n)
                remoteCount=remote.size
                if(remote.isNotEmpty()){
                    if(isGenericNavTitle(title)){
                        title=remote.first()
                        detail=(remote.drop(1)+detailParts).map{it.trim()}.filter{it.isNotBlank()&&it!=title}.distinct().joinToString(" · ")
                    }else{
                        detail=(detailParts+remote).map{it.trim()}.filter{it.isNotBlank()&&it!=title}.distinct().joinToString(" · ")
                    }
                }
            }
            val effectiveTime=maxOf(
                sbn.postTime,
                n.`when`.takeIf{w->w>0L&&w<=nowWall+60_000L}?:0L
            )
            if(ongoing&&!summary){
                val provider=Provider.fromPackage(sbn.packageName)?.name?:"UNKNOWN"
                val signature="$provider:$hasStandardGuidance:$remoteCount:${title.isNotBlank()}:${detail.isNotBlank()}:${n.category.orEmpty()}"
                if(signature!=lastLoggedKey){
                    lastLoggedKey=signature
                    EventLog.record("EXT_NAV","sample=$provider std=$hasStandardGuidance rv=$remoteCount cat=${n.category?:"none"}")
                }
            }
            NotificationSample(
                sbn.packageName,sbn.key,n.category,n.channelId,
                ongoing,summary,title,detail,effectiveTime
            )
        }
        val prevActive=GuidanceBus.session.value.active
        val prevProvider=GuidanceBus.session.value.guidance?.provider
        GuidanceBus.snapshot(samples)
        val nextSession=GuidanceBus.session.value
        if(nextSession.active!=prevActive||nextSession.guidance?.provider!=prevProvider){
            lastLoggedKey=""
            EventLog.record("EXT_NAV",if(nextSession.active)"active=${nextSession.guidance?.provider?.name?:"FILTERED"} count=${nextSession.activeProviders.size}" else "cleared")
        }
    }
    /** Safe fallback for Google Maps/Waze custom RemoteViews using public SDK inflation only. */
    @Suppress("DEPRECATION")
    private fun extractRemoteText(pkg:String,notification:Notification):List<String>{
        val remote=notification.bigContentView?:notification.contentView?:return emptyList()
        return runCatching{
            val targetContext=runCatching{createPackageContext(pkg,Context.CONTEXT_RESTRICTED)}.getOrDefault(this)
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
}
