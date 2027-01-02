package com.lumaos.launcher.core

/** Stable preference identities; labels may evolve without invalidating saved layouts. */
enum class LumaSpace(val label:String) {
    NAVIGATION("Navigation"), COCKPIT("Cockpit"), ROAD("Road Intelligence"),
    VEHICLE("Vehicle"), MUSIC("Music"), FINANCE("Trip Finance")
}

val defaultSpaceOrder:List<LumaSpace> = LumaSpace.entries.toList()

/** Navigation is always reachable, including with an old/corrupt or empty preference. */
fun restoreSpaceOrder(raw:String?):List<LumaSpace> {
    if(raw==null)return defaultSpaceOrder
    val valid=raw.split(',').mapNotNull { token->LumaSpace.entries.firstOrNull{it.name==token} }.distinct()
    return if(LumaSpace.NAVIGATION in valid)valid else listOf(LumaSpace.NAVIGATION)+valid
}

fun setSpaceEnabled(order:List<LumaSpace>,space:LumaSpace,enabled:Boolean):List<LumaSpace>{
    val safe=restoreSpaceOrder(order.joinToString(","){it.name})
    return if(enabled) (safe+space).distinct() else if(space==LumaSpace.NAVIGATION) safe else safe-space
}

fun moveSpace(order:List<LumaSpace>,space:LumaSpace,step:Int):List<LumaSpace>{
    val safe=restoreSpaceOrder(order.joinToString(","){it.name})
    val from=safe.indexOf(space)
    val to=from+step.coerceIn(-1,1)
    if(from<0||to !in safe.indices||from==to)return safe
    return safe.toMutableList().apply{add(to,removeAt(from))}
}

fun selectedSpace(order:List<LumaSpace>,saved:String?):LumaSpace =
    order.firstOrNull{it.name==saved}?:LumaSpace.NAVIGATION

/** Positive direction means the next page. Thresholds use dp, not arbitrary pixels. */
fun spaceSwipeStep(displacementDp:Float,velocityDpPerSecond:Float):Int{
    if(!displacementDp.isFinite()||!velocityDpPerSecond.isFinite())return 0
    val direction = when {
        kotlin.math.abs(displacementDp)>=48f -> displacementDp
        kotlin.math.abs(displacementDp)>=12f && kotlin.math.abs(velocityDpPerSecond)>=650f &&
            displacementDp*velocityDpPerSecond>0f -> velocityDpPerSecond
        else -> return 0
    }
    return if(direction<0f)1 else -1
}

fun spaceTarget(index:Int,step:Int,count:Int):Int =
    if(count<=0)0 else (index.coerceIn(0,count-1)+step.coerceIn(-1,1)).coerceIn(0,count-1)

/** Paint-only selector progress. Direct drags are bounded to one page; the pager
 * remains authoritative for committed selection. No animation when motion is restricted. */
fun spaceSelectorPosition(page:Int,pagerOffset:Float,dragDp:Float,count:Int,motion:Boolean):Float{
    if(count<=1)return 0f
    val index=page.coerceIn(0,count-1).toFloat()
    if(!motion)return index
    val delta=if(dragDp.isFinite()&&dragDp!=0f)(-dragDp/48f).coerceIn(-1f,1f)
        else if(pagerOffset.isFinite())pagerOffset.coerceIn(-1f,1f) else 0f
    return (index+delta).coerceIn(0f,(count-1).toFloat())
}

/** One stable primary pane, plus an optional companion. */
enum class SpaceCompanion(val label:String){ NONE("Full space"), SPEED("Speed"), MEDIA("Music"), VEHICLE("Vehicle"), TRIP("Trip"), CLOCK("Clock"), WEATHER("Weather") }
enum class SpaceBalance(val label:String){ PRIMARY("Larger primary"), EVEN("Balanced") }
enum class SpacePlacement { PRIMARY_FIRST, COMPANION_FIRST }
data class SpaceLayoutPreference(val companion:SpaceCompanion=SpaceCompanion.NONE,val balance:SpaceBalance=SpaceBalance.PRIMARY,
    val primaryPercent:Int?=null,val placement:SpacePlacement=SpacePlacement.PRIMARY_FIRST) // Optional persisted custom ratio; old three-token layouts remain valid.
fun requestedSpacePrimaryPercent(layout:SpaceLayoutPreference):Int =
    layout.primaryPercent?.coerceIn(50,75)?:if(layout.balance==SpaceBalance.PRIMARY)66 else 50
enum class SpaceSplitAxis { HORIZONTAL, VERTICAL }
data class SpaceSplit(val axis:SpaceSplitAxis,val primaryFraction:Float)
fun availableSpaceCompanions(space:LumaSpace)=SpaceCompanion.entries.filterNot{
    when(space){
        LumaSpace.COCKPIT->it==SpaceCompanion.SPEED||it==SpaceCompanion.MEDIA
        LumaSpace.VEHICLE->it==SpaceCompanion.VEHICLE
        LumaSpace.MUSIC->it==SpaceCompanion.MEDIA
        LumaSpace.FINANCE,LumaSpace.ROAD->it==SpaceCompanion.TRIP
        LumaSpace.NAVIGATION->false
    }
}
fun normalizeSpaceLayout(space:LumaSpace,layout:SpaceLayoutPreference):SpaceLayoutPreference =
    if(layout.companion in availableSpaceCompanions(space)&&layout.companion!=SpaceCompanion.NONE)
        layout.copy(primaryPercent=layout.primaryPercent?.coerceIn(50,75)) else SpaceLayoutPreference()

fun restoreSpaceLayouts(raw:String?):Map<LumaSpace,SpaceLayoutPreference>{
    if(raw==null||raw.length>1024)return emptyMap()
    return raw.split(';').mapNotNull{entry->
        val parts=entry.split(':')
        if(parts.size !in 3..5)return@mapNotNull null
        val space=LumaSpace.entries.firstOrNull{it.name==parts[0]}?:return@mapNotNull null
        val companion=SpaceCompanion.entries.firstOrNull{it.name==parts[1]}?:return@mapNotNull null
        val balance=SpaceBalance.entries.firstOrNull{it.name==parts[2]}?:return@mapNotNull null
        val ratio=if(parts.size>=4&&!(parts.size==5&&parts[3]=="AUTO")){
            parts[3].toIntOrNull()?.takeIf{it in 50..75}?:return@mapNotNull null
        }else null
        val placement=if(parts.size==5)SpacePlacement.entries.firstOrNull{it.name==parts[4]}?:return@mapNotNull null
            else SpacePlacement.PRIMARY_FIRST
        space to normalizeSpaceLayout(space,SpaceLayoutPreference(companion,balance,ratio,placement))
    }.toMap().filterValues{it.companion!=SpaceCompanion.NONE}
}
fun encodeSpaceLayouts(layouts:Map<LumaSpace,SpaceLayoutPreference>):String =
    LumaSpace.entries.mapNotNull{space->
        val value=normalizeSpaceLayout(space,layouts[space]?:SpaceLayoutPreference())
        if(value.companion==SpaceCompanion.NONE)null else "${space.name}:${value.companion.name}:${value.balance.name}"+
            (if(value.placement==SpacePlacement.COMPANION_FIRST)":"+(value.primaryPercent?.toString()?:"AUTO")+":"+value.placement.name
                else value.primaryPercent?.let{":$it"}?:"")
    }.joinToString(";")

/** Keep sufficient room for both panes; active guidance and large fonts take precedence. */
fun resolveSpaceSplit(space:LumaSpace,preference:SpaceLayoutPreference,w:Float,h:Float,fontScale:Float,forceFull:Boolean):SpaceSplit?{
    if(forceFull||!w.isFinite()||!h.isFinite()||!fontScale.isFinite()||fontScale>1.3f||
        normalizeSpaceLayout(space,preference).companion==SpaceCompanion.NONE)return null
    val map=space==LumaSpace.NAVIGATION
    // A 1280x800 head unit may report ~711dp at 288dpi. Actual pane minima below
    // still take precedence over this conservative wide-screen breakpoint.
    val horizontal=w>=680f&&h>=240f&&w>=h
    val vertical=!horizontal&&w>=340f&&h>=620f
    if(!horizontal&&!vertical)return null
    val axis=if(horizontal)SpaceSplitAxis.HORIZONTAL else SpaceSplitAxis.VERTICAL
    val span=(if(horizontal)w else h)-12f
    val minimumPrimary=if(map){if(horizontal)430f else 380f}else 300f
    val minimumCompanion=if(horizontal)224f else 180f
    if(span<minimumPrimary+minimumCompanion)return null
    val fraction=requestedSpacePrimaryPercent(preference)/100f
    val primary=(span*fraction).coerceIn(minimumPrimary,span-minimumCompanion)
    return SpaceSplit(axis,primary/span)
}
fun spaceSurfaceSwipeAllowed(order:List<LumaSpace>,index:Int,layouts:Map<LumaSpace,SpaceLayoutPreference>,motion:Boolean,blocked:Boolean):Boolean{
    if(blocked||!motion||index !in order.indices)return false
    val space=order[index]
    return space in setOf(LumaSpace.ROAD,LumaSpace.VEHICLE,LumaSpace.FINANCE)&&
        layouts[space]?.companion!=SpaceCompanion.MEDIA&&
        order.getOrNull(index-1)!=LumaSpace.NAVIGATION&&order.getOrNull(index+1)!=LumaSpace.NAVIGATION
}

/** Absolute insertion into a draft only. No wrap and no missing/duplicate identities. */
fun moveSpaceTo(order:List<LumaSpace>,space:LumaSpace,target:LumaSpace):List<LumaSpace>{
    val safe=restoreSpaceOrder(order.joinToString(","){it.name})
    val from=safe.indexOf(space);val to=safe.indexOf(target)
    if(from<0||to<0||from==to)return safe
    return safe.toMutableList().apply{add(to,removeAt(from))}
}

/** Drag coordinates and visible row centers share the measured editor viewport.
 * Disabled/offscreen rows are never inferred; arrows cover the remainder. */
fun spaceDropTarget(order:List<LumaSpace>,visibleCenters:Map<LumaSpace,Float>,pointerCenter:Float,original:LumaSpace):LumaSpace{
    if(!pointerCenter.isFinite()||original !in order)return original
    return order.filter{visibleCenters[it]?.isFinite()==true}
        .minWithOrNull(compareBy<LumaSpace>{kotlin.math.abs(visibleCenters.getValue(it)-pointerCenter)}
            .thenBy{if(it==original)0 else 1})?:original
}

/** No animated traversal through the native map, even on a multi-page request. */
fun spacePageAnimationAllowed(order:List<LumaSpace>,from:Int,to:Int,motion:Boolean):Boolean=
    motion&&from in order.indices&&to in order.indices&&from!=to&&
        (minOf(from,to)..maxOf(from,to)).none{order[it]==LumaSpace.NAVIGATION}
