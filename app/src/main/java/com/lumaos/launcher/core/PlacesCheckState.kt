package com.lumaos.launcher.core

/** Only explicit, completed service responses validate access. No destination, key or account data is held here. */
enum class PlacesCheckPhase(val message:String){
    IDLE("Not tested in this session."),
    SEARCHING("Choose a place in Google autocomplete."),
    DETAILS("Checking Place Details with Google."),
    VERIFIED("Google autocomplete and Place Details responded successfully."),
    CANCELLED("Search cancelled. No service validation recorded."),
    SEARCH_FAILED("Google autocomplete could not complete. Check the connection, billing and API restrictions."),
    DETAILS_FAILED("Google Place Details did not return a valid place. Check Places API (New), billing and restrictions."),
    TIMED_OUT("Place Details did not respond in time. Retry when connected."),
    LOCAL_BLOCKED("This APK has no usable Google key or Google Play services."),
    INIT_FAILED("The Google Places SDK could not start on this device.")
}

data class PlacesCheckState(val attempt:Long=0L,val phase:PlacesCheckPhase=PlacesCheckPhase.IDLE){
    val busy:Boolean get()=phase==PlacesCheckPhase.SEARCHING||phase==PlacesCheckPhase.DETAILS
    fun begin():PlacesCheckState=if(busy)this else PlacesCheckState(attempt+1,PlacesCheckPhase.SEARCHING)
    fun selected(id:Long):PlacesCheckState=
        if(attempt==id&&phase==PlacesCheckPhase.SEARCHING)copy(phase=PlacesCheckPhase.DETAILS)else this
    fun finish(id:Long,expected:PlacesCheckPhase,result:PlacesCheckPhase):PlacesCheckState{
        if(attempt!=id||phase!=expected||!busy||result in listOf(PlacesCheckPhase.IDLE,PlacesCheckPhase.SEARCHING,PlacesCheckPhase.DETAILS))return this
        // Selection alone does not prove Place Details access.
        if(result==PlacesCheckPhase.VERIFIED&&expected!=PlacesCheckPhase.DETAILS)return this
        return copy(phase=result)
    }
}
