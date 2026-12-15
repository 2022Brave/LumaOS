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
    override fun onCleared(){gps.stop();super.onCleared()}
}
