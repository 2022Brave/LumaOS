package com.lumaos.launcher

import android.content.Context
import android.media.AudioAttributes
import android.media.AudioFocusRequest
import android.media.AudioManager
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import com.lumaos.launcher.core.openVoiceEligible

/**
 * Field guidance only. Main-thread ownership; asynchronous TTS callbacks are
 * posted back and checked against an ephemeral utterance token.
 * Never queue old directions, request permanent focus or change audio routing.
 */
internal class FieldNavigationVoice(context:Context){
    private val handler=Handler(Looper.getMainLooper())
    private val audio=context.getSystemService(Context.AUDIO_SERVICE) as? AudioManager
    private val attributes=AudioAttributes.Builder()
        .setUsage(AudioAttributes.USAGE_ASSISTANCE_NAVIGATION_GUIDANCE)
        .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH).build()
    private var engine:TextToSpeech?=null
    private var closed=false
    private var muted=false
    private var serial=0L
    private var activeId:String?=null
    private var startDeadline=0L
    private var focus:AudioFocusRequest?=null
    private var watchdog:Runnable?=null
    var ready=false
        private set
    var interrupted=false
        private set

    private val listener=object:UtteranceProgressListener(){
        override fun onStart(utteranceId:String?){handler.post{
            if(utteranceId!=null&&activeId==utteranceId){
                if(SystemClock.elapsedRealtime()>startDeadline)interrupt(utteranceId)
                else armTimeout(utteranceId,15_000L)
            }
        }}
        override fun onDone(utteranceId:String?){handler.post{
            if(utteranceId!=null&&activeId==utteranceId)release()
        }}
        override fun onError(utteranceId:String?){handler.post{interrupt(utteranceId)}}
        override fun onStop(utteranceId:String?,interrupted:Boolean){handler.post{interrupt(utteranceId)}}
    }

    init{
        engine=runCatching{
            TextToSpeech(context.applicationContext){status->
                handler.post{
                    if(!closed&&status==TextToSpeech.SUCCESS){
                        val tts=engine
                        ready=audio!=null&&tts!=null&&runCatching{
                            tts.setAudioAttributes(attributes)==TextToSpeech.SUCCESS&&
                                tts.setOnUtteranceProgressListener(listener)==TextToSpeech.SUCCESS
                        }.getOrDefault(false)
                    }
                }
            }
        }.getOrNull()
    }

    fun setMuted(value:Boolean){
        muted=value
        if(value)stop()
    }

    fun speak(text:String,deadlineMs:Long){
        if(closed||!openVoiceEligible(ready,muted,text,SystemClock.elapsedRealtime(),deadlineMs))return
        val tts=engine?:return
        val manager=audio?:return
        // Do not build a backlog of obsolete manoeuvres. Acquire transient focus
        // for this one actual provider phrase, and skip if the OS denies focus.
        stop()
        val id="luma-guidance-${++serial}"
        val request=runCatching{
            AudioFocusRequest.Builder(AudioManager.AUDIOFOCUS_GAIN_TRANSIENT_MAY_DUCK)
                .setAudioAttributes(attributes).setAcceptsDelayedFocusGain(false).setWillPauseWhenDucked(true)
                .setOnAudioFocusChangeListener({change->
                    if(change==AudioManager.AUDIOFOCUS_LOSS||change==AudioManager.AUDIOFOCUS_LOSS_TRANSIENT||
                        change==AudioManager.AUDIOFOCUS_LOSS_TRANSIENT_CAN_DUCK)interrupt(id)
                },handler).build()
        }.getOrNull()
        if(request==null||runCatching{manager.requestAudioFocus(request)}.getOrDefault(AudioManager.AUDIOFOCUS_REQUEST_FAILED)!=AudioManager.AUDIOFOCUS_REQUEST_GRANTED){
            interrupted=true
            return
        }
        focus=request;activeId=id
        if(!openVoiceEligible(ready,muted,text,SystemClock.elapsedRealtime(),deadlineMs)){
            release();return
        }
        interrupted=false
        // No delayed synthesis after the accepted GPS fix expires.
        val started=SystemClock.elapsedRealtime()
        startDeadline=minOf(deadlineMs,started+2_500L)
        armTimeout(id,(startDeadline-started).coerceAtLeast(1L))
        if(runCatching{tts.speak(text,TextToSpeech.QUEUE_FLUSH,Bundle(),id)}.getOrDefault(TextToSpeech.ERROR)!=TextToSpeech.SUCCESS)
            interrupt(id)
    }

    private fun armTimeout(id:String,delayMs:Long){
        watchdog?.let{handler.removeCallbacks(it)}
        watchdog=Runnable{interrupt(id)}.also{handler.postDelayed(it,delayMs)}
    }
    private fun interrupt(id:String?){
        if(id==null||id!=activeId)return
        interrupted=true
        stop()
    }
    private fun release(stopEngine:Boolean=false){
        // Retire the token first; a stale engine or focus callback cannot stop a newer prompt.
        val active=activeId!=null
        activeId=null;startDeadline=0L
        watchdog?.let{handler.removeCallbacks(it)};watchdog=null
        if(active&&stopEngine)runCatching{engine?.stop()}
        val request=focus;focus=null
        if(request!=null)runCatching{audio?.abandonAudioFocusRequest(request)}
    }
    fun stop(){release(stopEngine=true)}
    fun close(){
        if(closed)return
        closed=true;ready=false
        stop()
        runCatching{engine?.shutdown()};engine=null
        handler.removeCallbacksAndMessages(null)
    }
}
