package com.lumaos.launcher

import android.app.Notification
import android.os.Handler
import android.os.Looper
import android.service.notification.NotificationListenerService
import android.service.notification.StatusBarNotification
import com.lumaos.launcher.core.*
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow

object GuidanceBus {
    private val _guidance=MutableStateFlow<Guidance?>(null)
    val guidance=_guidance.asStateFlow()
    private val _anyActive=MutableStateFlow(false)
    val anyActive=_anyActive.asStateFlow()
    private val _connected=MutableStateFlow(false)
    val connected=_connected.asStateFlow()
    fun connection(connected:Boolean){_connected.value=connected;if(!connected){latest=emptyList();_anyActive.value=false;_guidance.value=null}}
    private var preferred:Provider?=null
    private var latest:List<NotificationSample> = emptyList()
    fun prefer(provider:Provider?){preferred=provider;_guidance.value=GuidanceReducer.choose(latest,preferred)}
    fun snapshot(samples:List<NotificationSample>){latest=samples;_anyActive.value=GuidanceReducer.choose(samples)!=null;_guidance.value=GuidanceReducer.choose(samples,preferred)}

}
class GuidanceListener:NotificationListenerService(){
    private val handler=Handler(Looper.getMainLooper())
    private val tick=object:Runnable{override fun run(){refresh();MediaBridge.refresh();handler.postDelayed(this,15000)}}
    override fun onListenerConnected(){super.onListenerConnected();MediaBridge.connect(this,android.content.ComponentName(this,GuidanceListener::class.java));GuidanceBus.connection(true);handler.removeCallbacks(tick);tick.run()}
    override fun onNotificationPosted(sbn:StatusBarNotification){if(Provider.fromPackage(sbn.packageName)!=null)refresh()}
    override fun onNotificationRemoved(sbn:StatusBarNotification){if(Provider.fromPackage(sbn.packageName)!=null)refresh(sbn.key)}
    override fun onListenerDisconnected(){MediaBridge.disconnect();handler.removeCallbacks(tick);GuidanceBus.connection(false);super.onListenerDisconnected()}
    override fun onDestroy(){MediaBridge.disconnect();handler.removeCallbacks(tick);GuidanceBus.connection(false);super.onDestroy()}
    private fun refresh(excluded:String?=null){
        val notifications=runCatching{activeNotifications}.getOrNull()
        if(notifications==null){GuidanceBus.snapshot(emptyList());return}
        GuidanceBus.snapshot(notifications.filter{it.key!=excluded&&Provider.fromPackage(it.packageName)!=null}.map{
            val n=it.notification;val e=n.extras
            NotificationSample(it.packageName,it.key,n.category,n.channelId,
                n.flags and Notification.FLAG_ONGOING_EVENT !=0,n.flags and Notification.FLAG_GROUP_SUMMARY !=0,
                e.getCharSequence(Notification.EXTRA_TITLE)?.toString().orEmpty(),
                listOfNotNull(e.getCharSequence(Notification.EXTRA_BIG_TEXT),e.getCharSequence(Notification.EXTRA_TEXT),e.getCharSequence(Notification.EXTRA_SUB_TEXT)).map{it.toString()}.filter{it.isNotBlank()}.distinct().joinToString(" · "),it.postTime)
        })
    }
}
