package com.lumaos.launcher.core

/** Keep one real, usable measurement per provider. A lower-quality recent update must
 * not replace a good active position merely because its timestamp is newer. */
class FixArbitration{
    private val samples=mutableMapOf<String,Fix>()
    private var selectedProvider:String?=null
    fun offer(provider:String,fix:Fix,now:Long){
        if(!fix.usable(now))return
        if(samples[provider]?.receivedAtMs?.let{it>=fix.receivedAtMs}==true)return
        samples[provider]=fix
    }
    fun remove(provider:String){samples.remove(provider)}
    fun clear(){samples.clear();selectedProvider=null}
    fun best(now:Long):Fix?=bestSample(now)?.second
    fun bestSample(now:Long):Pair<String,Fix>?{
        samples.entries.removeAll{!it.value.usable(now)}
        val newest=samples.values.maxOfOrNull{it.receivedAtMs}?:run{selectedProvider=null;return null}
        val candidates=samples.entries.filter{newest-it.value.receivedAtMs<=3000L}
        // Prefer a precise recent measurement, with a small continuity bias only when
        // competing providers are similarly good. No stale or imprecise fallback.
        fun score(f:Fix)=f.accuracyM+(newest-f.receivedAtMs)/1000.0*2.0
        val best=candidates.minWithOrNull(compareBy<Map.Entry<String,Fix>>{score(it.value)}.thenByDescending{it.value.receivedAtMs})?:return null
        val current=candidates.firstOrNull{it.key==selectedProvider}
        val chosen=if(current!=null&&newest-current.value.receivedAtMs<=1500&&score(current.value)<=score(best.value)+2.0)current else best
        selectedProvider=chosen.key
        return chosen.key to chosen.value
    }
}
