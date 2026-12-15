package com.lumaos.launcher

import android.app.Application
import android.os.SystemClock
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.lumaos.launcher.core.*
import com.lumaos.launcher.data.*
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.*

data class SearchState(val busy:Boolean=false,val results:List<Destination> = emptyList(),val error:String?=null)
class LumaViewModel(app:Application):AndroidViewModel(app){
    val gps=Gps(app)
    private val repo=PlaceRepository(app)
    val places=repo.places.stateIn(viewModelScope,SharingStarted.WhileSubscribed(5000),emptyList())
    val guidance=GuidanceBus.guidance
    val connected=GuidanceBus.connected
    private val _search=MutableStateFlow(SearchState())
    val search=_search.asStateFlow()
    private val _message=MutableStateFlow<String?>(null)
    val message=_message.asStateFlow()
    private var job:Job?=null
    private var lastQueryAt=-3000L
    private val photon=Photon()
    private val routing=Routing()
    data class NativeState(val route:DrivingRoute?=null,val progress:Progress?=null,val busy:Boolean=false,val error:String?=null)
    private val _native=MutableStateFlow(NativeState())
    val native=_native.asStateFlow()
    private var tracker:RouteTracker?=null
    private var routeJob:Job?=null
    private var lastRouteRequest=-60000L
    private var generation=0L
    private val recovery=JourneyRecovery(app)
    private val preferences=app.getSharedPreferences("luma_navigation",0)
    private val _resume=MutableStateFlow(recovery.read())
    val resumeDestination=_resume.asStateFlow()
    private val _voiceEnabled=MutableStateFlow(preferences.getBoolean("voice",true))
    val voiceEnabled=_voiceEnabled.asStateFlow()
    private val planner=VoicePlanner()
    private val voice=NativeVoice(app)
    private var foreground=false
    fun setForeground(value:Boolean){foreground=value;if(!value)voice.stop()}
    fun setVoiceEnabled(value:Boolean){_voiceEnabled.value=value;preferences.edit().putBoolean("voice",value).apply();if(!value)voice.stop()}
    fun discardRecovery(){_resume.value=null;if(!recovery.clear())_message.value="Could not clear recovery record."}
    private fun rememberJourney(d:Destination){_resume.value=d;if(!recovery.save(d))_message.value="Journey recovery could not be saved."}

    init{
        viewModelScope.launch{
            while(isActive){
                val state=_native.value
                val route=state.route
                val current=tracker
                if(route!=null&&current!=null&&!state.busy){
                    val progress=current.update(gps.fixes.value,SystemClock.elapsedRealtime())
                    _native.value=state.copy(progress=progress)
                    if(progress.arrived && _resume.value!=null)discardRecovery()
                    if(!foreground||!_voiceEnabled.value||guidance.value!=null||progress.gpsLost||progress.offRoute)voice.stop()
                    else if(voice.available())planner.prompt(progress)?.let(voice::speak)
                    if(progress.offRoute&&!progress.arrived&&SystemClock.elapsedRealtime()-lastRouteRequest>=45000L){
                        gps.fixes.value?.takeIf{it.usable(SystemClock.elapsedRealtime())}?.let{requestRoute(it.point,route.destination,true)}
                    }
                }
                if(state.busy || state.route==null || guidance.value!=null)voice.stop()
                delay(1000)
            }
        }
    }
    fun startNative(d:Destination){
        if(guidance.value!=null){_message.value="Stop external navigation before starting a native route.";return}
        val fix=gps.fixes.value?.takeIf{it.usable(SystemClock.elapsedRealtime())}
        if(fix==null){_message.value="A reliable GPS fix is required to start navigation.";return}
        if(routeJob?.isActive==true)return
        if(SystemClock.elapsedRealtime()-lastRouteRequest<3000){_message.value="Please retry in a moment.";return}
        requestRoute(fix.point,d,false)
    }
    private fun requestRoute(from:Coordinates,d:Destination,reroute:Boolean){
        val token=++generation
        lastRouteRequest=SystemClock.elapsedRealtime()
        val previous=_native.value
        _native.value=if(reroute)previous.copy(busy=true,error=null) else NativeState(busy=true)
        voice.stop()
        planner.reset()
        if(!reroute)tracker=null
        routeJob=viewModelScope.launch{
            try{
                val route=routing.route(from,d)
                if(token!=generation)return@launch
                tracker=RouteTracker(route)
                rememberJourney(route.destination)
                _native.value=NativeState(route=route,progress=tracker?.update(gps.fixes.value,SystemClock.elapsedRealtime()))
            }catch(e:CancellationException){throw e}catch(e:Exception){
                if(token==generation)_native.value=if(reroute)previous.copy(busy=false,error="Reroute unavailable. Waiting to retry.") else NativeState(error="Route unavailable. Check connection or select another provider.")
            }
        }
    }
    fun stopNative(){generation++;routeJob?.cancel();tracker=null;voice.stop();planner.reset();discardRecovery();_native.value=NativeState()}

    init { viewModelScope.launch { try{withContext(Dispatchers.IO){repo.migrateLegacy()}}catch(e:Exception){if(e is CancellationException)throw e;_message.value="Saved places migration failed; original records retained."} } }
    fun search(query:String){
        if(query.trim().length<3){_search.value=SearchState(error="Enter at least three characters.");return}
        if(job?.isActive==true)return
        val now=SystemClock.elapsedRealtime()
        if(now-lastQueryAt<1500)return
        lastQueryAt=now
        val bias=gps.fixes.value?.takeIf{it.usable(now)}?.point
        job=viewModelScope.launch{
            _search.value=SearchState(busy=true)
            try{_search.value=SearchState(results=photon.search(query,bias))}
            catch(e:CancellationException){throw e}
            catch(e:Exception){_search.value=SearchState(error="Search unavailable. Check connection and try again. Saved places still work offline.")}
        }
    }
    fun save(d:Destination,name:String,category:String){change{if(repo.save(d,name,category))"Place saved" else "This exact location is already saved."}}
    fun rename(p:SavedPlace,name:String,category:String){change{repo.rename(p,name,category);"Place updated"}}
    fun pin(p:SavedPlace){change{repo.pin(p);"Updated favourite"}}
    fun delete(p:SavedPlace){change{repo.remove(p);"Place removed"}}
    fun clearMessage(){_message.value=null}
    private fun change(action:suspend()->String){viewModelScope.launch{try{_message.value=action()}catch(e:CancellationException){throw e}catch(e:Exception){_message.value="Could not save change. Try again."}}}
    override fun onCleared(){gps.stop();voice.close();super.onCleared()}
}
