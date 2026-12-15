package com.lumaos.launcher

import android.app.Notification
import android.service.notification.NotificationListenerService
import android.service.notification.StatusBarNotification
import com.lumaos.launcher.core.*
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow

object GuidanceBus {
    private val _guidance=MutableStateFlow<Guidance?>(null)
    val guidance=_guidance.asStateFlow()
    private val _connected=MutableStateFlow(false)
    val connected=_connected.asStateFlow()
    fun connection(connected:Boolean){_connected.value=connected;if(!connected)_guidance.value=null}
    fun snapshot(samples:List<NotificationSample>){_guidance.value=GuidanceReducer.choose(samples)}
}
class GuidanceListener:NotificationListenerService(){
    override fun onListenerConnected(){super.onListenerConnected();GuidanceBus.connection(true);refresh()}
    override fun onNotificationPosted(sbn:StatusBarNotification){if(Provider.fromPackage(sbn.packageName)!=null)refresh()}
    override fun onNotificationRemoved(sbn:StatusBarNotification){if(Provider.fromPackage(sbn.packageName)!=null)refresh(sbn.key)}
    override fun onListenerDisconnected(){GuidanceBus.connection(false);super.onListenerDisconnected()}
    override fun onDestroy(){GuidanceBus.connection(false);super.onDestroy()}
    private fun refresh(excluded:String?=null){
        val notifications=runCatching{activeNotifications}.getOrNull()
        if(notifications==null){GuidanceBus.snapshot(emptyList());return}
        GuidanceBus.snapshot(notifications.filter{it.key!=excluded&&Provider.fromPackage(it.packageName)!=null}.map{
            val n=it.notification;val e=n.extras
            NotificationSample(it.packageName,it.key,n.category,n.channelId,
                n.flags and Notification.FLAG_ONGOING_EVENT !=0,n.flags and Notification.FLAG_GROUP_SUMMARY !=0,
                e.getCharSequence(Notification.EXTRA_TITLE)?.toString().orEmpty(),
                (e.getCharSequence(Notification.EXTRA_BIG_TEXT)?:e.getCharSequence(Notification.EXTRA_TEXT))?.toString().orEmpty(),it.postTime)
        })
    }
}
