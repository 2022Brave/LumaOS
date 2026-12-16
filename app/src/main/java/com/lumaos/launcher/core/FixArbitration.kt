package com.lumaos.launcher.core

/** Keep one real, usable measurement per provider. A lower-quality recent update must
 * not replace a good active position merely because its timestamp is newer. */
class FixArbitration{
    private val samples=mutableMapOf<String,Fix>()
    fun offer(provider:String,fix:Fix,now:Long){
        if(!fix.usable(now))return
        if(samples[provider]?.receivedAtMs?.let{it>=fix.receivedAtMs}==true)return
        samples[provider]=fix
    }
    fun remove(provider:String){samples.remove(provider)}
    fun clear(){samples.clear()}
    fun best(now:Long):Fix?{
        samples.entries.removeAll{!it.value.usable(now)}
        val newest=samples.values.maxOfOrNull{it.receivedAtMs}?:return null
        // A measurement more than 3 seconds behind the newest is not preferred.
        return samples.values.filter{newest-it.receivedAtMs<=3000L}
            .minWithOrNull(compareBy<Fix>{it.accuracyM}.thenByDescending{it.receivedAtMs})
    }
}
