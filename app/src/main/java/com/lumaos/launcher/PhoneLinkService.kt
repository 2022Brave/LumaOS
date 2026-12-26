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
    internal var sender:((String,Long)->Boolean)?=null
    internal var destinationSender:((String)->Boolean)?=null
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
    fun start(c:Context,phone:Boolean,peer:String):Boolean = runCatching {
        require(hasPermission(c)&&peer.isNotBlank())
        c.startForegroundService(Intent(c,PhoneLinkService::class.java).putExtra("phone",phone).putExtra("peer",peer));true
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
    private var timeout:Job?=null
    override fun onBind(intent:Intent?)=null
    override fun onStartCommand(intent:Intent?,flags:Int,startId:Int):Int{
        if(intent==null||!PhoneLink.hasPermission(this)){stopSelf();return START_NOT_STICKY}
        // One session at a time; a running session must be disconnected before reconfiguration.
        if(worker!=null)return START_NOT_STICKY
        phone=intent.getBooleanExtra("phone",false)
        val peer=intent.getStringExtra("peer").orEmpty()
        if(peer.isBlank()){stopSelf();return START_NOT_STICKY}
        try{
            val nm=getSystemService(NotificationManager::class.java)
            nm.createNotificationChannel(NotificationChannel("phone-link","Phone connection",NotificationManager.IMPORTANCE_LOW))
            val open=PendingIntent.getActivity(this,6,Intent(this,MainActivity::class.java).putExtra("open_phone_link",true),PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT)
            val stop=PendingIntent.getService(this,7,Intent(this,StopPhoneLinkService::class.java),PendingIntent.FLAG_IMMUTABLE)
            val n=Notification.Builder(this,"phone-link").setSmallIcon(android.R.drawable.stat_sys_data_bluetooth)
                .setContentTitle("LumaOS phone link").setContentText("Navigation and media controls · Bluetooth audio stays with your car")
                .setContentIntent(open).setOngoing(true).addAction(Notification.Action.Builder(null,"Disconnect",stop).build()).build()
            if(Build.VERSION.SDK_INT>=29)startForeground(326,n,ServiceInfo.FOREGROUND_SERVICE_TYPE_CONNECTED_DEVICE) else startForeground(326,n)
        }catch(_:Exception){PhoneLink.update(PhoneLinkState(detail="Allow Nearby devices access, then connect again"));stopSelf();return START_NOT_STICKY}
        PhoneLink.update(PhoneLinkState(true,false,phone,if(phone)"Connecting to head unit…" else "Waiting for selected phone…"))
        worker=scope.launch{
            try{
                val adapter=getSystemService(BluetoothManager::class.java)?.adapter?:error("Bluetooth unavailable")
                require(adapter.isEnabled)
                val selected=adapter.bondedDevices.firstOrNull{it.address==peer}?:error("Pair in Bluetooth settings first")
                if(phone){
                    val client=selected.createRfcommSocketToServiceRecord(uuid);socket=client
                    timeout=scope.launch{delay(15000);if(output==null)runCatching{client.close()}}
                    client.connect();timeout?.cancel()
                }else{
                    val listener=adapter.listenUsingRfcommWithServiceRecord("LumaOS Phone Link",uuid);server=listener
                    while(isActive){
                        val incoming=listener.accept()
                        if(PhoneLinkPolicy.acceptsPeer(peer,incoming.remoteDevice.address,incoming.remoteDevice.bondState==BluetoothDevice.BOND_BONDED)){
                            socket=incoming;break
                        }else incoming.close()
                    }
                    listener.close();server=null
                }
                val active=checkNotNull(socket)
                output=DataOutputStream(active.outputStream)
                // Require protocol hello from the other role before accepting payloads.
                write(JSONObject().put("v",PhoneLinkPolicy.VERSION).put("type","hello").put("phone",phone))
                val input=DataInputStream(active.inputStream)
                val hello=read(input)
                require(hello.getString("type")=="hello"&&hello.getBoolean("phone")!=phone)
                received=SystemClock.elapsedRealtime()
                main.post{PhoneLink.update(PhoneLinkState(true,true,phone,"Connected · Bluetooth audio uses the factory player"))}
                PhoneLink.sender={command,revision->
                    if(phone||command !in PhoneLinkPolicy.commands||!PhoneLink.state.value.connected)false
                    else {scope.launch{runCatching{write(JSONObject().put("type","command").put("action",command).put("revision",revision))}.onFailure{runCatching{socket?.close()}}};true}
                }
                PhoneLink.destinationSender={query->
                    if(!phone||!PhoneLink.state.value.connected)false else{
                        scope.launch{runCatching{write(JSONObject().put("type","destination").put("query",PhoneLinkPolicy.text(query,180)))}.onFailure{runCatching{socket?.close()}}};true
                    }
                }
                val writer=launch{
                    while(isActive){
                        write(if(phone)snapshot() else JSONObject().put("type","ping"))
                        delay(1000)
                    }
                }
                val watchdog=launch{
                    while(isActive){delay(2000);if(!PhoneLinkPolicy.fresh(received,SystemClock.elapsedRealtime())){runCatching{active.close()};break}}
                }
                try{while(isActive){val frame=read(input);received=SystemClock.elapsedRealtime();consume(frame)}}
                finally{writer.cancel();watchdog.cancel()}
            }catch(e:CancellationException){throw e}
            catch(_:Exception){main.post{PhoneLink.update(PhoneLinkState(detail="Link ended. Check Bluetooth and reconnect on both devices."))}}
            finally{runCatching{socket?.close()};runCatching{server?.close()};main.post{clearRemote()};stopSelf()}
        }
        // A peer that never sends a hello must not hold a service/socket indefinitely.
        scope.launch{delay(20000);if(!PhoneLink.state.value.connected){runCatching{socket?.close()};runCatching{server?.close()};stopSelf()}}
        return START_NOT_STICKY
    }
    private fun read(input:DataInputStream):JSONObject{
        val n=input.readInt();require(PhoneLinkPolicy.validFrameSize(n))
        val bytes=ByteArray(n);input.readFully(bytes)
        return JSONObject(String(bytes,Charsets.UTF_8)).also{require(it.getInt("v")==PhoneLinkPolicy.VERSION)}
    }
    @Synchronized private fun write(frame:JSONObject){
        frame.put("v",PhoneLinkPolicy.VERSION)
        val bytes=frame.toString().toByteArray(Charsets.UTF_8)
        require(PhoneLinkPolicy.validFrameSize(bytes.size))
        val stream=checkNotNull(output);stream.writeInt(bytes.size);stream.write(bytes);stream.flush()
    }
    private fun snapshot():JSONObject{
        val g=GuidanceBus.session.value.guidance
        val m=MediaBridge.localState.value
        val frame=JSONObject().put("type","snapshot")
        if(g!=null&&g.provider==Provider.GOOGLE)frame.put("nav",JSONObject().put("title",g.title).put("detail",g.detail))
        // Track metadata and player actions only; no notification bodies or playlist contents.
        if(m.packageName!=null)frame.put("media",JSONObject().put("title",PhoneLinkPolicy.text(m.title,180))
            .put("artist",PhoneLinkPolicy.text(m.artist,180)).put("app",PhoneLinkPolicy.text(m.appName,80))
            .put("playing",m.playing).put("actions",m.actions).put("buttons",m.sessionButtons).put("revision",m.sessionRevision))
        return frame
    }
    private fun consume(frame:JSONObject){
        when(frame.getString("type")){
            "ping"->require(phone)
            "snapshot"->{
                require(!phone)
                val nav=frame.optJSONObject("nav")
                val media=frame.optJSONObject("media")
                val sample=nav?.let{NotificationSample(Provider.GOOGLE.packageName!!,"phone-google","navigation",null,true,false,
                    PhoneLinkPolicy.text(it.optString("title"),180),PhoneLinkPolicy.text(it.optString("detail"),260),System.currentTimeMillis())}
                val m=media?.let{MediaSnapshot(connected=true,packageName="phone-media",appName="Phone · "+PhoneLinkPolicy.text(it.optString("app"),80),
                    title=PhoneLinkPolicy.text(it.optString("title"),180),artist=PhoneLinkPolicy.text(it.optString("artist"),180),playing=it.optBoolean("playing"),
                    actions=it.optLong("actions") and (PlaybackState.ACTION_PLAY or PlaybackState.ACTION_PAUSE or PlaybackState.ACTION_PLAY_PAUSE or PlaybackState.ACTION_SKIP_TO_NEXT or PlaybackState.ACTION_SKIP_TO_PREVIOUS),
                    sessionButtons=it.optBoolean("buttons"),sessionRevision=it.optLong("revision"),fromPhone=true)}
                main.post{GuidanceBus.phoneSnapshot(sample);MediaBridge.phoneSnapshot(m)}
            }
            "destination"->{
                require(!phone)
                val query=PhoneLinkPolicy.text(frame.getString("query"),180).trim()
                require(query.length>=3)
                main.post{PhoneLink.receiveDestination(query)}
            }
            "command"->{
                require(phone)
                val revision=frame.getLong("revision");val action=frame.getString("action")
                require(action in PhoneLinkPolicy.commands)
                main.post{when(action){"toggle"->MediaBridge.toggle(revision);"previous"->MediaBridge.previous(revision);"next"->MediaBridge.next(revision)}}
            }
            else->error("Unexpected message")
        }
    }
    private fun clearRemote(){PhoneLink.sender=null;PhoneLink.destinationSender=null;PhoneLink.receiveDestination(null);GuidanceBus.phoneSnapshot(null);MediaBridge.phoneSnapshot(null)}
    override fun onDestroy(){
        scope.cancel();runCatching{socket?.close()};runCatching{server?.close()}
        clearRemote();val previous=PhoneLink.state.value;PhoneLink.update(PhoneLinkState(detail=if(previous.running||previous.connected)"Disconnected" else previous.detail));super.onDestroy()
    }
}
/** Notification action stays a service action and never steals the foreground. */
class StopPhoneLinkService:Service(){
    override fun onBind(intent:Intent?)=null
    override fun onStartCommand(intent:Intent?,flags:Int,startId:Int):Int{PhoneLink.stop(this);stopSelf();return START_NOT_STICKY}
}
