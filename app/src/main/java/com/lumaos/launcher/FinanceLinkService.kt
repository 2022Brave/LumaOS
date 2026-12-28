package com.lumaos.launcher

import android.app.*
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.SystemClock
import androidx.core.content.ContextCompat
import com.luma.shared.carlink.*
import com.lumaos.launcher.core.*
import com.lumaos.launcher.data.FinanceFuelStore
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.io.DataInputStream
import java.io.DataOutputStream
import java.security.SecureRandom

data class FinanceLinkState(val running:Boolean=false,val connected:Boolean=false,val code:String?=null,
    val detail:String="Not connected",val lastSync:Long=0L)
object FinanceLink{
    internal val mutable=MutableStateFlow(FinanceLinkState())
    val state=mutable.asStateFlow()
    fun start(c:Context,peer:String)=runCatching{
        require(CarPeers.permitted(c)&&CarPeers.list(c).any{it.address==peer})
        ContextCompat.startForegroundService(c,Intent(c,FinanceLinkService::class.java).putExtra("peer",peer));true
    }.getOrDefault(false)
    fun stop(c:Context){c.stopService(Intent(c,FinanceLinkService::class.java))}
}

/** Independent of the phone navigation/media service and the OBD adapter. */
class FinanceLinkService:Service(){
    private var transport:CarLinkTransport?=null
    @Volatile private var stopping=false
    private var worker:Thread?=null
    override fun onBind(intent:Intent?)=null
    override fun onStartCommand(intent:Intent?,flags:Int,startId:Int):Int{
        if(intent?.action=="stop"){stopSelf();return START_NOT_STICKY}
        if(worker!=null)return START_NOT_STICKY
        val peer=intent?.getStringExtra("peer").orEmpty()
        if(!CarPeers.permitted(this)||peer.isBlank()){stopSelf();return START_NOT_STICKY}
        try{
            getSystemService(NotificationManager::class.java).createNotificationChannel(NotificationChannel("finance-link","LumaFIN car sync",NotificationManager.IMPORTANCE_LOW))
            val open=PendingIntent.getActivity(this,530,Intent(this,MainActivity::class.java),PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT)
            val stop=PendingIntent.getService(this,531,Intent(this,FinanceLinkService::class.java).setAction("stop"),PendingIntent.FLAG_IMMUTABLE)
            val notification=Notification.Builder(this,"finance-link").setSmallIcon(android.R.drawable.stat_notify_sync)
                .setContentTitle("LumaFIN car sync").setContentText("Sharing read-only OBD data and fuel payments with selected phone")
                .setContentIntent(open).setOngoing(true).addAction(Notification.Action.Builder(null,"Stop",stop).build()).build()
            if(Build.VERSION.SDK_INT>=29)startForeground(530,notification,ServiceInfo.FOREGROUND_SERVICE_TYPE_CONNECTED_DEVICE)else startForeground(530,notification)
        }catch(_:Exception){FinanceLink.mutable.value=FinanceLinkState(detail="Could not start Bluetooth sync; check Nearby devices permission.");stopSelf();return START_NOT_STICKY}
        val code=SecureRandom().nextInt(1_000_000).toString().padStart(6,'0')
        val link=CarLinkTransport();transport=link
        FinanceLink.mutable.value=FinanceLinkState(true,false,code,"Waiting for selected LumaFIN phone (2 minutes)")
        worker=Thread({
            var result="Sync ended"
            try{
                val socket=link.listen(this,peer)
                val input=DataInputStream(socket.inputStream);val output=DataOutputStream(socket.outputStream)
                link.deadline(10000){
                    val hello=CarLinkProtocol.read(input) as? CarLinkProtocol.Hello?:error("LumaFIN protocol required")
                    require(hello.code==code){"Pairing code did not match"}
                    CarLinkProtocol.write(output,CarLinkProtocol.Ready)
                }
                if(stopping)return@Thread
                FinanceLink.mutable.value=FinanceLinkState(true,true,null,"LumaFIN connected")
                val store=FinanceFuelStore(this)
                while(!stopping){
                    link.deadline(15000){
                        val request=CarLinkProtocol.read(input) as? CarLinkProtocol.Request?:error("Unexpected message")
                        val batch=request.fuel
                        var saved=false
                        if(batch!=null){
                            val wall=System.currentTimeMillis()
                            saved=runCatching{store.save(batch,wall)}.getOrDefault(false)
                            if(!stopping)FinanceLink.mutable.value=FinanceLinkState(true,true,null,
                                if(saved)"Fuel payments synced · OBD live when available" else "Fuel snapshot could not be stored",
                                if(saved)wall else FinanceLink.state.value.lastSync)
                        }
                        CarLinkProtocol.write(output,CarLinkProtocol.Reply(saved,obdSnapshot()))
                    }
                }
            }catch(_:Exception){result="Sync ended · reconnect both apps if needed"}
            finally{
                link.close()
                if(!stopping){FinanceLink.mutable.value=FinanceLink.state.value.copy(running=false,connected=false,code=null,detail=result);stopSelf()}
            }
        },"LumaFIN-server").also{it.start()}
        return START_NOT_STICKY
    }
    private fun obdSnapshot():ObdSnapshot{
        val state=ObdBridge.state.value;val now=SystemClock.elapsedRealtime()
        val supported=obdParameters.filter{it.pid in state.supported}.map{it.pid}.toSet()
        val values=if(state.connected)state.readings.mapNotNull{(pid,r)->
            val age=now-r.observedMs
            if(pid in supported&&age in 0..obdMaxAge(pid))CarReading(pid,r.value,age.toInt()).takeIf{it.valid()}else null
        }else emptyList()
        return ObdSnapshot(state.connected,state.fromPhone,supported,values)
    }
    override fun onDestroy(){
        stopping=true;transport?.close();transport=null
        val prev=FinanceLink.state.value
        FinanceLink.mutable.value=prev.copy(running=false,connected=false,code=null,detail=if(prev.running)"Sync stopped" else prev.detail)
        super.onDestroy()
    }
}
