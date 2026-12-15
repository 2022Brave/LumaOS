package com.lumaos.launcher
import android.content.Context
import android.media.AudioAttributes
import android.media.AudioFocusRequest
import android.media.AudioManager
import android.os.Handler
import android.os.Looper
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import java.util.Locale

class NativeVoice(context:Context){
    private val main=Handler(Looper.getMainLooper())
    private val audio=context.getSystemService(AudioManager::class.java)
    private val attrs=AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_ASSISTANCE_NAVIGATION_GUIDANCE).setContentType(AudioAttributes.CONTENT_TYPE_SPEECH).build()
    private val focus=AudioFocusRequest.Builder(AudioManager.AUDIOFOCUS_GAIN_TRANSIENT_MAY_DUCK).setAudioAttributes(attrs).setOnAudioFocusChangeListener{change->if(change==AudioManager.AUDIOFOCUS_LOSS||change==AudioManager.AUDIOFOCUS_LOSS_TRANSIENT)main.post{stop()}}.build()
    private var engine:TextToSpeech?=null
    private var closed=false
    private var ready=false
    private var serial=0L
    private var active:String?=null
    init{
        engine=TextToSpeech(context.applicationContext){status->
            main.post{
                if(!closed && status==TextToSpeech.SUCCESS){
                    val t=engine
                    if(t!=null){
                        val language=t.setLanguage(Locale.ENGLISH)
                        ready=language>=TextToSpeech.LANG_AVAILABLE
                        t.setAudioAttributes(attrs)
                        t.setOnUtteranceProgressListener(object:UtteranceProgressListener(){
                            override fun onStart(utteranceId:String?){}
                            override fun onDone(utteranceId:String?){finish(utteranceId)}
                            @Deprecated("Legacy TTS callback") override fun onError(utteranceId:String?){finish(utteranceId)}
                            override fun onError(utteranceId:String?,errorCode:Int){finish(utteranceId)}
                        })
                    }
                }
            }
        }
    }
    private fun finish(id:String?){main.post{if(id!=null&&active==id){active=null;audio?.abandonAudioFocusRequest(focus)}}}
    fun available()=ready&&!closed
    fun speak(text:String){
        if(!available())return
        stop()
        if(audio?.requestAudioFocus(focus)!=AudioManager.AUDIOFOCUS_REQUEST_GRANTED)return
        val id="luma-${++serial}"
        active=id
        if(engine?.speak(text,TextToSpeech.QUEUE_FLUSH,null,id)!=TextToSpeech.SUCCESS)stop()
        main.postDelayed({if(active==id)stop()},15000)
    }
    fun stop(){active=null;engine?.stop();audio?.abandonAudioFocusRequest(focus)}
    fun close(){closed=true;ready=false;stop();engine?.shutdown();engine=null}
}
