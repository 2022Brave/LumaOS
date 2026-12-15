package com.lumaos.launcher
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
import com.lumaos.launcher.core.MediaClock
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow

data class MediaSnapshot(
    val connected:Boolean=false,val packageName:String?=null,val appName:String="",val title:String="",val artist:String="",
    val artwork:Bitmap?=null,val playing:Boolean=false,val actions:Long=0,val clock:MediaClock?=null
){
    fun supports(action:Long)=actions and action !=0L
}
object MediaBridge{
    private val main=Handler(Looper.getMainLooper())
    private val _state=MutableStateFlow(MediaSnapshot())
    val state=_state.asStateFlow()
    private var manager:MediaSessionManager?=null
    private var context:Context?=null
    private var component:ComponentName?=null
    private var controller:MediaController?=null
    private var selected:MediaSession.Token?=null
    private var callback:MediaController.Callback?=null
    private var lastArt:Bitmap?=null
    private var scaledArt:Bitmap?=null
    private val sessionsListener=MediaSessionManager.OnActiveSessionsChangedListener{list->updateSessions(list.orEmpty())}
    fun connect(c:Context,listener:ComponentName){
        disconnect()
        context=c.applicationContext
        val m=c.getSystemService(MediaSessionManager::class.java)?:return
        manager=m;component=listener
        try{
            m.addOnActiveSessionsChangedListener(sessionsListener,listener,main)
            updateSessions(m.getActiveSessions(listener))
        }catch(e:Exception){disconnect()}
    }
    fun refresh(){
        val m=manager?:return;val id=component?:return
        try{updateSessions(m.getActiveSessions(id))}catch(e:Exception){disconnect()}
    }
    private fun updateSessions(list:List<MediaController>){
        val controllers=list.filter{it.packageName!=context?.packageName}
        val chosen=controllers.firstOrNull{it.playbackState?.state==PlaybackState.STATE_PLAYING}
            ?:controllers.firstOrNull{it.sessionToken==selected}
            ?:controllers.firstOrNull{it.metadata!=null}
            ?:controllers.firstOrNull()
        if(chosen?.sessionToken!=selected){
            clearController()
            if(chosen!=null){
                controller=chosen;selected=chosen.sessionToken
                val cb=object:MediaController.Callback(){
                    override fun onMetadataChanged(metadata:MediaMetadata?){publish()}
                    override fun onPlaybackStateChanged(state:PlaybackState?){refresh()}
                    override fun onSessionDestroyed(){refresh()}
                }
                callback=cb
                runCatching{chosen.registerCallback(cb,main)}
            }
        }
        publish()
    }
    private fun publish(){
        val c=controller
        if(c==null){_state.value=MediaSnapshot(connected=manager!=null);return}
        val md=c.metadata;val ps=c.playbackState
        val raw=md?.getBitmap(MediaMetadata.METADATA_KEY_ART)?:md?.getBitmap(MediaMetadata.METADATA_KEY_ALBUM_ART)?:md?.getBitmap(MediaMetadata.METADATA_KEY_DISPLAY_ICON)
        if(raw!==lastArt){
            lastArt=raw
            scaledArt=runCatching{raw?.let{
                val longest=maxOf(it.width,it.height)
                if(longest<=512)it else Bitmap.createScaledBitmap(it,(it.width*512.0/longest).toInt().coerceAtLeast(1),(it.height*512.0/longest).toInt().coerceAtLeast(1),true)
            }}.getOrNull()
        }
        val label=runCatching{val pm=context!!.packageManager;pm.getApplicationLabel(pm.getApplicationInfo(c.packageName,0)).toString()}.getOrDefault(c.packageName)
        val playing=ps?.state==PlaybackState.STATE_PLAYING
        val clock=ps?.let{MediaClock(it.position,md?.getLong(MediaMetadata.METADATA_KEY_DURATION)?:0L,it.lastPositionUpdateTime.takeIf{t->t>0}?:SystemClock.elapsedRealtime(),playing,it.playbackSpeed)}
        _state.value=MediaSnapshot(true,c.packageName,label,md?.getString(MediaMetadata.METADATA_KEY_TITLE)?:md?.getString(MediaMetadata.METADATA_KEY_DISPLAY_TITLE).orEmpty(),md?.getString(MediaMetadata.METADATA_KEY_ARTIST)?:md?.getString(MediaMetadata.METADATA_KEY_ALBUM_ARTIST).orEmpty(),scaledArt,playing,ps?.actions?:0L,clock)
    }
    private fun clearController(){
        callback?.let{cb->runCatching{controller?.unregisterCallback(cb)}}
        callback=null;controller=null;selected=null;lastArt=null;scaledArt=null
    }
    fun disconnect(){
        runCatching{manager?.removeOnActiveSessionsChangedListener(sessionsListener)}
        clearController();manager=null;component=null;context=null;_state.value=MediaSnapshot()
    }
    fun toggle():Boolean=command{c,s->
        if(s.playing&&(s.supports(PlaybackState.ACTION_PAUSE)||s.supports(PlaybackState.ACTION_PLAY_PAUSE)))c.transportControls.pause()
        else if(!s.playing&&(s.supports(PlaybackState.ACTION_PLAY)||s.supports(PlaybackState.ACTION_PLAY_PAUSE)))c.transportControls.play()
        else return@command false
        true
    }
    fun previous()=command{c,s->if(!s.supports(PlaybackState.ACTION_SKIP_TO_PREVIOUS))false else{c.transportControls.skipToPrevious();true}}
    fun next()=command{c,s->if(!s.supports(PlaybackState.ACTION_SKIP_TO_NEXT))false else{c.transportControls.skipToNext();true}}
    fun seek(position:Long)=command{c,s->
        val duration=s.clock?.duration?:0L
        if(duration<=0||!s.supports(PlaybackState.ACTION_SEEK_TO))false else{c.transportControls.seekTo(position.coerceIn(0,duration));true}
    }
    private fun command(action:(MediaController,MediaSnapshot)->Boolean):Boolean{
        val c=controller?:return false
        return runCatching{action(c,_state.value)}.getOrDefault(false)
    }
}
