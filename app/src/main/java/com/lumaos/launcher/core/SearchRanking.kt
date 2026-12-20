package com.lumaos.launcher.core

import java.text.Normalizer
import java.util.Locale

fun validSearchCountry(code:String)=code.matches(Regex("[A-Z]{2}"))&&code in Locale.getISOCountries()
private fun searchWords(value:String):Set<String> =
    Normalizer.normalize(value,Normalizer.Form.NFD).replace(Regex("\\p{M}+"),"")
        .lowercase(Locale.ROOT).split(Regex("[^\\p{L}\\p{N}]+")).filter{it.length>=2}.toSet()

/** Prefer actual query/area matches over nearby but irrelevant places. Never invent a result. */
/** Device-local fallback. Every query term must occur in a saved name or address;
 * it never fabricates destinations or silently broadens a failed online search. */
fun localSearchResults(query:String,results:List<Destination>,bias:Coordinates?):List<Destination>{
    val terms=searchWords(query)
    if(terms.isEmpty())return emptyList()
    val matched=results.filter{destination->
        val words=searchWords(destination.name)+searchWords(destination.address)
        terms.all{term->words.any{word->word.startsWith(term)||term.startsWith(word)}}
    }
    return rankSearchResults(query,matched.distinctBy{it.point},bias)
}

fun rankSearchResults(query:String,results:List<Destination>,bias:Coordinates?):List<Destination>{
    val terms=searchWords(query)
    if(terms.isEmpty())return results
    fun score(d:Destination):Double{
        val name=searchWords(d.name);val address=searchWords(d.address)
        val matched=terms.count{it in name||it in address}
        val exact=terms.count{it in name}
        val local=bias?.let{1.0/(1.0+distance(it,d.point)/50000.0)}?:0.0
        return matched*10.0+exact*3.0+local
    }
    return results.sortedByDescending(::score).take(15)
}
