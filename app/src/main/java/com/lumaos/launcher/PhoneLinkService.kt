package com.lumaos.launcher

import android.Manifest
import android.app.*
import android.bluetooth.*
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.content.pm.ServiceInfo
import android.media.session.PlaybackState
import android.os.*
import androidx.core.content.ContextCompat
import com.lumaos.launcher.core.*
import kotlinx.coroutines.*
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import org.json.JSONObject
import java.io.DataInputStream
import java.io.DataOutputStream
import java.util.UUID

enum class PhoneLinkPhase(val label:String){
    DISCONNECTED("Not connected"), CONNECTING("Connecting"), WAITING_FOR_PEER("Waiting for phone"),
    NEGOTIATING("Checking link"), CONNECTED("Connected"), RETRYING("Reconnecting"), RADIO_OFF("Bluetooth off")
}
data class PhoneLinkState(val running:Boolean=false,val connected:Boolean=false,val phone:Boolean=false,val detail:String="Not connected",
    val phase:PhoneLinkPhase=if(connected)PhoneLinkPhase.CONNECTED else if(running)PhoneLinkPhase.CONNECTING else PhoneLinkPhase.DISCONNECTED)
object PhoneLink {
    private val _state=MutableStateFlow(PhoneLinkState())
    val state=_state.asStateFlow()
    internal fun update(value:PhoneLinkState){_state.value=value}
    @Volatile internal var owner:PhoneLinkService?=null
    @Volatile internal var sender:((String,Long)->Boolean)?=null
    @Volatile internal var destinationSender:((String)->String?)?=null
    internal val destinationTracker=DestinationDeliveryTracker()
    internal val destinationDelivery=destinationTracker.state
    @Volatile internal var advancedSender:((String,Long,Long,Long)->Boolean)?=null
    private val _controlEvents=MutableSharedFlow<String>(extraBufferCapacity=4)
    val controlEvents=_controlEvents.asSharedFlow()
    internal fun controlRejected(){_controlEvents.tryEmit("Playback request rejected by phone; refresh or try again.")}
    fun advancedCommand(action:String,revision:Long,contentRevision:Long,value:Long)=
        if(validAdvancedLinkCommand(action,revision,contentRevision,value))advancedSender?.invoke(action,revision,contentRevision,value)?:false else false
    private val inbox=SharedDestinationInbox()
    val destination=inbox.value
    internal fun receiveDestination(query:String?):Boolean=if(query==null){inbox.clear();true}else inbox.offer(query)
    fun dismissDestination(){inbox.clear()}
    fun claimDestination(expected:String)=inbox.claim(expected)
    internal fun sendDestinationTracked(query:String)=normalizedSharedDestination(query)?.let{destinationSender?.invoke(it)}
    fun sendDestination(query:String)=sendDestinationTracked(query)!=null
    fun command(command:String,revision:Long)=sender?.invoke(command,revision)?:false
    fun hasPermission(c:Context)=Build.VERSION.SDK_INT<31||ContextCompat.checkSelfPermission(c,Manifest.permission.BLUETOOTH_CONNECT)==PackageManager.PERMISSION_GRANTED
    fun devices(c:Context):List<Pair<String,String>> = runCatching {
        if(!hasPermission(c))return emptyList()
        c.getSystemService(BluetoothManager::class.java)?.adapter?.bondedDevices.orEmpty()
            .map{it.address to (it.name?:"Paired device")}.sortedBy{it.second}
    }.getOrDefault(emptyList())
    fun start(c:Context,phone:Boolean,peer:String,retry:Boolean=true):Boolean = runCatching {
        require(hasPermission(c)&&devices(c).any{it.first.equals(peer,true)})
        c.startForegroundService(Intent(c,PhoneLinkService::class.java).putExtra("phone",phone).putExtra("peer",peer).putExtra("retry",retry));true
    }.getOrDefault(false)
    fun stop(c:Context){c.stopService(Intent(c,PhoneLinkService::class.java))}
}

/** Explicit, bonded-device RFCOMM session. No cloud relay, route reconstruction or audio capture. */
class PhoneLinkService:Service(){
    private val scope=CoroutineScope(SupervisorJob()+Dispatchers.IO)
    private val main=Handler(Looper.getMainLooper())
    private val uuid=UUID.fromString("977b738e-6992-4868-877d-d4e8bc97ce6d")
    private val resources=PhoneLinkResources()
    @Volatile private var output:DataOutputStream?=null
    @Volatile private var received=0L
    @Volatile private var phone=false
    private var worker:Job?=null
    private var retry=true
    @Volatile private var peerMediaDetails=false
    @Volatile private var peerVehicleData=false
    @Volatile private var peerAdvancedMedia=false
    @Volatile private var peerMediaKeys=false
    @Volatile private var peerDestinationReceipts=false
    @Volatile private var destinationTimeout:Job?=null
    private val destinationReceipts=DestinationReceiptCache()
    private var connectedAt=0L
    private val requestIds=java.util.concurrent.atomic.AtomicLong()
    @Volatile private var lastAdvancedId=0L
    @Volatile private var lastMediaId=0L
    private var lastArt:android.graphics.Bitmap?=null
    private var encodedArt:String?=null
    private var receivedArtCode:String?=null
    private var receivedArt:android.graphics.Bitmap?=null
    override fun onBind(intent:Intent?)=null
    override fun onStartCommand(intent:Intent?,flags:Int,startId:Int):Int{
        // One session at a time; a running session must be disconnected before reconfiguration.
        if(worker!=null)return START_NOT_STICKY
        if(intent==null){stopSelf();return START_NOT_STICKY}
        phone=intent.getBooleanExtra("phone",false)
        retry=intent.getBooleanExtra("retry",true)
        val peer=intent.getStringExtra("peer").orEmpty()
        if(peer.isBlank()){
            PhoneLink.update(PhoneLinkState(detail="Choose a paired device first"));stopSelf();return START_NOT_STICKY
        }
        val initial=linkReadiness(peer)
        if(!initial.retryable||(!retry&&initial!=LinkRetryDecision.RETRY)){
            PhoneLink.update(PhoneLinkState(detail=linkEndDetail(initial)));stopSelf();return START_NOT_STICKY
        }
        try{
            val nm=getSystemService(NotificationManager::class.java)
            nm.createNotificationChannel(NotificationChannel("phone-link","Phone connection",NotificationManager.IMPORTANCE_LOW))
            val open=PendingIntent.getActivity(this,6,Intent(this,MainActivity::class.java).putExtra("open_phone_link",true),PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT)
            val stop=PendingIntent.getService(this,7,Intent(this,StopPhoneLinkService::class.java),PendingIntent.FLAG_IMMUTABLE)
            val home=PendingIntent.getActivity(this,8,Intent(this,MainActivity::class.java).addCategory(Intent.CATEGORY_HOME),PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT)
            val n=Notification.Builder(this,"phone-link").setSmallIcon(android.R.drawable.stat_sys_data_bluetooth)
                .setContentTitle("LumaOS phone link").setContentText("Navigation and media controls · Bluetooth audio stays with your car")
                .setContentIntent(open).setOngoing(true).addAction(Notification.Action.Builder(null,"Home",home).build()).addAction(Notification.Action.Builder(null,"Disconnect",stop).build()).build()
            if(Build.VERSION.SDK_INT>=29)startForeground(326,n,ServiceInfo.FOREGROUND_SERVICE_TYPE_CONNECTED_DEVICE) else startForeground(326,n)
        }catch(_:Exception){PhoneLink.update(PhoneLinkState(detail="Allow Nearby devices access, then connect again"));stopSelf();return START_NOT_STICKY}
        PhoneLink.owner=this
        PhoneLink.update(PhoneLinkState(true,false,phone,if(phone)"Opening connection…" else "Preparing listener…"))
        worker=scope.launch{
            var attempt=0
            var endDetail="Link ended · reconnect on both devices"
            try{
                do {
                    val readiness=linkReadiness(peer)
                    if(readiness==LinkRetryDecision.RETRY){
                        connectedAt=0
                        try{connectOnce(peer)}
                        catch(e:CancellationException){throw e}
                        catch(_:Exception){}
                        finally{
                            val stable=if(connectedAt>0)SystemClock.elapsedRealtime()-connectedAt else 0L
                            attempt=linkFailureCount(attempt,stable)
                            output=null
                            resources.closeAttempt()
                            withContext(NonCancellable+Dispatchers.Main){
                                if(PhoneLink.owner===this@PhoneLinkService){
                                    clearRemote(clearPending=false)
                                    PhoneLink.update(PhoneLinkState(true,false,phone,"Connection ended",PhoneLinkPhase.RETRYING))
                                }
                            }
                        }
                    }else if(readiness!=LinkRetryDecision.RADIO_OFF){
                        attempt=linkFailureCount(attempt,0)
                    }
                    if(!isActive)break
                    val decision=linkReadiness(peer)
                    endDetail=linkEndDetail(decision)
                    if(!retry||!decision.retryable)break
                    // Do not open sockets while the radio is off. Check for recovery
                    // every three seconds; actual failures retain bounded backoff.
                    val backoff=if(decision==LinkRetryDecision.RADIO_OFF)3000L else phoneReconnectDelay(attempt)
                    val detail=when(decision){
                        LinkRetryDecision.RADIO_OFF->"Waiting for Bluetooth to return"
                        LinkRetryDecision.STATUS_UNAVAILABLE->"Bluetooth status unavailable · retrying in ${backoff/1000}s"
                        else->"Retrying selected device in ${backoff/1000}s"
                    }
                    publishState(PhoneLinkState(true,false,phone,detail,if(decision==LinkRetryDecision.RADIO_OFF)PhoneLinkPhase.RADIO_OFF else PhoneLinkPhase.RETRYING))
                    delay(backoff)
                }while(isActive)
            }finally{
                withContext(NonCancellable+Dispatchers.Main){
                    if(PhoneLink.owner===this@PhoneLinkService){
                        clearRemote()
                        PhoneLink.update(PhoneLinkState(detail=endDetail))
                        stopSelf()
                    }
                }
            }
        }
        return START_NOT_STICKY
    }

    private suspend fun publishState(state:PhoneLinkState)=withContext(Dispatchers.Main){
        if(PhoneLink.owner===this@PhoneLinkService)PhoneLink.update(state)
    }

    private fun linkEndDetail(decision:LinkRetryDecision)=when(decision){
        LinkRetryDecision.PERMISSION_REVOKED->"Nearby devices permission removed. Allow access and connect again."
        LinkRetryDecision.DEVICE_UNPAIRED->"Selected device is no longer paired. Pair it before connecting again."
        LinkRetryDecision.NO_ADAPTER->"Bluetooth unavailable on this device."
        LinkRetryDecision.RADIO_OFF->"Bluetooth is off. Turn it on and connect again."
        LinkRetryDecision.STATUS_UNAVAILABLE->"Bluetooth status unavailable. Check system Bluetooth settings."
        LinkRetryDecision.RETRY->"Link ended · reconnect on both devices"
    }

    /** Failed capability queries are unknown, not evidence of an unpaired device. */
    private fun linkReadiness(peer:String):LinkRetryDecision{
        if(!PhoneLink.hasPermission(this))return LinkRetryDecision.PERMISSION_REVOKED
        val adapter=runCatching{getSystemService(BluetoothManager::class.java)?.adapter}
            .getOrElse{return LinkRetryDecision.STATUS_UNAVAILABLE}
        if(adapter==null)return LinkRetryDecision.NO_ADAPTER
        val radio=runCatching{adapter.isEnabled}.getOrNull()
        val bonded=if(radio==true)runCatching{adapter.bondedDevices.any{it.address.equals(peer,true)}}.getOrNull() else null
        return linkRetryDecision(PhoneLink.hasPermission(this),true,radio,bonded)
    }

    private suspend fun connectOnce(peer:String)=coroutineScope{
        publishState(PhoneLinkState(true,false,phone,if(phone)"Opening connection…" else "Preparing listener…"))
        val adapter=getSystemService(BluetoothManager::class.java)?.adapter?:error("Bluetooth unavailable")
        require(adapter.isEnabled&&PhoneLink.hasPermission(this@PhoneLinkService))
        val selected=adapter.bondedDevices.firstOrNull{it.address.equals(peer,true)}?:error("Pair in Bluetooth settings first")
        val active=if(phone){
            val client=resources.own(selected.createRfcommSocketToServiceRecord(uuid))
            val timeout=scope.launch{delay(15000);runCatching{client.close()}}
            try{client.connect();client}finally{timeout.cancel()}
        }else{
            val listener=resources.own(adapter.listenUsingRfcommWithServiceRecord("LumaOS Phone Link",uuid))
            publishState(PhoneLinkState(true,false,false,"Ready for the selected paired phone",PhoneLinkPhase.WAITING_FOR_PEER))
            // Idle listening is not a failed connection. Android close() aborts accept()
            // from another thread; monitor capability loss independently of incoming traffic.
            val health=launch{
                while(isActive){
                    delay(5000L)
                    if(linkReadiness(peer)!=LinkRetryDecision.RETRY){resources.release(listener);break}
                }
            }
            try{
                var accepted:BluetoothSocket?=null
                while(isActive&&accepted==null){
                    val incoming=resources.own(listener.accept())
                    if(PhoneLinkPolicy.acceptsPeer(peer,incoming.remoteDevice.address,incoming.remoteDevice.bondState==BluetoothDevice.BOND_BONDED))
                        accepted=incoming
                    else resources.release(incoming)
                }
                checkNotNull(accepted)
            }finally{
                health.cancel()
                resources.release(listener)
            }
        }
        publishState(PhoneLinkState(true,false,phone,"Checking companion compatibility",PhoneLinkPhase.NEGOTIATING))
        val stream=DataOutputStream(active.outputStream);output=stream
        val input=DataInputStream(active.inputStream)
        val helloTimeout=scope.launch{delay(10000);runCatching{active.close()}}
        val hello=try{
            write(stream,JSONObject().put("type","hello").put("phone",phone).put("mediaDetails",true).put("vehicleData",true).put("advancedMedia",true).put("mediaKeysV2",true).put("destinationReceiptsV1",true))
            read(input)
        }finally{helloTimeout.cancel()}
        require(hello.getString("type")=="hello"&&hello.getBoolean("phone")!=phone)
        peerMediaDetails=hello.optBoolean("mediaDetails",false)
        peerVehicleData=hello.optBoolean("vehicleData",false)
        peerAdvancedMedia=hello.optBoolean("advancedMedia",false)
        peerMediaKeys=hello.optBoolean("mediaKeysV2",false)
        peerDestinationReceipts=hello.optBoolean("destinationReceiptsV1",false)
        lastAdvancedId=0L;lastMediaId=0L;connectedAt=SystemClock.elapsedRealtime()
        lastArt=null;encodedArt=null;receivedArtCode=null;receivedArt=null
        received=SystemClock.elapsedRealtime()
        if(PhoneLink.owner!==this@PhoneLinkService)error("Link stopped")
        // Serial order for closely spaced steering-wheel/onscreen inputs.
        // A full queue reports rejection rather than silently dropping a press.
        val mediaCommands=Channel<JSONObject>(16)
        val mediaSender:(String,Long)->Boolean={command,revision->
            if(phone||!PhoneLinkPolicy.supportsMediaCommand(command,peerMediaKeys)||output!==stream||!PhoneLink.state.value.connected)false
            else{
                val id=requestIds.incrementAndGet()
                val frame=JSONObject().put("type","command").put("action",command).put("revision",revision)
                if(peerMediaKeys)frame.put("id",id)
                val queued=mediaCommands.trySend(frame).isSuccess
                if(queued&&peerMediaKeys)lastMediaId=id
                queued
            }
        }
        val mediaWriter=launch{
            try{for(frame in mediaCommands)write(stream,frame)}
            catch(e:CancellationException){throw e}catch(_:Exception){runCatching{active.close()}}
        }
        val destinationSender:(String)->String?={query->
            if(!phone||output!==stream||PhoneLink.owner!==this@PhoneLinkService||!PhoneLink.state.value.connected)null else{
                val expectsReceipt=peerDestinationReceipts
                val id=PhoneLink.destinationTracker.begin(expectsReceipt)
                if(id==null)null else{
                    val frame=JSONObject().put("type","destination").put("query",query)
                    if(expectsReceipt)frame.put("id",id)
                    destinationTimeout?.cancel()
                    destinationTimeout=scope.launch{
                        delay(10_000L)
                        val current=PhoneLink.destinationDelivery.value
                        // A blocked write must not continue into a subsequent send.
                        if(current.id==id&&current.phase==DestinationDeliveryPhase.SENDING)runCatching{active.close()}
                        PhoneLink.destinationTracker.uncertain(id)
                    }
                    scope.launch{
                        try{
                            if(PhoneLink.destinationDelivery.value.id==id&&PhoneLink.destinationDelivery.value.phase==DestinationDeliveryPhase.SENDING){
                                write(stream,frame)
                                PhoneLink.destinationTracker.written(id)
                            }
                        }catch(e:CancellationException){PhoneLink.destinationTracker.uncertain(id);throw e}
                        catch(_:Exception){PhoneLink.destinationTracker.uncertain(id);runCatching{active.close()}}
                    }
                    id
                }
            }
        }
        val advancedSender:(String,Long,Long,Long)->Boolean={action,revision,content,value->
            if(phone||!peerAdvancedMedia||output!==stream||!PhoneLink.state.value.connected||!validAdvancedLinkCommand(action,revision,content,value))false
            else{
                val id=requestIds.incrementAndGet();lastAdvancedId=id
                scope.launch{runCatching{write(stream,JSONObject().put("type","advanced_command").put("id",id).put("action",action)
                    .put("revision",revision).put("contentRevision",content).put("value",value))}.onFailure{runCatching{active.close()}}}
                true
            }
        }
        // Publish readiness and all handlers together on the UI thread. A stopped
        // service cannot install old handlers over a replacement instance.
        withContext(Dispatchers.Main){
            check(PhoneLink.owner===this@PhoneLinkService&&output===stream)
            PhoneLink.sender=mediaSender
            PhoneLink.destinationSender=destinationSender
            PhoneLink.advancedSender=advancedSender
            PhoneLink.update(PhoneLinkState(true,true,phone,"Bluetooth audio uses the factory player"))
        }
        val mailbox=LatestPhoneSnapshot<RemotePhoneSnapshot>()
        val writer=launch{
            try{while(isActive){write(stream,if(phone)snapshot() else JSONObject().put("type","ping"));delay(1000)}}
            catch(e:CancellationException){throw e}catch(_:Exception){runCatching{active.close()}}
        }
        val watchdog=launch{
            var checks=0
            var expiredAt=0L
            while(isActive){
                delay(2000)
                val now=SystemClock.elapsedRealtime()
                if(!PhoneLinkPolicy.fresh(received,now)||(++checks%3==0&&linkReadiness(peer)!=LinkRetryDecision.RETRY)){
                    runCatching{active.close()};break
                }
                val last=mailbox.lastReceivedAt
                if(!phone&&last>0L&&last!=expiredAt&&!PhoneLinkPolicy.freshSnapshot(last,now)){
                    expiredAt=last
                    main.post{
                        if(PhoneLink.owner===this@PhoneLinkService&&output===stream&&mailbox.lastReceivedAt==last&&
                            !PhoneLinkPolicy.freshSnapshot(last,SystemClock.elapsedRealtime()))clearRemoteSnapshots()
                    }
                }
            }
        }
        try{
            while(isActive){
                val frame=read(input)
                val receivedAt=SystemClock.elapsedRealtime()
                received=receivedAt
                consume(frame,mailbox,receivedAt)
            }
        }finally{
            output=null // invalidate queued main-thread callbacks before transport cleanup
            mediaCommands.close();mediaWriter.cancel();writer.cancel();watchdog.cancel()
            resources.release(active)
        }
    }
    private fun read(input:DataInputStream):JSONObject{
        val n=input.readInt();require(PhoneLinkPolicy.validFrameSize(n))
        val bytes=ByteArray(n);input.readFully(bytes)
        return JSONObject(String(bytes,Charsets.UTF_8)).also{require(it.getInt("v")==PhoneLinkPolicy.VERSION)}
    }
    @Synchronized private fun write(stream:DataOutputStream,frame:JSONObject){
        require(output===stream&&PhoneLink.owner===this)
        frame.put("v",PhoneLinkPolicy.VERSION)
        val bytes=frame.toString().toByteArray(Charsets.UTF_8)
        require(PhoneLinkPolicy.validFrameSize(bytes.size))
        stream.writeInt(bytes.size);stream.write(bytes);stream.flush()
    }
    private fun snapshot():JSONObject{
        val g=GuidanceBus.session.value.guidance
        val m=MediaBridge.localState.value
        val frame=JSONObject().put("type","snapshot")
        if(g!=null&&g.provider==Provider.GOOGLE)frame.put("nav",JSONObject().put("title",g.title).put("detail",g.detail))
        // Only media metadata, a bounded thumbnail and playback state, never audio or playlist contents.
        if(m.packageName!=null){
            val media=JSONObject().put("title",PhoneLinkPolicy.text(m.title,180))
                .put("artist",PhoneLinkPolicy.text(m.artist,180)).put("app",PhoneLinkPolicy.text(m.appName,80))
                .put("playing",m.playing).put("actions",m.actions).put("buttons",m.sessionButtons).put("revision",m.sessionRevision)
            if(peerMediaDetails){
                m.clock?.let{clock->
                    val position=clock.positionAt(SystemClock.elapsedRealtime())
                    if(position!=null&&validLinkClock(position,clock.duration)){
                        media.put("position",position).put("duration",clock.duration)
                        media.put("rate",(clock.rate.takeIf{it.isFinite()}?:1f).coerceIn(0f,4f).toDouble())
                    }
                }
                if(m.artwork!==lastArt){lastArt=m.artwork;encodedArt=encodeThumbnail(m.artwork)}
                encodedArt?.let{media.put("art",it)}
            }
            if(peerAdvancedMedia){
                if(m.trackRevision>0)media.put("trackRevision",m.trackRevision)
                if(m.queue.isNotEmpty()&&m.queueRevision>0){
                    val range=linkQueueWindow(m.queue.size,m.queue.indexOfFirst{it.id==m.activeQueueId})
                    val items=org.json.JSONArray()
                    range.forEach{i->val track=m.queue[i];items.put(org.json.JSONArray().put(track.id)
                        .put(PhoneLinkPolicy.text(track.title,80)).put(PhoneLinkPolicy.text(track.subtitle,64)))}
                    media.put("queue",items).put("queueRevision",m.queueRevision).put("queueOffset",range.first)
                        .put("queueTotal",maxOf(m.queueTotal,m.queue.size).coerceAtMost(100000))
                    m.activeQueueId?.let{media.put("activeQueueId",it)}
                }
            }
            frame.put("media",media)
            // Escaped Unicode and long guidance must not exceed the negotiated frame bound.
            if(!PhoneLinkPolicy.validFrameSize(frame.toString().toByteArray(Charsets.UTF_8).size+8))media.remove("art")
            if(!PhoneLinkPolicy.validFrameSize(frame.toString().toByteArray(Charsets.UTF_8).size+8))media.remove("queue")
        }else{lastArt=null;encodedArt=null}
        val vehicle=ObdBridge.localState.value
        if(peerVehicleData&&vehicle.connected){
            val now=SystemClock.elapsedRealtime()
            val advertised=org.json.JSONArray()
            val readings=org.json.JSONArray()
            obdParameters.filter{it.pid in vehicle.supported}.forEach{p->
                advertised.put(p.pid)
                vehicle.readings[p.pid]?.let{r->
                    val age=now-r.observedMs
                    if(relayObdReading(p.pid,r.value,age,now)!=null)
                        readings.put(org.json.JSONArray().put(p.pid).put(r.value.toDouble()).put(age))
                }
            }
            frame.put("obd",JSONObject().put("supported",advertised).put("values",readings))
            val size=frame.toString().toByteArray(Charsets.UTF_8).size+8
            if(!PhoneLinkPolicy.validFrameSize(size)){
                frame.optJSONObject("media")?.remove("art")
                if(!PhoneLinkPolicy.validFrameSize(frame.toString().toByteArray(Charsets.UTF_8).size+8))frame.optJSONObject("media")?.remove("queue")
                if(!PhoneLinkPolicy.validFrameSize(frame.toString().toByteArray(Charsets.UTF_8).size+8))frame.remove("obd")
            }
        }
        return frame
    }
    private data class RemotePhoneSnapshot(val guidance:NotificationSample?,val media:MediaSnapshot?,val vehicle:ObdState?)
    private fun consume(frame:JSONObject,mailbox:LatestPhoneSnapshot<RemotePhoneSnapshot>,receivedAt:Long){
        val link=output
        fun deliver(block:()->Unit){main.post{if(PhoneLink.owner===this&&link!=null&&link===output)block()}}
        when(frame.getString("type")){
            "ping"->require(phone)
            "snapshot"->{
                require(!phone)
                val nav=frame.optJSONObject("nav")
                val media=frame.optJSONObject("media")
                if(media==null){receivedArt=null;receivedArtCode=null}
                val sample=nav?.let{NotificationSample(Provider.GOOGLE.packageName!!,"phone-google","navigation",null,true,false,
                    PhoneLinkPolicy.text(it.optString("title"),180),PhoneLinkPolicy.text(it.optString("detail"),260),System.currentTimeMillis())}
                val m=media?.let{data->
                    val trackRevision=if(peerAdvancedMedia)data.optLong("trackRevision",0).coerceAtLeast(0)else 0L
                    val queueRevision=if(peerAdvancedMedia)data.optLong("queueRevision",0).coerceAtLeast(0)else 0L
                    val queue=if(queueRevision>0)runCatching{
                        val arr=data.optJSONArray("queue")?:return@runCatching emptyList<MediaQueueTrack>()
                        require(arr.length() in 1..LINK_QUEUE_LIMIT)
                        val entries=List(arr.length()){i->
                            val row=arr.getJSONArray(i);require(row.length()==3)
                            val id=row.getLong(0);require(id!=-1L)
                            MediaQueueTrack(id,PhoneLinkPolicy.text(row.getString(1),80).ifBlank{"Track"},PhoneLinkPolicy.text(row.getString(2),64))
                        }
                        require(entries.distinctBy{it.id}.size==entries.size);entries
                    }.getOrDefault(emptyList()) else emptyList()
                    val offset=data.optInt("queueOffset",0).coerceIn(0,100)
                    val total=data.optInt("queueTotal",0).coerceIn(0,100000)
                    val exposed=queue.takeIf{it.isNotEmpty()&&offset+it.size<=total}.orEmpty()
                    val validClock=validLinkClock(data.optLong("position",-1),data.optLong("duration",-1))
                    var mask=PlaybackState.ACTION_PLAY or PlaybackState.ACTION_PAUSE or PlaybackState.ACTION_PLAY_PAUSE or PlaybackState.ACTION_SKIP_TO_NEXT or PlaybackState.ACTION_SKIP_TO_PREVIOUS
                    if(trackRevision>0&&validClock)mask=mask or PlaybackState.ACTION_SEEK_TO
                    if(exposed.isNotEmpty())mask=mask or PlaybackState.ACTION_SKIP_TO_QUEUE_ITEM
                    MediaSnapshot(connected=true,packageName="phone-media",appName="Phone · "+PhoneLinkPolicy.text(data.optString("app"),80),
                        title=PhoneLinkPolicy.text(data.optString("title"),180),artist=PhoneLinkPolicy.text(data.optString("artist"),180),playing=data.optBoolean("playing"),
                        actions=data.optLong("actions") and mask,sessionButtons=data.optBoolean("buttons"),sessionRevision=data.optLong("revision"),fromPhone=true,
                        artwork=decodeThumbnail(data.optString("art")),clock=if(validClock)MediaClock(
                            data.optLong("position"),data.optLong("duration"),SystemClock.elapsedRealtime(),data.optBoolean("playing"),data.optDouble("rate",1.0).takeIf{r->r.isFinite()&&r in 0.0..4.0}?.toFloat()?:1f
                        )else null,queue=exposed,activeQueueId=data.optLong("activeQueueId",-1).takeIf{it!=-1L},
                        queueRevision=queueRevision,trackRevision=trackRevision,queueTotal=if(exposed.isNotEmpty())total else 0,queueOffset=if(exposed.isNotEmpty())offset else 0)
                }
                val vehicle=frame.optJSONObject("obd")?.takeIf{peerVehicleData}?.let{data->
                    val known=obdParameters.map{it.pid}.toSet()
                    val mask=data.optJSONArray("supported")
                    val supported=buildSet<Int>{if(mask!=null)for(i in 0 until minOf(mask.length(),known.size)){val pid=mask.optInt(i,-1);if(pid in known)add(pid)}}
                    val array=data.optJSONArray("values")
                    val now=SystemClock.elapsedRealtime()
                    val readings=buildMap<Int,ObdReading>{if(array!=null)for(i in 0 until minOf(array.length(),known.size)){
                        val row=array.optJSONArray(i)?:continue;val pid=row.optInt(0,-1)
                        if(pid in supported)relayObdReading(pid,row.optDouble(1).toFloat(),row.optLong(2,-1),now)?.let{put(pid,it)}
                    }}
                    ObdState(connected=true,detail="Read-only OBD-II via phone",supported=supported,readings=readings,fromPhone=true)
                }
                // Unlike commands and receipts, periodic snapshots can be replaced.
                // Do not replay a backlog of old turns/media/telemetry after UI stalls.
                if(mailbox.offer(RemotePhoneSnapshot(sample,m,vehicle),receivedAt))deliver{
                    val newest=mailbox.take(SystemClock.elapsedRealtime())
                    if(newest!=null){
                        GuidanceBus.phoneSnapshot(newest.guidance)
                        MediaBridge.phoneSnapshot(newest.media)
                        ObdBridge.phoneSnapshot(newest.vehicle)
                    }else if(!PhoneLinkPolicy.freshSnapshot(mailbox.lastReceivedAt,SystemClock.elapsedRealtime()))clearRemoteSnapshots()
                }
            }
            "destination"->{
                require(!phone)
                val query=frame.opt("query") as? String
                if(peerDestinationReceipts){
                    val id=frame.opt("id") as? String ?: error("Missing destination receipt ID")
                    require(validDestinationReceiptId(id))
                    deliver{
                        val accepted=destinationReceipts.accept(id){query!=null&&PhoneLink.receiveDestination(query)}
                        val reply=link?:return@deliver
                        scope.launch{
                            // Confirm inbox acceptance only, not search, route or guidance.
                            try{write(reply,JSONObject().put("type","destination_receipt").put("id",id).put("accepted",accepted))}
                            catch(e:CancellationException){throw e}catch(_:Exception){/* Sender will time out; never resend automatically. */}
                        }
                    }
                }else{
                    // Legacy peers send no ID and receive no new frame type.
                    query?.let{value->deliver{PhoneLink.receiveDestination(value)}}
                }
            }
            "destination_receipt"->{
                require(phone&&peerDestinationReceipts)
                val id=frame.opt("id") as? String ?: error("Missing destination receipt ID")
                require(validDestinationReceiptId(id))
                val accepted=frame.opt("accepted") as? Boolean ?: error("Invalid destination receipt")
                deliver{PhoneLink.destinationTracker.receipt(id,accepted)}
            }
            "advanced_command"->{
                require(phone&&peerAdvancedMedia)
                val revision=frame.getLong("revision");val content=frame.getLong("contentRevision")
                val value=frame.getLong("value");val action=frame.getString("action");val id=frame.getLong("id")
                require(id>0&&validAdvancedLinkCommand(action,revision,content,value))
                deliver{
                    val accepted=if(action=="seek")MediaBridge.localSeek(revision,content,value) else MediaBridge.localSelectQueue(revision,content,value)
                    val stream=link?:return@deliver
                    scope.launch{runCatching{write(stream,JSONObject().put("type","advanced_result").put("id",id).put("accepted",accepted))}}
                }
            }
            "advanced_result"->{
                require(!phone&&peerAdvancedMedia)
                val id=frame.getLong("id");val accepted=frame.getBoolean("accepted")
                deliver{if(id==lastAdvancedId&&!accepted)PhoneLink.controlRejected()}
            }
            "command"->{
                require(phone)
                val revision=frame.getLong("revision");val action=frame.getString("action")
                require(PhoneLinkPolicy.supportsMediaCommand(action,peerMediaKeys))
                val id=if(peerMediaKeys)frame.getLong("id").also{require(it>0)}else 0L
                deliver{
                    val accepted=MediaBridge.localCommand(action,revision)
                    if(peerMediaKeys){
                        val responseStream=link?:return@deliver
                        scope.launch{runCatching{write(responseStream,JSONObject().put("type","command_result").put("id",id).put("accepted",accepted))}}
                    }
                }
            }
            "command_result"->{
                require(!phone&&peerMediaKeys)
                val id=frame.getLong("id");val accepted=frame.getBoolean("accepted")
                require(id>0)
                deliver{if(id==lastMediaId&&!accepted)PhoneLink.controlRejected()}
            }
            else->error("Unexpected message")
        }
    }
    private fun encodeThumbnail(bitmap:android.graphics.Bitmap?):String?=runCatching{
        val source=bitmap?:return null
        if(source.isRecycled||source.width<=0||source.height<=0)return null
        val edge=maxOf(source.width,source.height)
        val scaled=android.graphics.Bitmap.createScaledBitmap(source,(source.width*96.0/edge).toInt().coerceAtLeast(1),(source.height*96.0/edge).toInt().coerceAtLeast(1),true)
        try{
            for(quality in listOf(55,38,22)){
                val bytes=java.io.ByteArrayOutputStream()
                if(scaled.compress(android.graphics.Bitmap.CompressFormat.JPEG,quality,bytes)&&bytes.size()<=2400)
                    return android.util.Base64.encodeToString(bytes.toByteArray(),android.util.Base64.NO_WRAP)
            };null
        }finally{if(scaled!==source)scaled.recycle()}
    }.getOrNull()
    private fun decodeThumbnail(code:String):android.graphics.Bitmap?{
        if(code==receivedArtCode)return receivedArt
        receivedArtCode=code;receivedArt=null
        if(code.isBlank()||code.length>3200)return null
        receivedArt=runCatching{
            val bytes=android.util.Base64.decode(code,android.util.Base64.DEFAULT)
            require(bytes.size in 1..2400)
            val bounds=android.graphics.BitmapFactory.Options().apply{inJustDecodeBounds=true}
            android.graphics.BitmapFactory.decodeByteArray(bytes,0,bytes.size,bounds)
            require(bounds.outWidth in 1..96&&bounds.outHeight in 1..96)
            android.graphics.BitmapFactory.decodeByteArray(bytes,0,bytes.size)
        }.getOrNull()
        return receivedArt
    }
    private fun clearRemoteSnapshots(){GuidanceBus.phoneSnapshot(null);MediaBridge.phoneSnapshot(null);ObdBridge.phoneSnapshot(null)}
    private fun clearRemote(clearPending:Boolean=true){PhoneLink.sender=null;PhoneLink.destinationSender=null;destinationTimeout?.cancel();destinationTimeout=null;PhoneLink.destinationTracker.disconnect();PhoneLink.advancedSender=null;lastAdvancedId=0L;lastMediaId=0L;if(clearPending)PhoneLink.receiveDestination(null);clearRemoteSnapshots()}
    override fun onDestroy(){
        output=null
        if(PhoneLink.owner===this){PhoneLink.owner=null;clearRemote();val previous=PhoneLink.state.value;PhoneLink.update(PhoneLinkState(detail=if(previous.running||previous.connected)"Disconnected" else previous.detail))}
        scope.cancel()
        resources.stop()
        super.onDestroy()
    }
}
/** Notification action stays a service action and never steals the foreground. */
class StopPhoneLinkService:Service(){
    override fun onBind(intent:Intent?)=null
    override fun onStartCommand(intent:Intent?,flags:Int,startId:Int):Int{PhoneLink.stop(this);stopSelf();return START_NOT_STICKY}
}
