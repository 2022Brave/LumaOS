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
import java.security.MessageDigest

data class FinanceLinkState(val running:Boolean=false,val connected:Boolean=false,val code:String?=null,
    val detail:String="Not connected",val lastSync:Long=0L,
    val obdReplies:Long=0L,val lastObdReplyAt:Long=0L,val lastFreshPidCount:Int=0,
    val lastObdSource:String="Unavailable",val fuelSnapshots:Long=0L,val peerAddress:String?=null)
object FinanceLink{
    internal val mutable=MutableStateFlow(FinanceLinkState())
    val state=mutable.asStateFlow()
    @Volatile internal var owner:FinanceLinkService?=null
    fun start(c:Context,peer:String)=runCatching{
        require(CarPeers.permitted(c)&&CarPeers.list(c).any{it.address==peer})
        ContextCompat.startForegroundService(c,Intent(c,FinanceLinkService::class.java).putExtra("peer",peer));true
    }.getOrDefault(false)
    fun stop(c:Context){c.stopService(Intent(c,FinanceLinkService::class.java))}
}

/** Independent of the phone navigation/media service and the OBD adapter. */
class FinanceLinkService:Service(){
    @Volatile private var transport:CarLinkTransport?=null
    @Synchronized private fun attach(link:CarLinkTransport):Boolean{
        if(stopping){link.close();return false};transport=link;return true
    }
    @Synchronized private fun closeTransport(){transport?.close();transport=null}
    @Volatile private var stopping=false
    private var worker:Thread?=null
    override fun onBind(intent:Intent?)=null
    private fun publish(value:FinanceLinkState){if(FinanceLink.owner===this&&!stopping)FinanceLink.mutable.value=value}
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
        FinanceLink.owner=this
        publish(FinanceLinkState(true,false,code,"Waiting for selected LumaFIN phone (2 minutes)",peerAddress=peer))
        worker=Thread({
            val retry=CarRetryWindow(SystemClock.elapsedRealtime())
            val store=FinanceFuelStore(this)
            var result="Pairing window expired"
            var failures=0
            fun waitRetry(){
                val remaining=retry.remaining(SystemClock.elapsedRealtime())
                if(remaining>0&&!stopping)Thread.sleep(minOf(remaining,carRetryDelay(failures++)))
            }
            try{
                while(!stopping&&retry.remaining(SystemClock.elapsedRealtime())>0){
                    val availability=CarPeers.availability(this,peer)
                    if(availability==CarPeerAvailability.RADIO_OFF){
                        publish(FinanceLink.state.value.copy(connected=false,detail="Bluetooth off · waiting for selected phone"))
                        waitRetry();continue
                    }
                    if(availability!=CarPeerAvailability.READY){result="Sync stopped · check pairing and Nearby devices permission";break}
                    val link=CarLinkTransport()
                    if(!attach(link))break
                    var handshaking=false
                    var connectionStarted=0L
                    try{
                        val socket=link.listen(this,peer,retry.remaining(SystemClock.elapsedRealtime()))
                        val input=DataInputStream(socket.inputStream);val output=DataOutputStream(socket.outputStream)
                        handshaking=true
                        val handshakeBudget=minOf(10000L,retry.remaining(SystemClock.elapsedRealtime()))
                        require(handshakeBudget>0)
                        link.deadline(handshakeBudget){
                            val hello=CarLinkProtocol.read(input) as? CarLinkProtocol.Hello?:error("LumaFIN protocol required")
                            require(MessageDigest.isEqual(hello.code.toByteArray(Charsets.UTF_8),code.toByteArray(Charsets.UTF_8))){"Pairing code did not match"}
                            require(retry.remaining(SystemClock.elapsedRealtime())>0){"Pairing window expired"}
                            CarLinkProtocol.write(output,CarLinkProtocol.Ready)
                        }
                        handshaking=false
                        retry.ready();connectionStarted=SystemClock.elapsedRealtime()
                        publish(FinanceLink.state.value.copy(running=true,connected=true,code=null,detail="LumaFIN connected"))
                        EventLog.record("CARLINK","authenticated")
                        while(!stopping){
                            link.deadline(15000){
                                val request=CarLinkProtocol.read(input) as? CarLinkProtocol.Request?:error("Unexpected message")
                                val batch=request.fuel
                                var saved=false
                                if(batch!=null){
                                    val wall=System.currentTimeMillis()
                                    saved=runCatching{store.save(peer,batch)}.getOrDefault(false)
                                    publish(FinanceLink.state.value.copy(detail=if(saved)"Fuel payments synced · OBD live when available" else "Fuel snapshot could not be stored",
                                        lastSync=if(saved)wall else FinanceLink.state.value.lastSync,
                                        fuelSnapshots=FinanceLink.state.value.fuelSnapshots+(if(saved)1 else 0)))
                                    EventLog.record("CARLINK",if(saved)"fuel_snapshot_saved count=${batch.payments.size}" else "fuel_snapshot_store_failed")
                                }
                                val obd=financeObdSnapshot(ObdBridge.state.value,SystemClock.elapsedRealtime())
                                CarLinkProtocol.write(output,CarLinkProtocol.Reply(saved,obd))
                                val prior=FinanceLink.state.value
                                val source=when{!obd.connected->"Unavailable";obd.relayed->"Phone relay";else->"Direct scanner"}
                                // Sent, not a claim that the receiving app persisted these values.
                                publish(prior.copy(obdReplies=prior.obdReplies+1,lastObdReplyAt=System.currentTimeMillis(),
                                    lastFreshPidCount=obd.readings.size,lastObdSource=source))
                                if(prior.lastObdSource!=source||(prior.lastFreshPidCount==0)!=(obd.readings.isEmpty()))
                                    EventLog.record("CARLINK","obd_reply source=$source fresh=${obd.readings.size}")
                            }
                        }
                    }catch(_:Exception){
                        if(stopping)break
                        // Never keep accepting guesses after a failed protocol/PIN handshake.
                        if(handshaking){EventLog.record("CARLINK","authentication_failed");result="Authentication failed · restart pairing on both apps";break}
                        if(connectionStarted>0)EventLog.record("CARLINK","link_lost")
                        val now=SystemClock.elapsedRealtime()
                        if(connectionStarted>0&&now-connectionStarted>=20000L)failures=0
                        retry.lost(now)
                        result=if(retry.authorized)"Recovery window expired · start sync again" else "Pairing window expired"
                        publish(FinanceLink.state.value.copy(connected=false,code=if(retry.authorized)null else code,
                            detail=if(retry.authorized)"Connection lost · reconnecting to selected phone" else "Waiting for selected phone"))
                    }finally{link.close()}
                    waitRetry()
                }
            }catch(_:Exception){result="Sync stopped · restart if needed"}
            finally{
                closeTransport()
                if(!stopping){publish(FinanceLink.state.value.copy(running=false,connected=false,code=null,detail=result));stopSelf()}
            }
        },"LumaFIN-server").also{it.start()}
        return START_NOT_STICKY
    }
    override fun onDestroy(){
        stopping=true;closeTransport()
        val prev=FinanceLink.state.value
        if(FinanceLink.owner===this){FinanceLink.mutable.value=prev.copy(running=false,connected=false,code=null,detail=if(prev.running)"Sync stopped" else prev.detail);FinanceLink.owner=null}
        super.onDestroy()
    }
}

/** Preserve main protocol coverage while applying candidate physical-bound and freshness checks. */
internal fun financeObdSnapshot(state:ObdState,now:Long):ObdSnapshot{
    val supported=obdParameters.filter{it.pid in state.supported}.map{it.pid}.sorted().take(CarLinkProtocol.MAX_READINGS).toSet()
    val values=if(state.connected)supported.mapNotNull{pid->
        val r=state.readings[pid]?:return@mapNotNull null
        val age=now-r.observedMs
        if(state.status(pid,now)==ObdReadingStatus.LIVE&&relayObdReading(pid,r.value,age,now)!=null)
            CarReading(pid,r.value,age.toInt()).takeIf{it.valid()}else null
    }else emptyList()
    return ObdSnapshot(state.connected,state.connected&&state.fromPhone,supported,values)
}
