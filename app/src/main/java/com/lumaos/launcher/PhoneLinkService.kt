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
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import org.json.JSONObject
import java.io.DataInputStream
import java.io.DataOutputStream
import java.util.UUID

data class PhoneLinkState(val running:Boolean=false,val connected:Boolean=false,val phone:Boolean=false,val detail:String="Not connected")
object PhoneLink {
    private val _state=MutableStateFlow(PhoneLinkState())
    val state=_state.asStateFlow()
    internal fun update(value:PhoneLinkState){_state.value=value}
    @Volatile internal var owner:PhoneLinkService?=null
    @Volatile internal var sender:((String,Long)->Boolean)?=null
    @Volatile internal var destinationSender:((String)->Boolean)?=null
    private val _destination=MutableStateFlow<String?>(null)
    val destination=_destination.asStateFlow()
    internal fun receiveDestination(query:String?){_destination.value=query}
    fun dismissDestination(){_destination.value=null}
    fun sendDestination(query:String)=if(query.length in 3..180)destinationSender?.invoke(query)?:false else false
    fun command(command:String,revision:Long)=sender?.invoke(command,revision)?:false
    fun hasPermission(c:Context)=Build.VERSION.SDK_INT<31||ContextCompat.checkSelfPermission(c,Manifest.permission.BLUETOOTH_CONNECT)==PackageManager.PERMISSION_GRANTED
    fun devices(c:Context):List<Pair<String,String>> = runCatching {
        if(!hasPermission(c))return emptyList()
        c.getSystemService(BluetoothManager::class.java)?.adapter?.bondedDevices.orEmpty()
            .map{it.address to (it.name?:"Paired device")}.sortedBy{it.second}
    }.getOrDefault(emptyList())
    fun start(c:Context,phone:Boolean,peer:String,retry:Boolean=true):Boolean = runCatching {
        require(hasPermission(c)&&peer.isNotBlank())
        c.startForegroundService(Intent(c,PhoneLinkService::class.java).putExtra("phone",phone).putExtra("peer",peer).putExtra("retry",retry));true
    }.getOrDefault(false)
    fun stop(c:Context){c.stopService(Intent(c,PhoneLinkService::class.java))}
}

/** Explicit, bonded-device RFCOMM session. No cloud relay, route reconstruction or audio capture. */
class PhoneLinkService:Service(){
    private val scope=CoroutineScope(SupervisorJob()+Dispatchers.IO)
    private val main=Handler(Looper.getMainLooper())
    private val uuid=UUID.fromString("977b738e-6992-4868-877d-d4e8bc97ce6d")
    @Volatile private var socket:BluetoothSocket?=null
    @Volatile private var server:BluetoothServerSocket?=null
    @Volatile private var output:DataOutputStream?=null
    @Volatile private var received=0L
    @Volatile private var phone=false
    private var worker:Job?=null
    private var retry=true
    @Volatile private var peerMediaDetails=false
    @Volatile private var peerVehicleData=false
    private var lastArt:android.graphics.Bitmap?=null
    private var encodedArt:String?=null
    private var receivedArtCode:String?=null
    private var receivedArt:android.graphics.Bitmap?=null
    override fun onBind(intent:Intent?)=null
    override fun onStartCommand(intent:Intent?,flags:Int,startId:Int):Int{
        if(intent==null||!PhoneLink.hasPermission(this)){stopSelf();return START_NOT_STICKY}
        // One session at a time; a running session must be disconnected before reconfiguration.
        if(worker!=null)return START_NOT_STICKY
        phone=intent.getBooleanExtra("phone",false)
        retry=intent.getBooleanExtra("retry",true)
        val peer=intent.getStringExtra("peer").orEmpty()
        if(peer.isBlank()){stopSelf();return START_NOT_STICKY}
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
        PhoneLink.update(PhoneLinkState(true,false,phone,if(phone)"Connecting to head unit…" else "Waiting for selected phone…"))
        worker=scope.launch{
            var attempt=0
            try{
                do {
                    try{
                        connectOnce(peer)
                        attempt=0
                    }catch(e:CancellationException){throw e}
                    catch(_:Exception){attempt++}
                    finally{
                        output=null;runCatching{socket?.close()};socket=null;runCatching{server?.close()};server=null
                        withContext(NonCancellable+Dispatchers.Main){if(PhoneLink.owner===this@PhoneLinkService)clearRemote()}
                    }
                    if(!isActive||!retry||!PhoneLink.hasPermission(this@PhoneLinkService))break
                    val backoff=phoneReconnectDelay(attempt)
                    if(PhoneLink.owner===this@PhoneLinkService)PhoneLink.update(PhoneLinkState(true,false,phone,if(phone)"Link lost · retrying same paired head unit" else "Waiting for selected phone…"))
                    delay(backoff)
                }while(isActive)
            }finally{
                if(PhoneLink.owner===this@PhoneLinkService){PhoneLink.update(PhoneLinkState(detail="Link ended · reconnect on both devices"));stopSelf()}
            }
        }
        return START_NOT_STICKY
    }
    private suspend fun connectOnce(peer:String)=coroutineScope{
        val adapter=getSystemService(BluetoothManager::class.java)?.adapter?:error("Bluetooth unavailable")
        require(adapter.isEnabled&&PhoneLink.hasPermission(this@PhoneLinkService))
        val selected=adapter.bondedDevices.firstOrNull{it.address.equals(peer,true)}?:error("Pair in Bluetooth settings first")
        if(phone){
            val client=selected.createRfcommSocketToServiceRecord(uuid);socket=client
            val timeout=scope.launch{delay(15000);runCatching{client.close()}}
            try{client.connect()}finally{timeout.cancel()}
        }else{
            val listener=adapter.listenUsingRfcommWithServiceRecord("LumaOS Phone Link",uuid);server=listener
            while(isActive){
                val incoming=listener.accept(15000)
                if(PhoneLinkPolicy.acceptsPeer(peer,incoming.remoteDevice.address,incoming.remoteDevice.bondState==BluetoothDevice.BOND_BONDED)){
                    socket=incoming;break
                }else incoming.close()
            }
            listener.close();server=null
        }
        val active=checkNotNull(socket)
        val stream=DataOutputStream(active.outputStream);output=stream
        val input=DataInputStream(active.inputStream)
        val helloTimeout=scope.launch{delay(10000);runCatching{active.close()}}
        val hello=try{
            write(stream,JSONObject().put("type","hello").put("phone",phone).put("mediaDetails",true).put("vehicleData",true))
            read(input)
        }finally{helloTimeout.cancel()}
        require(hello.getString("type")=="hello"&&hello.getBoolean("phone")!=phone)
        peerMediaDetails=hello.optBoolean("mediaDetails",false)
        peerVehicleData=hello.optBoolean("vehicleData",false)
        lastArt=null;encodedArt=null;receivedArtCode=null;receivedArt=null
        received=SystemClock.elapsedRealtime()
        if(PhoneLink.owner!==this@PhoneLinkService)error("Link stopped")
        PhoneLink.update(PhoneLinkState(true,true,phone,"Connected · Bluetooth audio uses the factory player"))
        PhoneLink.sender={command,revision->
            if(phone||command !in PhoneLinkPolicy.commands||output!==stream||!PhoneLink.state.value.connected)false
            else{scope.launch{runCatching{write(stream,JSONObject().put("type","command").put("action",command).put("revision",revision))}.onFailure{runCatching{active.close()}}};true}
        }
        PhoneLink.destinationSender={query->
            if(!phone||output!==stream||!PhoneLink.state.value.connected)false else{
                scope.launch{runCatching{write(stream,JSONObject().put("type","destination").put("query",PhoneLinkPolicy.text(query,180)))}.onFailure{runCatching{active.close()}}};true
            }
        }
        val writer=launch{
            try{while(isActive){write(stream,if(phone)snapshot() else JSONObject().put("type","ping"));delay(1000)}}
            catch(e:CancellationException){throw e}catch(_:Exception){runCatching{active.close()}}
        }
        val watchdog=launch{while(isActive){delay(2000);if(!PhoneLinkPolicy.fresh(received,SystemClock.elapsedRealtime())){runCatching{active.close()};break}}}
        try{while(isActive){val frame=read(input);received=SystemClock.elapsedRealtime();consume(frame)}}
        finally{writer.cancel();watchdog.cancel();runCatching{active.close()}}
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
            frame.put("media",media)
            // Escaped Unicode and long guidance must not exceed the negotiated frame bound.
            if(!PhoneLinkPolicy.validFrameSize(frame.toString().toByteArray(Charsets.UTF_8).size+8))media.remove("art")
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
                if(!PhoneLinkPolicy.validFrameSize(frame.toString().toByteArray(Charsets.UTF_8).size+8))frame.remove("obd")
            }
        }
        return frame
    }
    private fun consume(frame:JSONObject){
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
                val m=media?.let{MediaSnapshot(connected=true,packageName="phone-media",appName="Phone · "+PhoneLinkPolicy.text(it.optString("app"),80),
                    title=PhoneLinkPolicy.text(it.optString("title"),180),artist=PhoneLinkPolicy.text(it.optString("artist"),180),playing=it.optBoolean("playing"),
                    actions=it.optLong("actions") and (PlaybackState.ACTION_PLAY or PlaybackState.ACTION_PAUSE or PlaybackState.ACTION_PLAY_PAUSE or PlaybackState.ACTION_SKIP_TO_NEXT or PlaybackState.ACTION_SKIP_TO_PREVIOUS),
                    sessionButtons=it.optBoolean("buttons"),sessionRevision=it.optLong("revision"),fromPhone=true,
                    artwork=decodeThumbnail(it.optString("art")),clock=if(validLinkClock(it.optLong("position",-1),it.optLong("duration",-1)))MediaClock(
                        it.optLong("position"),it.optLong("duration"),SystemClock.elapsedRealtime(),it.optBoolean("playing"),it.optDouble("rate",1.0).takeIf{r->r.isFinite()&&r in 0.0..4.0}?.toFloat()?:1f
                    )else null)}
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
                deliver{GuidanceBus.phoneSnapshot(sample);MediaBridge.phoneSnapshot(m);ObdBridge.phoneSnapshot(vehicle)}
            }
            "destination"->{
                require(!phone)
                val query=PhoneLinkPolicy.text(frame.getString("query"),180).trim()
                require(query.length>=3)
                deliver{PhoneLink.receiveDestination(query)}
            }
            "command"->{
                require(phone)
                val revision=frame.getLong("revision");val action=frame.getString("action")
                require(action in PhoneLinkPolicy.commands)
                deliver{MediaBridge.localCommand(action,revision)}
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
    private fun clearRemote(){PhoneLink.sender=null;PhoneLink.destinationSender=null;PhoneLink.receiveDestination(null);GuidanceBus.phoneSnapshot(null);MediaBridge.phoneSnapshot(null);ObdBridge.phoneSnapshot(null)}
    override fun onDestroy(){
        scope.cancel();runCatching{socket?.close()};runCatching{server?.close()}
        output=null;if(PhoneLink.owner===this){PhoneLink.owner=null;clearRemote();val previous=PhoneLink.state.value;PhoneLink.update(PhoneLinkState(detail=if(previous.running||previous.connected)"Disconnected" else previous.detail))};super.onDestroy()
    }
}
/** Notification action stays a service action and never steals the foreground. */
class StopPhoneLinkService:Service(){
    override fun onBind(intent:Intent?)=null
    override fun onStartCommand(intent:Intent?,flags:Int,startId:Int):Int{PhoneLink.stop(this);stopSelf();return START_NOT_STICKY}
}
