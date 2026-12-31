package com.lumaos.launcher
import android.app.ActivityManager
import android.os.Build
import android.content.ComponentName
import android.content.Context
import android.graphics.Bitmap
import android.media.MediaMetadata
import android.media.session.MediaController
import android.media.session.MediaSession
import android.media.session.MediaSessionManager
import android.media.session.PlaybackState
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import android.view.KeyEvent
import com.lumaos.launcher.core.EventLog
import com.lumaos.launcher.core.MediaClock
import com.lumaos.launcher.core.mediaArtworkMaxEdge
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow

enum class PlaybackDispatch{PLAY,PAUSE,TOGGLE_KEY,EXPLICIT_PLAY_KEY,EXPLICIT_PAUSE_KEY,UNAVAILABLE}
/** A session advertising only PLAY_PAUSE may ignore transport play()/pause().
 * Select exactly one supported command and never send duplicate fallbacks. */
fun playbackDispatch(snapshot:MediaSnapshot,wantPlaying:Boolean,explicit:Boolean=false):PlaybackDispatch{
    val action=if(wantPlaying)PlaybackState.ACTION_PLAY else PlaybackState.ACTION_PAUSE
    return when{
        snapshot.advertised(action)->if(wantPlaying)PlaybackDispatch.PLAY else PlaybackDispatch.PAUSE
        snapshot.advertised(PlaybackState.ACTION_PLAY_PAUSE)->PlaybackDispatch.TOGGLE_KEY
        snapshot.supports(action)->if(explicit){
            if(wantPlaying)PlaybackDispatch.EXPLICIT_PLAY_KEY else PlaybackDispatch.EXPLICIT_PAUSE_KEY
        }else PlaybackDispatch.TOGGLE_KEY
        else->PlaybackDispatch.UNAVAILABLE
    }
}

data class MediaQueueTrack(val id:Long,val title:String,val subtitle:String)
data class MediaSessionChoice(val packageName:String,val appName:String,val playing:Boolean)
class MediaRefreshHealth(private val staleAfter:Int=3){
    init{require(staleAfter>0)}
    var consecutiveFailures=0
        private set
    fun failed():Boolean{consecutiveFailures++;return consecutiveFailures>=staleAfter}
    fun recovered(){consecutiveFailures=0}
}
data class MediaSnapshot(
    val connected:Boolean=false,val packageName:String?=null,val appName:String="",val title:String="",val artist:String="",
    val artwork:Bitmap?=null,val playing:Boolean=false,val actions:Long=0,val clock:MediaClock?=null,val sessionButtons:Boolean=false,val sessionRevision:Long=0L,
    val sessions:List<MediaSessionChoice> = emptyList(), val fromPhone:Boolean=false,
    val queue:List<MediaQueueTrack> = emptyList(),val activeQueueId:Long?=null,
    val queueRevision:Long=0L,val trackRevision:Long=0L,val queueTotal:Int=0,val queueOffset:Int=0
){
    fun advertised(action:Long)=actions and action !=0L
    // Some legacy sessions advertise no actions but explicitly handle media buttons.
    fun supports(action:Long)=advertised(action)||(actions==0L&&sessionButtons&&action in setOf(PlaybackState.ACTION_PLAY,PlaybackState.ACTION_PAUSE,PlaybackState.ACTION_PLAY_PAUSE,PlaybackState.ACTION_SKIP_TO_PREVIOUS,PlaybackState.ACTION_SKIP_TO_NEXT))
}
object MediaBridge{
    private val main=Handler(Looper.getMainLooper())
    private val _state=MutableStateFlow(MediaSnapshot())
    val localState=_state.asStateFlow()
    private val displayed=MutableStateFlow(MediaSnapshot())
    val state=displayed.asStateFlow()
    private var phoneMedia:MediaSnapshot?=null
    private var displayRevision=0L
    private var displayedKey:Triple<Boolean,String?,Long>?=null
    fun phoneSnapshot(snapshot:MediaSnapshot?){phoneMedia=snapshot;publishDisplayed()}
    private fun emit(snapshot:MediaSnapshot){_state.value=snapshot;publishDisplayed()}
    private fun publishDisplayed(){
        val local=_state.value
        val phone=phoneMedia
        val chosen=if(phone!=null&& (phone.playing||!local.playing))phone else local
        val key=Triple(chosen.fromPhone,chosen.packageName,chosen.sessionRevision)
        if(displayedKey!=key){displayedKey=key;displayRevision++}
        displayed.value=chosen.copy(sessionRevision=displayRevision)
    }
    private fun displayedCommand(expected:Long?,action:String):Boolean{
        val shown=displayed.value
        if(expected!=null&&expected!=shown.sessionRevision)return false
        return if(shown.fromPhone){
            val remote=phoneMedia?:return false
            PhoneLink.command(action,remote.sessionRevision)
        }else localCommand(action,_state.value.sessionRevision)
    }
    private var manager:MediaSessionManager?=null
    private var context:Context?=null
    private var component:ComponentName?=null
    private var controller:MediaController?=null
    private var selected:MediaSession.Token?=null
    private var preferredPackage:String?=null
    private var revision=0L
    private var queueEpoch=0L
    private var trackEpoch=0L
    private var trackKey:List<Any?>?=null
    private val watchers=mutableMapOf<MediaSession.Token,Pair<MediaController,MediaController.Callback>>()
    private var callback:MediaController.Callback?=null
    private var lastArt:Bitmap?=null
    private var scaledArt:Bitmap?=null
    private var artworkEdge=512
    private val labelCache=mutableMapOf<String,String>()
    private var availableSessions:List<MediaSessionChoice> = emptyList()
    private val refreshHealth=MediaRefreshHealth()
    private val sessionsListener=MediaSessionManager.OnActiveSessionsChangedListener{list->acceptSessions(list.orEmpty())}
    private fun appLabel(pkg:String):String=labelCache.getOrPut(pkg){
        runCatching{val pm=context!!.packageManager;pm.getApplicationLabel(pm.getApplicationInfo(pkg,0)).toString()}.getOrDefault(pkg)
    }
    fun selectSession(packageName:String):Boolean{
        val m=manager?:return false
        val id=component?:return false
        preferredPackage=packageName
        EventLog.record("MEDIA","manual_select=$packageName")
        return runCatching{acceptSessions(m.getActiveSessions(id));_state.value.packageName==packageName}.getOrDefault(false)
    }
    fun connect(c:Context,listener:ComponentName){
        disconnect()
        context=c.applicationContext
        artworkEdge=runCatching{
            val manager=c.getSystemService(ActivityManager::class.java)
            val info=ActivityManager.MemoryInfo().also{manager?.getMemoryInfo(it)}
            val display=c.resources.displayMetrics
            if(BuildConfig.LUMA_EDITION=="lite")512 else mediaArtworkMaxEdge(Build.VERSION.SDK_INT,info.totalMem/(1024L*1024L),manager?.isLowRamDevice?:true,maxOf(display.widthPixels,display.heightPixels))
        }.getOrDefault(512)
        val m=c.getSystemService(MediaSessionManager::class.java)?:return
        manager=m;component=listener
        try{m.addOnActiveSessionsChangedListener(sessionsListener,listener,main)}
        catch(e:Exception){disconnect();return}
        EventLog.record("MEDIA","bridge_connected")
        refresh()
    }
    fun refresh(){
        val m=manager?:return;val id=component?:return
        try{acceptSessions(m.getActiveSessions(id))}
        catch(e:Exception){refreshFailed()}
    }
    private fun acceptSessions(list:List<MediaController>){
        try{updateSessions(list);refreshHealth.recovered()}
        catch(e:Exception){refreshFailed()}
    }
    private fun refreshFailed(){
        // Binder/service hiccups must not unregister the active-session listener.
        // After a bounded failure window, remove stale controls while remaining connected;
        // the next successful listener callback or 15-second poll repopulates sessions.
        if(refreshHealth.failed()){
            EventLog.record("MEDIA","refresh_failed_cleared")
            clearController();availableSessions=emptyList();publish()
        }
    }
    private fun updateSessions(list:List<MediaController>){
        val controllers=list.filter{it.packageName!=context?.packageName}
            .sortedByDescending{it.playbackState?.state==PlaybackState.STATE_PLAYING}
        availableSessions=controllers.distinctBy{it.packageName}.map{c->
            MediaSessionChoice(c.packageName,appLabel(c.packageName),c.playbackState?.state==PlaybackState.STATE_PLAYING)
        }
        val playing=controllers.filter{it.playbackState?.state==PlaybackState.STATE_PLAYING}
        val pinned=preferredPackage?.let{pkg->controllers.firstOrNull{it.packageName==pkg}}
        if(pinned==null)preferredPackage=null
        val chosen=pinned?.takeIf{it.playbackState?.state==PlaybackState.STATE_PLAYING||playing.isEmpty()}
            ?:playing.firstOrNull{it.sessionToken==selected}?:playing.firstOrNull()
            ?:pinned
            ?:controllers.firstOrNull{it.sessionToken==selected}
            ?:controllers.firstOrNull{it.metadata!=null}
            ?:controllers.firstOrNull()
        if(chosen?.sessionToken!=selected){
            clearController()
            if(chosen!=null){
                controller=chosen;selected=chosen.sessionToken;revision++
                EventLog.record("MEDIA","session=${chosen.packageName} count=${availableSessions.size}")
                val cb=object:MediaController.Callback(){
                    override fun onMetadataChanged(metadata:MediaMetadata?){if(selected==chosen.sessionToken)publish()}
                    override fun onQueueChanged(queue:MutableList<MediaSession.QueueItem>?){if(selected==chosen.sessionToken)publish()}
                    override fun onPlaybackStateChanged(state:PlaybackState?){if(selected==chosen.sessionToken)refresh()}
                    override fun onSessionDestroyed(){if(selected==chosen.sessionToken){clearController();refresh()}}
                }
                callback=cb
                runCatching{chosen.registerCallback(cb,main)}
            }
        }
        // An already-active, non-selected player can start playing without changing the
        // active-session list. Observe its playback state as well as the selected session.
        syncWatchers(controllers)
        publish()
    }
    private fun syncWatchers(controllers:List<MediaController>){
        val desired=controllers.filter{it.sessionToken!=selected}.associateBy{it.sessionToken}
        val obsolete=watchers.keys.filter{it !in desired}
        for(token in obsolete)watchers.remove(token)?.let{(c,cb)->runCatching{c.unregisterCallback(cb)}}
        desired.forEach{(token,c)->
            if(token !in watchers){
                val cb=object:MediaController.Callback(){
                    override fun onPlaybackStateChanged(state:PlaybackState?){if(token in watchers)refresh()}
                    override fun onSessionDestroyed(){if(token in watchers)refresh()}
                }
                if(runCatching{c.registerCallback(cb,main)}.isSuccess)watchers[token]=c to cb
            }
        }
    }
    private fun publish(){
        val c=controller
        if(c==null){emit(MediaSnapshot(connected=manager!=null,sessionRevision=revision,sessions=availableSessions));return}
        val md=c.metadata;val ps=c.playbackState
        val raw=md?.getBitmap(MediaMetadata.METADATA_KEY_ART)?:md?.getBitmap(MediaMetadata.METADATA_KEY_ALBUM_ART)?:md?.getBitmap(MediaMetadata.METADATA_KEY_DISPLAY_ICON)
        if(raw!==lastArt){
            lastArt=raw
            scaledArt=runCatching{raw?.let{
                val longest=maxOf(it.width,it.height)
                if(longest<=artworkEdge)it else Bitmap.createScaledBitmap(it,(it.width*artworkEdge.toDouble()/longest).toInt().coerceAtLeast(1),(it.height*artworkEdge.toDouble()/longest).toInt().coerceAtLeast(1),true)
            }}.getOrNull()
        }
        val label=appLabel(c.packageName)
        val playing=ps?.state==PlaybackState.STATE_PLAYING
        val clock=ps?.let{MediaClock(it.position,md?.getLong(MediaMetadata.METADATA_KEY_DURATION)?:0L,it.lastPositionUpdateTime.takeIf{t->t>0}?:SystemClock.elapsedRealtime(),playing,it.playbackSpeed)}
        // Only the queue voluntarily exposed by the active Android MediaSession is used.
        val rawQueue=runCatching{c.queue.orEmpty()}.getOrDefault(emptyList())
        val queue=rawQueue.take(100).filter{it.queueId!=MediaSession.QueueItem.UNKNOWN_ID.toLong()}.map{item->
            MediaQueueTrack(item.queueId,item.description.title?.toString()?.take(160).orEmpty().ifBlank{"Track"},item.description.subtitle?.toString()?.take(160).orEmpty())
        }.distinctBy{it.id}
        val activeId=ps?.activeQueueItemId?.takeIf{it!=MediaSession.QueueItem.UNKNOWN_ID.toLong()}
        val title=md?.getString(MediaMetadata.METADATA_KEY_TITLE)?:md?.getString(MediaMetadata.METADATA_KEY_DISPLAY_TITLE).orEmpty()
        val artist=md?.getString(MediaMetadata.METADATA_KEY_ARTIST)?:md?.getString(MediaMetadata.METADATA_KEY_ALBUM_ARTIST).orEmpty()
        val key=listOf(revision,md?.getString(MediaMetadata.METADATA_KEY_MEDIA_ID),title,artist,clock?.duration,activeId)
        if(key!=trackKey){trackKey=key;trackEpoch++}
        if(queue!=_state.value.queue||rawQueue.size!=_state.value.queueTotal||_state.value.sessionRevision!=revision)queueEpoch++
        emit(MediaSnapshot(true,c.packageName,label,title,artist,scaledArt,playing,ps?.actions?:0L,clock,ps!=null&&runCatching{c.flags and MediaSession.FLAG_HANDLES_MEDIA_BUTTONS.toLong()!=0L}.getOrDefault(false),revision,availableSessions,
            queue=queue,activeQueueId=activeId,queueRevision=queueEpoch,trackRevision=trackEpoch,queueTotal=rawQueue.size.coerceAtMost(100000)))
    }
    private fun clearController(){
        if(selected!=null)revision++
        callback?.let{cb->runCatching{controller?.unregisterCallback(cb)}}
        callback=null;controller=null;selected=null;lastArt=null;scaledArt=null
    }
    fun disconnect(){
        runCatching{manager?.removeOnActiveSessionsChangedListener(sessionsListener)}
        watchers.values.forEach{(c,cb)->runCatching{c.unregisterCallback(cb)}}
        watchers.clear()
        clearController();refreshHealth.recovered();preferredPackage=null;availableSessions=emptyList();labelCache.clear();manager=null;component=null;context=null;emit(MediaSnapshot(sessionRevision=revision))
    }
    private fun mediaKey(c:MediaController,key:Int):Boolean{
        val time=SystemClock.uptimeMillis()
        val down=c.dispatchMediaButtonEvent(KeyEvent(time,time,KeyEvent.ACTION_DOWN,key,0))
        val up=c.dispatchMediaButtonEvent(KeyEvent(time,SystemClock.uptimeMillis(),KeyEvent.ACTION_UP,key,0))
        return down||up
    }
    fun toggle(expectedRevision:Long?=null)=displayedCommand(expectedRevision,"toggle")
    fun previous(expectedRevision:Long?=null)=displayedCommand(expectedRevision,"previous")
    fun next(expectedRevision:Long?=null)=displayedCommand(expectedRevision,"next")
    /** Handle only key events delivered to the foreground launcher while the
     * selected session is remote. Local/OS/vendor AVRCP routing stays untouched. */
    fun remoteHardwareCommand(action:String):Boolean{
        val shown=displayed.value
        if(!shown.fromPhone||shown.packageName==null)return false
        val ok=displayedCommand(shown.sessionRevision,action)
        EventLog.record("MEDIA","hardware_${action} ${if(ok)"queued" else "unavailable"}")
        return ok
    }
    fun localCommand(action:String,expectedRevision:Long):Boolean=when(action){
        "toggle","play","pause"->command(expectedRevision){c,s->
            val wanted=when(action){"play"->true;"pause"->false;else->!s.playing}
            if(action!="toggle"&&wanted==s.playing)true else when(playbackDispatch(s,wanted,action!="toggle")){
                PlaybackDispatch.PLAY->{c.transportControls.play();true}
                PlaybackDispatch.PAUSE->{c.transportControls.pause();true}
                PlaybackDispatch.TOGGLE_KEY->mediaKey(c,KeyEvent.KEYCODE_MEDIA_PLAY_PAUSE)
                PlaybackDispatch.EXPLICIT_PLAY_KEY->mediaKey(c,KeyEvent.KEYCODE_MEDIA_PLAY)
                PlaybackDispatch.EXPLICIT_PAUSE_KEY->mediaKey(c,KeyEvent.KEYCODE_MEDIA_PAUSE)
                PlaybackDispatch.UNAVAILABLE->false
            }
        }
        "previous"->command(expectedRevision){c,s->if(s.advertised(PlaybackState.ACTION_SKIP_TO_PREVIOUS)){c.transportControls.skipToPrevious();true}else if(s.supports(PlaybackState.ACTION_SKIP_TO_PREVIOUS))mediaKey(c,KeyEvent.KEYCODE_MEDIA_PREVIOUS) else false}
        "next"->command(expectedRevision){c,s->if(s.advertised(PlaybackState.ACTION_SKIP_TO_NEXT)){c.transportControls.skipToNext();true}else if(s.supports(PlaybackState.ACTION_SKIP_TO_NEXT))mediaKey(c,KeyEvent.KEYCODE_MEDIA_NEXT) else false}
        else->false
    }
    fun seek(position:Long,expectedRevision:Long?=null,expectedTrackRevision:Long?=null):Boolean{
        val shown=displayed.value
        if(expectedRevision!=null&&expectedRevision!=shown.sessionRevision||
            expectedTrackRevision!=null&&expectedTrackRevision!=shown.trackRevision)return false
        if(shown.fromPhone){
            val remote=phoneMedia?:return false
            if(expectedTrackRevision==null||remote.trackRevision<=0||!remote.advertised(PlaybackState.ACTION_SEEK_TO)||
                position !in 0..(remote.clock?.duration?:-1L))return false
            return PhoneLink.advancedCommand("seek",remote.sessionRevision,remote.trackRevision,position)
        }
        return localSeek(_state.value.sessionRevision,expectedTrackRevision,position)
    }
    fun localSeek(expectedRevision:Long,expectedTrackRevision:Long?,position:Long):Boolean=
        command(expectedRevision){c,s->
            val duration=s.clock?.duration?:0L
            if(expectedTrackRevision!=null&&expectedTrackRevision!=s.trackRevision||
                duration<=0||position !in 0..duration||!s.advertised(PlaybackState.ACTION_SEEK_TO))false
            else{c.transportControls.seekTo(position);true}
        }
    fun selectQueueTrack(id:Long,expectedRevision:Long,expectedQueueRevision:Long?=null):Boolean{
        val shown=displayed.value
        if(shown.sessionRevision!=expectedRevision||expectedQueueRevision!=null&&expectedQueueRevision!=shown.queueRevision)return false
        if(shown.fromPhone){
            val remote=phoneMedia?:return false
            if(expectedQueueRevision==null||remote.queueRevision<=0||!remote.advertised(PlaybackState.ACTION_SKIP_TO_QUEUE_ITEM)||remote.queue.none{it.id==id})return false
            return PhoneLink.advancedCommand("queue",remote.sessionRevision,remote.queueRevision,id)
        }
        return localSelectQueue(_state.value.sessionRevision,expectedQueueRevision,id)
    }
    fun localSelectQueue(expectedRevision:Long,expectedQueueRevision:Long?,id:Long):Boolean=
        command(expectedRevision){c,s->
            if(expectedQueueRevision!=null&&expectedQueueRevision!=s.queueRevision||
                !s.advertised(PlaybackState.ACTION_SKIP_TO_QUEUE_ITEM)||s.queue.none{it.id==id})false
            else{c.transportControls.skipToQueueItem(id);true}
        }
    private fun command(expectedRevision:Long?,action:(MediaController,MediaSnapshot)->Boolean):Boolean{
        // A handover between a button press and refresh must not control a different session.
        if(expectedRevision!=null&&expectedRevision!=revision)return false
        val intended=selected?:return false
        val intendedRevision=revision
        refresh()
        val c=controller?:return false
        val snapshot=_state.value
        if(selected!=intended||revision!=intendedRevision||snapshot.packageName!=c.packageName)return false
        return runCatching{action(c,snapshot)}.getOrDefault(false)
    }
}
