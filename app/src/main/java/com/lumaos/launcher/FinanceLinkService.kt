package com.lumaos.launcher

import android.app.*
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.SystemClock
import com.luma.shared.carlink.*
import com.lumaos.launcher.core.obdMaxAge
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.io.DataInputStream
import java.io.DataOutputStream
import java.security.MessageDigest
import java.security.SecureRandom
import java.util.Locale

internal fun financeObdSnapshot(source:ObdState,now:Long):ObdSnapshot {
    val support=source.supported.filter{it in 1..255}.sorted().take(CarLinkProtocol.MAX_READINGS).toSet()
    val readings=if(source.connected)support.mapNotNull{pid->
        val reading=source.readings[pid]?:return@mapNotNull null
        val age=now-reading.observedMs
        if(reading.observedMs<0||age !in 0..obdMaxAge(pid))return@mapNotNull null
        CarReading(pid,reading.value,age.toInt()).takeIf{it.valid()}
    }else emptyList()
    return ObdSnapshot(source.connected,source.connected&&source.fromPhone,support,readings)
}

data class FinanceLinkState(val running:Boolean=false,val connected:Boolean=false,val code:String="",
    val detail:String="Not connected",val replies:Long=0,val freshReadings:Int=0,
    val saved:Int?=null,val total:Int?=null,val netMinor:Long?=null)
object FinanceLink {
    internal val mutable=MutableStateFlow(FinanceLinkState())
    val state=mutable.asStateFlow()
    @Volatile internal var owner:FinanceLinkService?=null
    fun start(c:Context,peer:String):Boolean{
        if(state.value.running)return false
        return runCatching{
        require(CarPeers.availability(c,peer)==CarPeerAvailability.READY)
        mutable.value=FinanceLinkState(running=true,detail="Starting secure receiver")
        c.startForegroundService(Intent(c,FinanceLinkService::class.java).putExtra("peer",peer));true
    }.getOrElse{mutable.value=FinanceLinkState(detail="Cannot start receiver; check Bluetooth and pairing");false}
    }
    fun stop(c:Context){c.stopService(Intent(c,FinanceLinkService::class.java))}
}
class FinanceLinkService:Service(){
    @Volatile private var stopping=false
    @Volatile private var transport:CarLinkTransport?=null
    private var worker:Thread?=null
    override fun onBind(intent:Intent?)=null
    private fun publish(s:FinanceLinkState){if(FinanceLink.owner===this)FinanceLink.mutable.value=s}
    override fun onStartCommand(intent:Intent?,flags:Int,startId:Int):Int{
        if(intent?.action=="stop"){stopSelf();return START_NOT_STICKY}
        if(worker!=null)return START_NOT_STICKY
        val peer=intent?.getStringExtra("peer").orEmpty()
        if(CarPeers.availability(this,peer)!=CarPeerAvailability.READY){FinanceLink.mutable.value=FinanceLinkState(detail="Select an eligible paired phone");stopSelf();return START_NOT_STICKY}
        try{
            getSystemService(NotificationManager::class.java).createNotificationChannel(NotificationChannel("finance-carlink","LumaFIN car sync",NotificationManager.IMPORTANCE_LOW))
            val open=PendingIntent.getActivity(this,842,Intent(this,MainActivity::class.java),PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT)
            val stop=PendingIntent.getService(this,843,Intent(this,FinanceLinkService::class.java).setAction("stop"),PendingIntent.FLAG_IMMUTABLE)
            val n=Notification.Builder(this,"finance-carlink").setSmallIcon(android.R.drawable.stat_notify_sync).setContentTitle("LumaOS · LumaFIN")
                .setContentText("Read-only vehicle sync · tap to manage").setContentIntent(open).setVisibility(Notification.VISIBILITY_PRIVATE)
                .setOngoing(true).addAction(Notification.Action.Builder(null,"Stop",stop).build()).build()
            if(Build.VERSION.SDK_INT>=29)startForeground(842,n,ServiceInfo.FOREGROUND_SERVICE_TYPE_CONNECTED_DEVICE)else startForeground(842,n)
        }catch(_:Exception){FinanceLink.mutable.value=FinanceLinkState(detail="Nearby devices permission or foreground service unavailable");stopSelf();return START_NOT_STICKY}
        val code=String.format(Locale.ROOT,"%06d",SecureRandom().nextInt(1_000_000))
        FinanceLink.owner=this
        var current=FinanceLinkState(running=true,code=code,detail="Pairing window open · enter code on LumaFIN")
        publish(current)
        worker=Thread({
            val retry=CarRetryWindow(SystemClock.elapsedRealtime())
            var failures=0
            var rejected=0
            var finalDetail="Pairing window ended · start a new session"
            fun update(s:FinanceLinkState){current=s;publish(s)}
            try{
                while(!stopping&&retry.remaining(SystemClock.elapsedRealtime())>0&&rejected<5){
                    if(CarPeers.availability(this,peer)!=CarPeerAvailability.READY){
                        if(CarPeers.availability(this,peer)!=CarPeerAvailability.RADIO_OFF){finalDetail="Pairing or Nearby devices permission lost";break}
                        update(current.copy(connected=false,freshReadings=0,detail="Bluetooth off · waiting"))
                        Thread.sleep(minOf(1000L,retry.remaining(SystemClock.elapsedRealtime())));continue
                    }
                    val link=CarLinkTransport();transport=link
                    var accepted=false
                    var authenticated=false
                    try{
                        val socket=link.listen(this,peer,retry.remaining(SystemClock.elapsedRealtime()))
                        accepted=true
                        val input=DataInputStream(socket.inputStream);val output=DataOutputStream(socket.outputStream)
                        link.deadline(10000){
                            val hello=CarLinkProtocol.read(input) as? CarLinkProtocol.Hello?:error("Invalid handshake")
                            require(MessageDigest.isEqual(hello.code.toByteArray(),code.toByteArray())){"Code rejected"}
                            CarLinkProtocol.write(output,CarLinkProtocol.Ready)
                        }
                        authenticated=true;retry.ready();failures=0;rejected=0
                        update(current.copy(connected=true,detail="Authenticated · streaming available OBD readings"))
                        while(!stopping){
                            val request=link.deadline(15000){CarLinkProtocol.read(input) as? CarLinkProtocol.Request?:error("Invalid request")}
                            val saved=request.fuel?.let{batch->
                                runCatching{FinanceFuelStore.replace(this,peer,batch)}.isSuccess.also{ok->
                                    if(ok)update(current.copy(saved=batch.payments.size,total=batch.totalCount,netMinor=batch.payments.sumOf{it.netMinor},detail="Fuel payment snapshot saved · read-only OBD"))
                                    else update(current.copy(detail="Could not save fuel snapshot; not acknowledged"))
                                }
                            }?:true
                            val snapshot=financeObdSnapshot(ObdBridge.state.value,SystemClock.elapsedRealtime())
                            link.deadline(12000){CarLinkProtocol.write(output,CarLinkProtocol.Reply(saved,snapshot))}
                            update(current.copy(replies=current.replies+1,freshReadings=snapshot.readings.size))
                        }
                    }catch(_:Exception){
                        if(stopping)break
                        if(accepted&&!authenticated)rejected++
                        retry.lost(SystemClock.elapsedRealtime())
                        update(current.copy(connected=false,freshReadings=0,detail=if(accepted&&!authenticated)"Handshake rejected · check code and app version" else "Waiting for selected LumaFIN phone"))
                    }finally{link.close();if(transport===link)transport=null}
                    val left=retry.remaining(SystemClock.elapsedRealtime())
                    if(!stopping&&left>0)Thread.sleep(minOf(left,carRetryDelay(failures++)))
                }
                if(rejected>=5)finalDetail="Too many rejected handshakes · start a new code"
                else if(retry.authorized)finalDetail="Recovery window ended · start sync again"
            }catch(_:InterruptedException){finalDetail="Sync stopped"}
            finally{
                transport?.close();transport=null
                if(!stopping){publish(current.copy(running=false,connected=false,code="",freshReadings=0,detail=finalDetail));stopSelf()}
            }
        },"LumaOS-finance-carlink").apply{start()}
        return START_NOT_STICKY
    }
    override fun onDestroy(){
        stopping=true;transport?.close();worker?.interrupt()
        if(FinanceLink.owner===this){
            val s=FinanceLink.state.value
            FinanceLink.mutable.value=s.copy(running=false,connected=false,code="",freshReadings=0,detail=if(s.running)"Sync stopped" else s.detail)
            FinanceLink.owner=null
        }
        super.onDestroy()
    }
}
