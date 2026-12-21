package com.lumaos.launcher
import android.app.*
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.IBinder
import android.os.Build
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.ViewModelStore

object NavigationOwner {
    private val store=ViewModelStore()
    fun model(app:Application):LumaViewModel=ViewModelProvider(store,ViewModelProvider.AndroidViewModelFactory.getInstance(app))[LumaViewModel::class.java]
}
class NavigationService:Service(){
    private val vm by lazy{NavigationOwner.model(application)}
    override fun onBind(intent:Intent?):IBinder?=null
    override fun onStartCommand(intent:Intent?,flags:Int,startId:Int):Int{
        if(intent?.action=="stop"){
            vm.stopNative();stopSelf();return START_NOT_STICKY
        }
        val manager=getSystemService(NotificationManager::class.java)
        manager?.createNotificationChannel(NotificationChannel("luma-navigation","LumaOS navigation",NotificationManager.IMPORTANCE_LOW))
        val open=PendingIntent.getActivity(this,0,Intent(this,MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP),PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
        val stop=PendingIntent.getService(this,1,Intent(this,NavigationService::class.java).setAction("stop"),PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
        val n=Notification.Builder(this,"luma-navigation").setSmallIcon(android.R.drawable.ic_menu_mylocation).setContentTitle("LumaOS navigation active").setContentText("Tap to return to the cockpit").setContentIntent(open).setOngoing(true).addAction(Notification.Action.Builder(android.graphics.drawable.Icon.createWithResource(this,android.R.drawable.ic_menu_close_clear_cancel),"Stop navigation",stop).build()).build()
        try{
            if(Build.VERSION.SDK_INT>=29)startForeground(318,n,ServiceInfo.FOREGROUND_SERVICE_TYPE_LOCATION)
            else startForeground(318,n)
            if(!vm.backgroundServiceReady(recreated=intent==null)){
                stopSelf();return START_NOT_STICKY
            }
            if(intent==null)vm.resumeRecoveredJourneyInBackground()
        }catch(e:Exception){vm.backgroundServiceFailed();stopSelf()}
        // Android may recreate this active foreground service after reclaiming the
        // process. The ViewModel rebuilds from the persisted destination only after
        // receiving a fresh measured fix; no stale route geometry is restored.
        return START_STICKY
    }
    override fun onDestroy(){vm.backgroundServiceEnded();super.onDestroy()}
    companion object{
        fun start(context:Context):Boolean=runCatching{context.startForegroundService(Intent(context,NavigationService::class.java));true}.getOrDefault(false)
        fun stop(context:Context){context.stopService(Intent(context,NavigationService::class.java))}
    }
}
