package com.lumaos.launcher.data

import android.content.Context
import com.lumaos.launcher.BuildConfig
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.sync.Mutex

/** Process-scoped shared state and single-flight operations; Android owns the actual download. */
class OtaController private constructor(context:Context){
    val updater=OtaUpdater(context.applicationContext)
    private val gate=Mutex()
    private val mutableState=MutableStateFlow(OtaState())
    val state=mutableState.asStateFlow()
    private val mutableBusy=MutableStateFlow(false)
    val busy=mutableBusy.asStateFlow()
    suspend fun perform(showBusy:Boolean=true,action:suspend OtaUpdater.()->OtaState){
        // Manual commands wait for a brief progress poll; polls never queue behind verification.
        if(showBusy)gate.lock() else if(!gate.tryLock())return
        if(showBusy)mutableBusy.value=true
        try{mutableState.value=updater.action()}
        catch(e:CancellationException){throw e}
        catch(e:IllegalStateException){
            mutableState.value=OtaState(
                "error",
                e.message?.takeIf{it.isNotBlank()}?:"Update unavailable or security validation failed. No APK installed.",
                version=mutableState.value.version,
                releaseNotes=mutableState.value.releaseNotes
            )
        }
        catch(e:Exception){mutableState.value=OtaState("error","Update unavailable or security validation failed. No APK installed.",version=mutableState.value.version,releaseNotes=mutableState.value.releaseNotes)}
        finally{mutableBusy.value=false;gate.unlock()}
    }
    suspend fun checkAndDownload()=perform{
        val result=check()
        if(!BuildConfig.DEBUG&&result.phase=="available")download() else result
    }
    companion object{
        @Volatile private var instance:OtaController?=null
        fun get(context:Context):OtaController=instance?:synchronized(this){
            instance?:OtaController(context.applicationContext).also{instance=it}
        }
    }
}
