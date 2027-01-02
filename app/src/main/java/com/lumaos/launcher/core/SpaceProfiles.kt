package com.lumaos.launcher.core

/** The complete user-editable cockpit, independent of route, playback and vehicle state. */
internal data class SpaceWorkspace(
    val order:List<LumaSpace>,
    val layouts:Map<LumaSpace,SpaceLayoutPreference>,
    val grids:Map<LumaSpace,List<SpaceTileRect>>,
    val selected:LumaSpace
)
internal data class NamedSpaceProfile(val name:String,val workspace:SpaceWorkspace)
internal const val SPACE_PROFILE_SLOTS=3
internal fun spaceGridMapKey(profile:String)=profile+"_grids_v2"
internal fun spaceProfileKey(profile:String,slot:Int)=profile+"_profile_"+slot+"_v1"

internal enum class SpacePreset(val label:String){
    MAP_FIRST("Map first"), BALANCED("Map + music"), HIGHWAY("Highway"), CITY("City"),
    HILL("Hill"), INSTRUMENTS("Instruments"), PARKED_MEDIA("Parked music");

    fun workspace():SpaceWorkspace{
        val nav=LumaSpace.NAVIGATION
        val cockpit=LumaSpace.COCKPIT
        val music=LumaSpace.MUSIC
        val road=LumaSpace.ROAD
        val vehicle=LumaSpace.VEHICLE
        val finance=LumaSpace.FINANCE
        fun split(companion:SpaceCompanion,percent:Int=66)=SpaceLayoutPreference(companion,primaryPercent=percent)
        val (order,layouts,selected)=when(this){
            MAP_FIRST->Triple(defaultSpaceOrder,emptyMap<LumaSpace,SpaceLayoutPreference>(),nav)
            BALANCED->Triple(listOf(nav,music,cockpit,road,vehicle,finance),mapOf(nav to split(SpaceCompanion.MEDIA,60)),nav)
            HIGHWAY->Triple(listOf(nav,cockpit,music,road,vehicle,finance),mapOf(nav to split(SpaceCompanion.SPEED,72)),nav)
            CITY->Triple(listOf(nav,road,cockpit,music,vehicle,finance),mapOf(cockpit to split(SpaceCompanion.CLOCK)),nav)
            HILL->Triple(listOf(nav,vehicle,road,cockpit,music,finance),mapOf(vehicle to split(SpaceCompanion.SPEED)),nav)
            INSTRUMENTS->Triple(listOf(cockpit,nav,vehicle,road,music,finance),mapOf(cockpit to split(SpaceCompanion.CLOCK)),cockpit)
            PARKED_MEDIA->Triple(listOf(music,nav,cockpit,road,vehicle,finance),emptyMap<LumaSpace,SpaceLayoutPreference>(),music)
        }
        return SpaceWorkspace(order,layouts,emptyMap(),selected)
    }
}

/** Empty is a deliberate reset; null identifies absent/corrupt data and allows legacy migration. */
internal fun encodeSpaceGridMap(grids:Map<LumaSpace,List<SpaceTileRect>>):String =
    LumaSpace.entries.filter{it!=LumaSpace.NAVIGATION}.mapNotNull{space->
        grids[space]?.let(::encodeSpaceGrid)?.let{space.name+"~"+it}
    }.joinToString("|")

internal fun restoreSpaceGridMap(raw:String?):Map<LumaSpace,List<SpaceTileRect>>?{
    if(raw==null||raw.length>2048)return null
    if(raw.isEmpty())return emptyMap()
    val result=mutableMapOf<LumaSpace,List<SpaceTileRect>>()
    for(entry in raw.split('|')){
        val parts=entry.split('~',limit=2)
        if(parts.size!=2)return null
        val space=LumaSpace.entries.firstOrNull{it.name==parts[0]&&it!=LumaSpace.NAVIGATION}?:return null
        if(space in result)return null
        result[space]=restoreSpaceGrid(parts[1])?:return null
    }
    return result
}

internal fun validSpaceProfileName(raw:String):String?=
    raw.trim().takeIf{it.isNotEmpty()&&it.length<=24&&it.none{ch->ch.isISOControl()||ch=='\u2028'||ch=='\u2029'}}

internal fun encodeNamedSpaceProfile(profile:NamedSpaceProfile):String{
    val w=profile.workspace
    return listOf("1",profile.name,w.selected.name,w.order.joinToString(","){it.name},
        encodeSpaceLayouts(w.layouts),encodeSpaceGridMap(w.grids)).joinToString("\n")
}

internal fun restoreNamedSpaceProfile(raw:String?):NamedSpaceProfile?{
    if(raw==null||raw.length>4096)return null
    val parts=raw.split('\n',limit=6)
    if(parts.size!=6||parts[0]!="1")return null
    val name=validSpaceProfileName(parts[1])?:return null
    val order=restoreSpaceOrder(parts[3])
    if(order.joinToString(","){it.name}!=parts[3])return null
    val selected=order.firstOrNull{it.name==parts[2]}?:return null
    val layouts=restoreSpaceLayouts(parts[4])
    if(encodeSpaceLayouts(layouts)!=parts[4])return null
    val grids=restoreSpaceGridMap(parts[5])?:return null
    return NamedSpaceProfile(name,SpaceWorkspace(order,layouts,grids,selected))
}
