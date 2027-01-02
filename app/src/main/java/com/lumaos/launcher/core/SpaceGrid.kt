package com.lumaos.launcher.core

/** Independent Space layouts in integer quarter-screen cells. No overlap or invalid persisted data. */
internal enum class SpaceTile(val label:String) {
    PRIMARY("Space content"), SPEED("Speed"), MEDIA("Music"), VEHICLE("Vehicle"), TRIP("Trip"), CLOCK("Clock"), WEATHER("Weather")
}
internal data class SpaceTileRect(val tile:SpaceTile,val x:Int,val y:Int,val w:Int,val h:Int){
    fun valid()=x in 0..2&&y in 0..2&&w in 2..4&&h in 2..4&&x+w<=4&&y+h<=4
    fun overlaps(other:SpaceTileRect)=x<other.x+other.w&&other.x<x+w&&y<other.y+other.h&&other.y<y+h
}
internal fun validSpaceGrid(rects:List<SpaceTileRect>)=rects.size in 1..4&&rects.map{it.tile}.distinct().size==rects.size&&
    rects.all{it.valid()}&&rects.indices.all{i->rects.indices.none{j->i!=j&&rects[i].overlaps(rects[j])}}
internal fun restoreSpaceGrid(raw:String?):List<SpaceTileRect>?{
    if(raw==null||raw.length>256)return null
    val rects=raw.split(';').map{part->
        val p=part.split(':')
        if(p.size!=5)return null
        val kind=SpaceTile.entries.firstOrNull{it.name==p[0]}?:return null
        SpaceTileRect(kind,p[1].toIntOrNull()?:return null,p[2].toIntOrNull()?:return null,
            p[3].toIntOrNull()?:return null,p[4].toIntOrNull()?:return null)
    }
    return rects.takeIf(::validSpaceGrid)
}
internal fun encodeSpaceGrid(rects:List<SpaceTileRect>)=if(validSpaceGrid(rects))
    rects.joinToString(";"){"${it.tile.name}:${it.x}:${it.y}:${it.w}:${it.h}"} else null

internal fun changeSpaceTile(rects:List<SpaceTileRect>,candidate:SpaceTileRect):List<SpaceTileRect>{
    if(rects.none{it.tile==candidate.tile})return rects
    val next=rects.map{if(it.tile==candidate.tile)candidate else it}
    return if(validSpaceGrid(next))next else rects
}
internal fun addSpaceTile(rects:List<SpaceTileRect>,tile:SpaceTile):List<SpaceTileRect>{
    if(rects.any{it.tile==tile})return rects
    for(y in 0..2)for(x in 0..2){
        val next=rects+SpaceTileRect(tile,x,y,2,2)
        if(validSpaceGrid(next))return next
    }
    return rects
}
internal fun defaultSpaceGrid(space:LumaSpace,portrait:Boolean):List<SpaceTileRect>{
    val first=if(space==LumaSpace.COCKPIT)SpaceTile.SPEED else SpaceTile.PRIMARY
    val second=if(space==LumaSpace.COCKPIT)SpaceTile.MEDIA else SpaceTile.CLOCK
    return if(portrait)listOf(SpaceTileRect(first,0,0,4,2),SpaceTileRect(second,0,2,4,2))
    else listOf(SpaceTileRect(first,0,0,2,4),SpaceTileRect(second,2,0,2,4))
}
/** Runtime fallback to the original Space for smaller windows or larger fonts. */
internal fun spaceGridFits(rects:List<SpaceTileRect>,width:Float,height:Float,fontScale:Float):Boolean=
    validSpaceGrid(rects)&&width.isFinite()&&height.isFinite()&&fontScale.isFinite()&&fontScale<=1.3f&&
        rects.all{width*it.w/4f>=(if(it.tile==SpaceTile.PRIMARY)240f else 152f)&&height*it.h/4f>=(if(it.tile==SpaceTile.PRIMARY)200f else 124f)}

/** A deliberate drop may exchange two slots; resize never displaces another tile.
 * Keep sizes independent and reject anything that overlaps a third tile or canvas edge. */
internal fun swapSpaceTiles(rects:List<SpaceTileRect>,first:SpaceTile,second:SpaceTile):List<SpaceTileRect>{
    if(first==second)return rects
    val a=rects.firstOrNull{it.tile==first}?:return rects
    val b=rects.firstOrNull{it.tile==second}?:return rects
    val next=rects.map{when(it.tile){
        first->a.copy(x=b.x,y=b.y)
        second->b.copy(x=a.x,y=a.y)
        else->it
    }}
    return if(validSpaceGrid(next))next else rects
}
internal fun dropSpaceTile(rects:List<SpaceTileRect>,candidate:SpaceTileRect):List<SpaceTileRect>{
    val original=rects.firstOrNull{it.tile==candidate.tile}?:return rects
    if(!candidate.valid()||original.w!=candidate.w||original.h!=candidate.h)return rects
    val moved=changeSpaceTile(rects,candidate)
    if(moved!=rects||candidate==original)return moved
    val target=rects.filter{it.tile!=candidate.tile&&candidate.overlaps(it)}.singleOrNull()?:return rects
    val cx=candidate.x+candidate.w/2f;val cy=candidate.y+candidate.h/2f
    if(cx<=target.x||cx>=target.x+target.w||cy<=target.y||cy>=target.y+target.h)return rects
    return swapSpaceTiles(rects,candidate.tile,target.tile)
}
