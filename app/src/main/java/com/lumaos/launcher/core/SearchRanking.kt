package com.lumaos.launcher.core

import java.text.Normalizer
import java.util.Locale

fun validSearchCountry(code:String)=code.matches(Regex("[A-Z]{2}"))&&code in Locale.getISOCountries()
/** Only user-selected ISO regions can hard-filter a search. AUTO never uses device locale. */
fun explicitSearchCountry(selection:String):String?=selection.uppercase(Locale.ROOT).takeIf(::validSearchCountry)
private fun searchWords(value:String):Set<String> =
    Normalizer.normalize(value,Normalizer.Form.NFD).replace(Regex("\\p{M}+"),"")
        .lowercase(Locale.ROOT).split(Regex("[^\\p{L}\\p{N}]+")).filter{it.length>=2}.toSet()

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

/** Prefer actual query/area matches over nearby but irrelevant places. Never invent a result. */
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
    val ranked=results.sortedWith(compareByDescending<Destination>(::score).thenByDescending{it.address.length})
    // A place can appear as both a node and an area. Only collapse near-identical
    // names within a small radius; preserve distinct entrances, branches and roads.
    val unique=mutableListOf<Destination>()
    for(d in ranked){
        val name=searchWords(d.name)
        val duplicate=unique.any{other->
            other.point==d.point||(name.isNotEmpty()&&name==searchWords(other.name)&&distance(other.point,d.point)<=60.0)
        }
        if(!duplicate)unique.add(d)
        if(unique.size>=15)break
    }
    return unique
}
