package com.lumaos.launcher

import android.app.Application
import android.net.Uri
import android.os.SystemClock
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.lumaos.launcher.core.*
import com.lumaos.launcher.data.*
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.*

enum class SearchSource{NONE,PHOTON,SAVED}
data class SearchState(val busy:Boolean=false,val results:List<Destination> = emptyList(),val error:String?=null,val resultQuery:String="",val resultCountry:String?=null,val source:SearchSource=SearchSource.NONE,val resultHint:String?=null,val corridorDistances:Map<Coordinates,PitCandidate> = emptyMap()){
    fun matches(query:String,country:String?)=resultQuery==query.trim()&&resultCountry==country
}
class LumaViewModel(app:Application):AndroidViewModel(app){
    val gps=Gps(app)
    private val tripStore=LocalTripStore(app)
    private val tripRecorder=LocalTripRecorder()
    private fun trustedMotionSpeed():Float?{
        if(!foreground||!gps.diagnostics.value.precisePermission)return null
        val now=SystemClock.elapsedRealtime()
        return gps.fixes.value?.takeIf{now-it.receivedAtMs in 0..3000L&&it.accuracyM.isFinite()&&it.accuracyM in 0f..15f}?.speedKmh?.takeIf{it.isFinite()&&it in 0f..220f}
    }
    private val roadMotion=TripRoadMotionMonitor(app,{trustedMotionSpeed()?.let{it<=1f}==true},{trustedMotionSpeed()?.let{it>=12f}==true})
    val tripMotionStatus=roadMotion.status
    fun calibrateTripMotion(){if(foreground&&!_localTrips.value.armed)roadMotion.calibrate()}
    fun disableTripMotion(){if(!_localTrips.value.armed)roadMotion.reset()}
    private val _localTrips=MutableStateFlow(LocalTripState(history=tripStore.entries()))
    val localTrips=_localTrips.asStateFlow()
    fun enableLocalTripTrace(enabled:Boolean){if(!_localTrips.value.armed)_localTrips.value=_localTrips.value.copy(traceEnabled=enabled&&foreground)}
    fun armLocalTrips(armed:Boolean){
        if(armed){if(foreground&&gps.diagnostics.value.precisePermission){if(roadMotion.status.value.phase==RoadMotionPhase.CALIBRATING)roadMotion.reset();_localTrips.value=_localTrips.value.copy(armed=true)}}
        else {saveLocalTrip(tripRecorder.finish());roadMotion.reset();_localTrips.value=_localTrips.value.copy(armed=false,recording=false,traceEnabled=false)}
    }
    fun clearLocalTrips(){if(!_localTrips.value.armed){tripStore.save(emptyList());_localTrips.value=LocalTripState()}}
    private fun saveLocalTrip(trip:LocalTrip?){
        if(trip==null)return
        val history=boundedLocalTrips(listOf(trip.copy(motion=roadMotion.finishTrip()))+_localTrips.value.history)
        tripStore.save(history);_localTrips.value=_localTrips.value.copy(history=history)
    }
    private val repo=PlaceRepository(app)
    private val recentsStore=RecentDestinationsStore(app)
    private val _recents=MutableStateFlow(recentsStore.load())
    val recents=_recents.asStateFlow()
    fun recordRecent(d:Destination){_recents.value=recentsStore.record(d)}
    fun clearRecents(){_recents.value=recentsStore.clear()}
    val places=repo.places.stateIn(viewModelScope,SharingStarted.WhileSubscribed(5000),emptyList())
    val externalNavigation=GuidanceBus.session
    val connected=GuidanceBus.connected
    private val _search=MutableStateFlow(SearchState())
    val search=_search.asStateFlow()
    private val _message=MutableStateFlow<String?>(null)
    val message=_message.asStateFlow()
    private var job:Job?=null
    private var lastQueryAt=-3000L
    private val photon=Photon()
    private val routing=Routing(OfflineAssets.get(app))
    data class NativeState(val route:DrivingRoute?=null,val progress:Progress?=null,val busy:Boolean=false,val error:String?=null,val lastConfirmed:ConfirmedJourneyEstimate?=null,val failedDestination:Destination?=null)
    private val _native=MutableStateFlow(NativeState())
    val native=_native.asStateFlow()
    private var tracker:RouteTracker?=null
    private var routeJob:Job?=null
    private var preparingPreview=false
    private var lastRouteRequest=-60000L
    private val rerouteGate=RerouteGate()
    private val journeyRecoveryGate=JourneyRecoveryGate()
    private var generation=0L
    private val recovery=JourneyRecovery(app)
    private val preferences=app.getSharedPreferences("luma_navigation",0)
    private var recoveryRecord=recovery.read()
    private val _resume=MutableStateFlow(recoveryRecord?.destination)
    val resumeDestination=_resume.asStateFlow()
    private val _voiceEnabled=MutableStateFlow(preferences.getBoolean("voice",true))
    val voiceEnabled=_voiceEnabled.asStateFlow()
    private val planner=VoicePlanner()
    private val voice=NativeVoice(app)
    private var foreground=false
    private var serviceRequested=false
    private var serviceActive=false
    private val gpsRecovery=GpsRecoverySchedule()
    private val _options=MutableStateFlow(RouteOptions(preferences.getBoolean("avoidTolls",false),preferences.getBoolean("avoidHighways",false)))
    val options=_options.asStateFlow()
    fun setOptions(value:RouteOptions){_options.value=value;preferences.edit().putBoolean("avoidTolls",value.avoidTolls).putBoolean("avoidHighways",value.avoidHighways).apply()}
    private var activeOptions=RouteOptions()
    data class Preview(val routes:List<DrivingRoute>,val options:RouteOptions,val origin:Coordinates,val created:Long,val pit:Boolean)
    private val _preview=MutableStateFlow<Preview?>(null)
    val preview=_preview.asStateFlow()
    data class PitState(val busy:Boolean=false,val candidates:List<PitCandidate> = emptyList(),val error:String?=null)
    private val _pit=MutableStateFlow(PitState())
    val pit=_pit.asStateFlow()
    private var pitJob:Job?=null
    private var lastPitRequest=-60000L
    private var pitAlongM=0.0
    private val _original=MutableStateFlow<Destination?>(null)
    val originalDestination=_original.asStateFlow()
    private val _preferred=MutableStateFlow<Provider?>(null)
    val preferredProvider=_preferred.asStateFlow()
    fun preferExternal(provider:Provider?){_preferred.value=provider;GuidanceBus.prefer(provider)}
    fun setForeground(value:Boolean){
        foreground=value
        if(!value)armLocalTrips(false)
        if(value)gps.start() else if(!serviceRequested&&!serviceActive){voice.stop();gps.stop()}
    }
    fun backgroundServiceReady(recreated:Boolean=false):Boolean{
        // A sticky service recreated with the process has no in-memory request flag.
        // Its persisted journey record is the authority; ordinary unsolicited starts
        // are still rejected.
        if(!legacyNavigationPermitted())return false
        if(!serviceRequested&&(!recreated||recoveryRecord==null))return false
        if(recreated)serviceRequested=true
        serviceActive=true;gps.start()
        return true
    }
    fun backgroundServiceFailed(){serviceRequested=false;serviceActive=false;if(!foreground)gps.stop();_message.value="Background navigation unavailable; keep LumaOS open."}
    fun backgroundServiceEnded(){serviceActive=false;serviceRequested=false;if(!foreground){gps.stop();voice.stop()}}
    private fun enableBackground(){
        if(serviceActive||serviceRequested||!foreground)return
        serviceRequested=NavigationService.start(getApplication())
        if(!serviceRequested)_message.value="Background navigation unavailable; keep LumaOS open."
    }
    private fun disableBackground(){serviceRequested=false;serviceActive=false;NavigationService.stop(getApplication());if(!foreground)gps.stop()}
    fun dismissPreview(){_preview.value=null}
    fun dismissPit(){pitJob?.cancel();_pit.value=PitState();pitAlongM=0.0}
    private fun pitProgress(state:NativeState):Progress?=state.progress?.takeIf{
        !state.busy&&!it.arrived&&!it.gpsLost&&!it.offRoute&&!it.matchAmbiguous&&it.remainingM!=null&&
            _original.value==null&&!externalNavigation.value.active&&gps.fixes.value?.usable(SystemClock.elapsedRealtime())==true
    }
    private fun refreshPit(state:NativeState){
        val current=_pit.value
        if(current.candidates.isEmpty())return
        val progress=pitProgress(state)
        if(progress==null){
            _pit.value=PitState(error="Reliable route guidance is required. Search again when guidance resumes.")
            return
        }
        val updated=PitSearch.advance(current.candidates,progress.alongM-pitAlongM)
        pitAlongM=progress.alongM
        _pit.value=current.copy(candidates=updated,error=if(updated.isEmpty())"These results are now behind you. Search again." else null)
    }
    fun searchPit(kind:PitKind){
        if(!legacyNavigationPermitted()){_pit.value=PitState(error="Use Google Places to search for a destination.");return}
        val state=_native.value;val route=state.route?:return
        val progress=pitProgress(state)
        if(progress==null){_pit.value=PitState(error="Reliable route guidance is required for pit stops.");return}
        val now=SystemClock.elapsedRealtime()
        if(pitJob?.isActive==true||now-lastPitRequest<1500)return
        lastPitRequest=now
        pitJob=viewModelScope.launch{
            _pit.value=PitState(busy=true)
            try{
                val candidates=photon.search(kind.query,PitSearch.anchor(route,progress.alongM),kind.tag)
                val ranked=withContext(Dispatchers.Default){PitSearch.rank(route,progress.alongM,candidates)}
                val latest=_native.value
                val current=pitProgress(latest)
                if(latest.route===route&&current!=null){
                    val updated=PitSearch.advance(ranked,current.alongM-progress.alongM)
                    pitAlongM=current.alongM
                    _pit.value=PitState(candidates=updated,error=if(updated.isEmpty())"No matching places ahead on the nearby route." else null)
                }else _pit.value=PitState(error="Route guidance changed. Search again.")
            }catch(e:CancellationException){throw e}catch(e:Exception){_pit.value=PitState(error="Pit-stop search unavailable. Original route retained.")}
        }
    }
    fun previewPit(d:Destination){
        refreshPit(_native.value)
        if(_native.value.route==null||pitProgress(_native.value)==null||_pit.value.candidates.none{it.destination==d}){
            dismissPit();_message.value="Pit-stop result expired. Search again.";return
        }
        dismissPit()
        prepare(d,true,activeOptions)
    }
    fun resumeAfterPit(){
        val d=_original.value?:return
        prepare(d,false,activeOptions)
    }
    fun exportPlaces(uri:Uri){change{
        withContext(Dispatchers.IO){
            val raw=repo.exportJson()
            val output=getApplication<Application>().contentResolver.openOutputStream(uri,"wt")?:error("No output")
            output.use{it.write(raw.toByteArray(Charsets.UTF_8))}
        }
        "Saved places exported. Backup contains precise locations."
    }}
    fun importPlaces(uri:Uri){change{
        val result=withContext(Dispatchers.IO){
            val input=getApplication<Application>().contentResolver.openInputStream(uri)?:error("No input")
            val raw=input.bufferedReader().use{reader->
                val buf=CharArray(8192);val out=StringBuilder()
                while(true){val n=reader.read(buf);if(n<0)break;require(out.length+n<=PlaceBackup.MAX_CHARS);out.append(buf,0,n)}
                out.toString()
            }
            repo.importJson(raw)
        }
        "Imported ${result.first}; skipped ${result.second} existing records."
    }}

    fun setVoiceEnabled(value:Boolean){_voiceEnabled.value=value;preferences.edit().putBoolean("voice",value).apply();if(!value)voice.stop()}
    fun discardRecovery(){
        if(journeyRecoveryGate.pending)clearNativeSession()
        recoveryRecord=null;_resume.value=null
        if(!recovery.clear())_message.value="Could not clear recovery record."
    }
    private fun rememberJourney(d:Destination,options:RouteOptions){
        recoveryRecord=RecoveryRecord(d,options);_resume.value=d
        if(!recovery.save(d,options))_message.value="Journey recovery could not be saved."
    }
    fun resumeRecoveredJourney(){
        val record=recoveryRecord?:return
        if(_native.value.route!=null||_native.value.busy)return
        prepare(record.destination,false,record.options?:_options.value)
    }
    /** Called only when Android recreates an already-running sticky navigation service.
     * The old geometry and GPS are never restored; a fresh route is rebuilt from a
     * current measured fix with bounded network retries. */
    fun resumeRecoveredJourneyInBackground(){
        if(!legacyNavigationPermitted())return
        if(recoveryRecord!=null&&_native.value.route==null)journeyRecoveryGate.request()
    }

    init{
        // External guidance owns the active journey as soon as its notification is
        // detected. Cancellation is independent of the one-second GPS tracking loop.
        viewModelScope.launch {
            externalNavigation.collect { if(it.active)pauseNativeForExternal() }
        }
        viewModelScope.launch{
            while(isActive){
                if(foreground||serviceActive)gps.refresh()
                val now=SystemClock.elapsedRealtime()
                val liveFix=gps.fixes.value
                roadMotion.tick(now)
                if(_localTrips.value.armed&&!gps.diagnostics.value.precisePermission)armLocalTrips(false)
                if(foreground&&_localTrips.value.armed){
                    val sample=liveFix?.takeIf{gps.diagnostics.value.precisePermission}?.let{fix->fix.speedKmh?.let{TripSpeedSample(fix.receivedAtMs,it,fix.accuracyM,fix.point.takeIf{_localTrips.value.traceEnabled})}}
                    saveLocalTrip(tripRecorder.observe(sample,now,System.currentTimeMillis()))
                    roadMotion.setRecording(tripRecorder.recording)
                    if(_localTrips.value.recording!=tripRecorder.recording)_localTrips.value=_localTrips.value.copy(recording=tripRecorder.recording)
                }
                maybeResumeRecoveredJourney(liveFix,now)
                _preview.value?.let{choice->
                    if(routePreviewExpired(choice.origin,choice.created,liveFix,now)){
                        _preview.value=null
                        _message.value="Route choices expired. Search for a fresh route."
                    }
                }
                if(externalNavigation.value.active)pauseNativeForExternal()
                val state=_native.value
                val route=state.route
                val current=tracker
                if(route!=null&&current!=null){
                    // Keep measuring the original journey while a replacement is
                    // fetched. A driver can rejoin that road before the answer arrives.
                    val progress=current.update(liveFix,now)
                    val rejoined=state.busy&&rerouteGate.confirmedRejoin(progress,liveFix,now)
                    if(rejoined){
                        generation++;routeJob?.cancel();routeJob=null
                        rerouteGate.finished(now,success=true)
                    }
                    val updated=state.copy(progress=progress,busy=state.busy&&!rejoined,
                        error=if(rejoined||(!state.busy&&confirmedRouteMatch(progress)))null else state.error,
                        lastConfirmed=rememberConfirmedJourneyEstimate(state.lastConfirmed,progress,state.busy&&!rejoined,liveFix,now,System.currentTimeMillis()))
                    _native.value=updated
                    refreshPit(updated)
                    if(progress.arrived&&_original.value==null&&_resume.value!=null)discardRecovery()
                    if(updated.busy||route.source.startsWith("Offline graph")||(!foreground&&!serviceActive)||!_voiceEnabled.value||externalNavigation.value.active||progress.gpsLost||progress.offRoute||(!progress.arrived&&progress.turnDistanceM==null))voice.stop()
                    else if(voice.available())planner.prompt(progress)?.let(voice::speak)
                    if(progress.arrived&&!updated.busy&&(serviceActive||serviceRequested)){
                        // Stop the service at arrival, but allow the short foreground announcement.
                        disableBackground()
                    }
                    if((foreground||serviceActive)&&!externalNavigation.value.active){
                        val action=rerouteGate.action(progress,liveFix,now,updated.busy,
                            preparingPreview||_preview.value!=null,routeJob?.isActive==true)
                        if(action!=RerouteAction.WAIT)
                            liveFix?.let{requestReroute(it,route.destination,preemptPreview=action==RerouteAction.PREEMPT_PREVIEW)}
                    }
                }
                if(_native.value.busy||_native.value.route==null||externalNavigation.value.active)voice.stop()
                val diagnostic=gps.diagnostics.value
                if(gpsRecovery.shouldRetry((foreground||serviceActive)&&state.progress?.arrived!=true,diagnostic.locationEnabled,diagnostic.precisePermission,gps.fixes.value?.usable(now)==true,now))gps.recover()
                delay(1000)
            }
        }
    }
    fun startNative(d:Destination){prepare(d,false)}
    fun retryFailedRoute(){_native.value.failedDestination?.let{prepare(it,false)}}
    private fun maybeResumeRecoveredJourney(fix:Fix?,now:Long){
        if(!legacyNavigationPermitted())return
        val record=recoveryRecord
        if(preparingPreview||_preview.value!=null||routeJob?.isActive==true)return
        if(!journeyRecoveryGate.shouldAttempt(record!=null,_native.value.route!=null,serviceActive,
                externalNavigation.value.active,fix,now))return
        val measured=fix?:return
        val saved=record?:return
        val options=saved.options?:_options.value
        val token=++generation
        lastRouteRequest=now
        journeyRecoveryGate.started()
        _native.value=NativeState(busy=true,error="Restoring journey from current GPS…")
        routeJob=viewModelScope.launch{
            try{
                val route=routing.route(measured.point,saved.destination,options)
                if(token!=generation)return@launch
                val currentNow=SystemClock.elapsedRealtime()
                val current=gps.fixes.value?.takeIf{it.usable(currentNow)&&it.receivedAtMs>=measured.receivedAtMs}
                if(current==null||externalNavigation.value.active||!serviceActive){
                    _native.value=NativeState(error="Journey saved. Waiting for reliable GPS to resume.")
                    journeyRecoveryGate.finished(currentNow,false)
                    return@launch
                }
                val replacement=acquireReplacement(route,measured,now,token)
                if(token!=generation)return@launch
                if(replacement==null||!serviceActive||externalNavigation.value.active){
                    _native.value=NativeState(error="Journey saved. Updated position does not match returned route; retrying.")
                    journeyRecoveryGate.finished(SystemClock.elapsedRealtime(),false)
                    return@launch
                }
                activeOptions=options
                planner.reset();voice.stop();rerouteGate.reset()
                tracker=replacement.tracker
                val progress=replacement.progress
                _native.value=NativeState(route=route,progress=progress,lastConfirmed=rememberConfirmedJourneyEstimate(null,progress,false,replacement.fix,replacement.confirmedAt,System.currentTimeMillis()))
                journeyRecoveryGate.finished(replacement.confirmedAt,true)
            }catch(e:CancellationException){throw e}catch(e:Exception){
                if(token==generation){
                    val failedAt=SystemClock.elapsedRealtime()
                    _native.value=NativeState(error="Journey saved. Route service unavailable; retrying later.")
                    journeyRecoveryGate.finished(failedAt,false)
                }
            }
        }
    }
    private fun prepare(d:Destination,pit:Boolean,optionsOverride:RouteOptions?=null){
        if(!legacyNavigationPermitted()){_message.value="Start guidance through Google Navigation. Legacy routing is disabled.";return}
        if(externalNavigation.value.active){_message.value="Stop external navigation before starting a native route.";return}
        val fix=gps.fixes.value?.takeIf{it.usable(SystemClock.elapsedRealtime())}
        if(fix==null){_message.value="A reliable GPS fix is required to start navigation.";return}
        // A manual destination takes ownership even during a recovery retry.
        if(journeyRecoveryGate.pending){
            clearNativeSession()
            lastRouteRequest=-60000L
        }
        if(routeJob?.isActive==true)return
        if(SystemClock.elapsedRealtime()-lastRouteRequest<3000){_message.value="Please retry in a moment.";return}
        val token=++generation
        lastRouteRequest=SystemClock.elapsedRealtime()
        val previous=_native.value
        val requestedAt=SystemClock.elapsedRealtime()
        _preview.value=null
        val opts=optionsOverride?:_options.value
        preparingPreview=true
        // A destination or pit-stop preview is not a replacement for the current journey.
        // Continue tracking and speaking while the network request runs.
        if(previous.route==null){_native.value=previous.copy(busy=true,error=null,failedDestination=null);voice.stop()}
        else _message.value="Finding route choices. Current guidance continues."
        routeJob=viewModelScope.launch{
            try{
                val result=routing.routes(fix.point,d,opts)
                if(token==generation){
                    if(previous.route==null)_native.value=_native.value.copy(busy=false)
                    if(!externalNavigation.value.active)_preview.value=Preview(result,opts,fix.point,requestedAt,pit)
                }
            }catch(e:CancellationException){throw e}catch(e:Exception){
                if(token==generation){
                    if(previous.route==null)_native.value=_native.value.copy(busy=false,error="Route choices unavailable. Check connection.",failedDestination=d)
                    else _message.value="Route choices unavailable. Existing journey retained."
                }
            }finally{if(token==generation)preparingPreview=false}
        }
    }
    fun chooseRoute(index:Int){
        if(!legacyNavigationPermitted()){dismissPreview();return}
        val preview=_preview.value?:return
        val selected=preview.routes.getOrNull(index)?:return
        if(externalNavigation.value.active){_message.value="Stop external navigation first.";return}
        if(!foreground){_message.value="Open LumaOS to start the selected route.";return}
        val fix=gps.fixes.value?.takeIf{it.usable(SystemClock.elapsedRealtime())}
        if(fix==null||routePreviewExpired(preview.origin,preview.created,fix,SystemClock.elapsedRealtime())){
            _preview.value=null;_message.value="Location changed or route expired. Search for a fresh route.";return
        }
        if(preview.pit){
            val old=_native.value.route?:return
            if(_original.value!=null)return
            _original.value=old.destination
        }else{_original.value=null}
        activeOptions=preview.options
        generation++
        planner.reset();voice.stop();rerouteGate.reset()
        tracker=RouteTracker(selected,initialForwardM=distance(fix.point,preview.origin)+fix.accuracyM+30.0)
        rememberJourney(_original.value?:selected.destination,activeOptions)
        val now=SystemClock.elapsedRealtime()
        val progress=tracker?.update(fix,now)
        _native.value=NativeState(route=selected,progress=progress,lastConfirmed=rememberConfirmedJourneyEstimate(null,progress,false,fix,now,System.currentTimeMillis()))
        _preview.value=null;dismissPit()
        enableBackground()
        EventLog.record("ROUTE","started pit=${preview.pit} lenM=${selected.lengthM.toInt()}")
    }
    /** Allow two distinct GPS fixes to confirm a late replacement after prolonged
     * movement. Meanwhile the original tracker remains authoritative, and the normal
     * rejoin/cancel generation guard can cancel this request. */
    private suspend fun acquireReplacement(route:DrivingRoute,origin:Fix,requestedAt:Long,token:Long):ReplacementRoute?{
        val start=SystemClock.elapsedRealtime()
        val tracker=trackerForReroute(route,origin,requestedAt,gps.fixes.value,start)
        do {
            if(token!=generation||externalNavigation.value.active||(!foreground&&!serviceActive))return null
            val now=SystemClock.elapsedRealtime()
            val latest=gps.fixes.value
            if(freshRerouteFix(origin,latest,now)==null)return null
            confirmReplacement(tracker,origin,latest,now)?.let{return it}
            if(now-start>=4000L)return null
            delay(500L)
        }while(true)
    }
    private fun requestReroute(origin:Fix,d:Destination,preemptPreview:Boolean){
        if(!legacyNavigationPermitted())return
        val token=++generation
        if(preemptPreview){
            // Invalidate speculative results before cancellation. They must not
            // reopen a stale chooser or block the current journey's wrong-turn recovery.
            routeJob?.cancel()
            preparingPreview=false
            _preview.value=null
            _message.value="Route changed. Current journey takes priority; search again afterwards."
        }
        val requestedAt=SystemClock.elapsedRealtime()
        lastRouteRequest=requestedAt
        rerouteGate.started()
        dismissPit()
        val previous=_native.value
        _native.value=previous.copy(busy=true,error=null,failedDestination=null)
        voice.stop()
        planner.reset()
        EventLog.record("ROUTE","reroute_requested preempt=$preemptPreview")
        routeJob=viewModelScope.launch{
            try{
                val route=routing.route(origin.point,d,activeOptions)
                if(token!=generation)return@launch
                val now=SystemClock.elapsedRealtime()
                val fresh=freshRerouteFix(origin,gps.fixes.value,now)
                val latest=_native.value
                val oldProgress=tracker?.update(fresh,now)?:latest.progress
                val rejoined=oldProgress?.let{rerouteGate.confirmedRejoin(it,fresh,now)}==true
                if(externalNavigation.value.active||fresh==null||rejoined){
                    // Never replace current geometry with an obsolete answer after
                    // a confirmed rejoin, GPS loss, or an external session takeover.
                    _native.value=latest.copy(busy=false,progress=oldProgress,error=null)
                    if(fresh==null)rerouteGate.obsolete(now) else rerouteGate.finished(now,success=true)
                    EventLog.record("ROUTE","reroute_skipped rejoined=$rejoined ext=${externalNavigation.value.active}")
                    return@launch
                }
                val replacement=acquireReplacement(route,origin,requestedAt,token)
                if(token!=generation)return@launch
                if(replacement==null){
                    // A slow response may start behind the vehicle or target a parallel road.
                    // Retain existing geometry and its last confirmed estimate; no stale turn is spoken.
                    val retryNow=SystemClock.elapsedRealtime()
                    val latestFix=freshRerouteFix(origin,gps.fixes.value,retryNow)
                    val moved=latestFix?.let{distance(origin.point,it.point)>80}==true
                    if(moved||latestFix==null)rerouteGate.obsolete(retryNow) else rerouteGate.finished(retryNow,success=false)
                    _native.value=_native.value.copy(busy=false,
                        error="Returned route no longer matches current position. Retrying.")
                    EventLog.record("ROUTE","reroute_rejected_unmatched moved=$moved")
                    return@launch
                }
                tracker=replacement.tracker
                val progress=replacement.progress
                _native.value=NativeState(route=route,progress=progress,lastConfirmed=rememberConfirmedJourneyEstimate(null,progress,false,replacement.fix,replacement.confirmedAt,System.currentTimeMillis()))
                rerouteGate.finished(replacement.confirmedAt,success=true)
                EventLog.record("ROUTE","reroute_applied lenM=${route.lengthM.toInt()}")
            }catch(e:CancellationException){throw e}catch(e:Exception){
                if(token==generation){
                    val latest=_native.value
                    val now=SystemClock.elapsedRealtime()
                    val fresh=freshRerouteFix(origin,gps.fixes.value,now)
                    val progress=tracker?.update(fresh,now)?:latest.progress
                    val rejoined=progress?.let{rerouteGate.confirmedRejoin(it,fresh,now)}==true
                    if(fresh==null)rerouteGate.obsolete(now) else rerouteGate.finished(now,success=rejoined)
                    EventLog.record("ROUTE","reroute_failed rejoined=$rejoined")
                    _native.value=latest.copy(busy=false,progress=progress,error=if(progress?.let(::confirmedRouteMatch)==true)null else "Reroute unavailable. Waiting to retry.")
                }
            }
        }
    }
    private fun clearNativeSession(){
        generation++;preparingPreview=false;routeJob?.cancel();routeJob=null
        rerouteGate.reset();journeyRecoveryGate.cancel();tracker=null;voice.stop();planner.reset()
        dismissPreview();dismissPit();_original.value=null;_native.value=NativeState();disableBackground()
    }
    /** Preserve the stored original destination/options, not the old route or GPS.
     * Resuming after another navigator ends requires a fresh route choice. */
    fun pauseNativeForExternal(){
        val state=_native.value
        if(!journeyRecoveryGate.pending&&state.route==null&&!state.busy&&state.error==null&&!preparingPreview&&_preview.value==null)return
        val resumable=recoveryRecord!=null
        clearNativeSession()
        if(resumable)_message.value="Native journey paused. Resume it after external navigation ends."
    }
    fun stopNative(){clearNativeSession();discardRecovery()}

    init { viewModelScope.launch { try{withContext(Dispatchers.IO){repo.migrateLegacy()}}catch(e:Exception){if(e is CancellationException)throw e;_message.value="Saved places migration failed; original records retained."} } }
    private var requestedSearch=""
    private var requestedCountry:String?=null
    private var searchGeneration=0L
    fun cancelSearch(){searchGeneration++;job?.cancel();requestedSearch="";requestedCountry=null;_search.value=_search.value.copy(busy=false)}
    fun search(query:String,automatic:Boolean=false,country:String?=null){
        if(!legacyNavigationPermitted()){cancelSearch();_search.value=SearchState(resultQuery=query.trim(),resultCountry=country);return}
        val normalized=query.trim()
        if(normalized==requestedSearch&&country==requestedCountry&&(job?.isActive==true||automatic&&_search.value.matches(normalized,country)))return
        job?.cancel()
        val generation=++searchGeneration
        requestedSearch=normalized;requestedCountry=country
        if(normalized.length<3){_search.value=SearchState(error=if(automatic)null else "Enter at least three characters.");return}
        // Keep old results visible but non-actionable until the new query completes.
        _search.value=_search.value.copy(busy=true,error=null)
        job=viewModelScope.launch{
            if(automatic)delay(750)
            val pause=(1500-(SystemClock.elapsedRealtime()-lastQueryAt)).coerceAtLeast(0L)
            if(pause>0)delay(pause)
            val now=SystemClock.elapsedRealtime()
            lastQueryAt=now
            val bias=gps.fixes.value?.takeIf{it.usable(now)}?.point
            val savedFallback={localSearchResults(normalized,places.value.map{it.destination()},bias)}
            try{
                val online=photon.search(normalized,bias,country=country)
                if(generation==searchGeneration){
                    val local=if(online.isEmpty())savedFallback() else emptyList()
                    _search.value=SearchState(results=if(local.isNotEmpty())local else online,
                        error=if(local.isNotEmpty())"No online result · showing saved places" else null,
                        resultQuery=normalized,resultCountry=country,
                        source=if(local.isNotEmpty())SearchSource.SAVED else SearchSource.PHOTON)
                }
            }catch(e:CancellationException){throw e}
            catch(e:Exception){
                if(generation==searchGeneration){
                    val local=savedFallback()
                    _search.value=SearchState(results=local,
                        error=if(local.isNotEmpty())"Online search unavailable · showing saved places" else "Search unavailable. Check connection and try again.",
                        resultQuery=normalized,resultCountry=country,
                        source=if(local.isNotEmpty())SearchSource.SAVED else SearchSource.NONE)
                }
            }
        }
    }
    fun searchPoi(poi:QuickPoi,country:String?=null){
        if(!legacyNavigationPermitted()){cancelSearch();_search.value=SearchState(resultQuery=poi.label,resultCountry=country);return}
        job?.cancel()
        val generation=++searchGeneration
        requestedSearch=poi.label;requestedCountry=country
        _search.value=_search.value.copy(busy=true,error=null)
        job=viewModelScope.launch{
            val pause=(1500-(SystemClock.elapsedRealtime()-lastQueryAt)).coerceAtLeast(0L)
            if(pause>0)delay(pause)
            val now=SystemClock.elapsedRealtime()
            lastQueryAt=now
            val nativeState=_native.value
            val activeRoute=nativeState.route
            val activeProgress=nativeState.progress?.takeIf{!nativeState.busy&&!it.arrived&&confirmedRouteMatch(it)}
            val routeBiased=activeRoute!=null&&activeProgress!=null
            val bias=if(routeBiased)PitSearch.anchor(activeRoute!!,activeProgress!!.alongM) else gps.fixes.value?.takeIf{it.usable(now)}?.point
            val hint=if(routeBiased)"Biased ahead along active route" else null
            try{
                val online=photon.search(poi.query,bias,osmTag=poi.osmTag,country=country)
                if(generation==searchGeneration){
                    val ranked=if(routeBiased&&online.isNotEmpty()){
                        withContext(Dispatchers.Default){PitSearch.rank(activeRoute!!,activeProgress!!.alongM,online)}
                    }else emptyList()
                    val rankedPoints=ranked.associateBy{it.destination.point}
                    val ordered=if(ranked.isNotEmpty()){
                        ranked.map{it.destination}+online.filter{it.point !in rankedPoints}
                    }else online
                    _search.value=SearchState(
                        results=ordered,
                        error=if(ordered.isEmpty())"No nearby ${poi.label.lowercase()} results found." else null,
                        resultQuery=poi.label,
                        resultCountry=country,
                        source=if(ordered.isNotEmpty())SearchSource.PHOTON else SearchSource.NONE,
                        resultHint=if(ordered.isNotEmpty())hint else null,
                        corridorDistances=rankedPoints
                    )
                }
            }catch(e:CancellationException){throw e}
            catch(e:Exception){
                if(generation==searchGeneration){
                    _search.value=SearchState(error="Nearby search unavailable. Check connection and try again.",resultQuery=poi.label,resultCountry=country,source=SearchSource.NONE)
                }
            }
        }
    }
    fun save(d:Destination,name:String,category:String){change{if(repo.save(d,name,category))"Place saved" else "This exact location is already saved."}}
    fun rename(p:SavedPlace,name:String,category:String){change{repo.rename(p,name,category);"Place updated"}}
    fun pin(p:SavedPlace){change{repo.pin(p);"Updated favourite"}}
    fun delete(p:SavedPlace){change{repo.remove(p);"Place removed"}}
    fun clearMessage(){_message.value=null}
    private fun change(action:suspend()->String){viewModelScope.launch{try{_message.value=action()}catch(e:CancellationException){throw e}catch(e:Exception){_message.value="Could not save change. Try again."}}}
    override fun onCleared(){armLocalTrips(false);gps.stop();voice.close();super.onCleared()}
}
