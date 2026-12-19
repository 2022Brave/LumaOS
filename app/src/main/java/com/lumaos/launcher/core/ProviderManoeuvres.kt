package com.lumaos.launcher.core

/** Provider-supplied manoeuvre semantics, independent of text/road names and GPS matching. */
data class ProviderManoeuvre(val instruction:String,val glyph:ManoeuvreGlyph)

private fun modifierGlyph(modifier:String):ManoeuvreGlyph=when(modifier){
    "slight left"->ManoeuvreGlyph.SLIGHT_LEFT
    "left"->ManoeuvreGlyph.LEFT
    "sharp left"->ManoeuvreGlyph.SHARP_LEFT
    "slight right"->ManoeuvreGlyph.SLIGHT_RIGHT
    "right"->ManoeuvreGlyph.RIGHT
    "sharp right"->ManoeuvreGlyph.SHARP_RIGHT
    "straight"->ManoeuvreGlyph.STRAIGHT
    "uturn"->ManoeuvreGlyph.UTURN
    else->ManoeuvreGlyph.UNKNOWN
}
private fun turnText(glyph:ManoeuvreGlyph,modifier:String):String=when(glyph){
    ManoeuvreGlyph.STRAIGHT->"Continue straight"
    ManoeuvreGlyph.UTURN->"Make a U-turn"
    ManoeuvreGlyph.UNKNOWN->"Follow the route"
    else->"Turn $modifier"
}

/** OSRM StepManeuver: type and modifier are authoritative; exit is optional.
 * https://project-osrm.org/docs/v5.24.0/api/#stepmaneuver-object */
fun osrmManoeuvre(type:String,modifier:String,exit:Int?,roadName:String?):ProviderManoeuvre{
    val direction=modifierGlyph(modifier)
    val side=when(direction){
        ManoeuvreGlyph.SLIGHT_LEFT,ManoeuvreGlyph.LEFT,ManoeuvreGlyph.SHARP_LEFT->" left"
        ManoeuvreGlyph.SLIGHT_RIGHT,ManoeuvreGlyph.RIGHT,ManoeuvreGlyph.SHARP_RIGHT->" right"
        else->""
    }
    val road=roadText(roadName)
    fun onto(text:String)=road?.let{"$text onto $it"}?:text
    fun on(text:String)=road?.let{"$text on $it"}?:text
    return when(type){
        "depart"->ProviderManoeuvre(on("Start driving"),ManoeuvreGlyph.UNKNOWN)
        "arrive"->ProviderManoeuvre("Arrive at destination",ManoeuvreGlyph.ARRIVAL)
        "roundabout","rotary"->ProviderManoeuvre(
            if(exit!=null&&exit>0)onto("At the roundabout, take exit $exit") else "Enter the roundabout",
            ManoeuvreGlyph.ROUNDABOUT)
        "exit roundabout","exit rotary"->ProviderManoeuvre(onto("Exit the roundabout"),ManoeuvreGlyph.ROUNDABOUT)
        "roundabout turn"->ProviderManoeuvre(onto("At the roundabout, "+turnText(direction,modifier).replaceFirstChar{it.lowercase()}),direction)
        // These are not intersections; a modifier can simply describe the road bending.
        "new name","notification"->ProviderManoeuvre(on("Continue"),ManoeuvreGlyph.UNKNOWN)
        "continue"->ProviderManoeuvre(on(turnText(direction,modifier)),direction)
        "merge"->ProviderManoeuvre(onto("Merge$side"),direction)
        "fork"->ProviderManoeuvre(on(if(side.isNotEmpty())"Keep$side at the fork" else "Follow the route at the fork"),if(side.isNotEmpty())direction else ManoeuvreGlyph.UNKNOWN)
        "on ramp","off ramp","ramp"->ProviderManoeuvre(onto("Take the ramp$side"),direction)
        // OSRM specifies that future unknown *types* should be handled as turns
        // when a recognized modifier is supplied. Missing type/unknown modifier is not a turn.
        ""->ProviderManoeuvre("Follow the route",ManoeuvreGlyph.UNKNOWN)
        else->ProviderManoeuvre(onto(turnText(direction,modifier)),direction)
    }
}

/** Valhalla documented maneuver type codes. Retain its actual narrative (including
 * road signs/exit instructions); use a non-invented type-based fallback if absent.
 * https://valhalla.github.io/valhalla/api/route/api-reference/ */
fun valhallaManoeuvre(type:Int?,instruction:String):ProviderManoeuvre{
    val glyph=when(type){
        4,5,6->ManoeuvreGlyph.ARRIVAL
        8,17,22->ManoeuvreGlyph.STRAIGHT
        9,18,20,23,37->ManoeuvreGlyph.SLIGHT_RIGHT
        10->ManoeuvreGlyph.RIGHT
        11->ManoeuvreGlyph.SHARP_RIGHT
        12,13->ManoeuvreGlyph.UTURN
        14->ManoeuvreGlyph.SHARP_LEFT
        15->ManoeuvreGlyph.LEFT
        16,19,21,24,38->ManoeuvreGlyph.SLIGHT_LEFT
        26,27->ManoeuvreGlyph.ROUNDABOUT
        null->manoeuvreGlyph(instruction)
        else->ManoeuvreGlyph.UNKNOWN
    }
    val fallback=when(type){
        1,2,3->"Start driving"
        4,5,6->"Arrive at destination"
        7->"Continue along the road"
        8->"Continue straight"
        9->"Turn slightly right"
        10->"Turn right"
        11->"Turn sharp right"
        12,13->"Make a U-turn"
        14->"Turn sharp left"
        15->"Turn left"
        16->"Turn slightly left"
        17->"Take the ramp straight ahead"
        18->"Take the ramp right"
        19->"Take the ramp left"
        20->"Take the exit right"
        21->"Take the exit left"
        22->"Continue straight"
        23->"Keep right"
        24->"Keep left"
        25->"Merge"
        26->"Enter the roundabout"
        27->"Exit the roundabout"
        37->"Merge right"
        38->"Merge left"
        else->"Follow the route"
    }
    return ProviderManoeuvre(instruction.trim().ifBlank{fallback},glyph)
}

/** Suppress the glyph when guidance is not confirmed by the current fix. The
 * legacy text fallback is used only if no structured value was stored. */
fun progressManoeuvre(progress:Progress):ManoeuvreGlyph{
    if(progress.gpsLost||progress.offRoute||progress.matchAmbiguous||progress.turnDistanceM==null)return ManoeuvreGlyph.UNKNOWN
    if(progress.arrived)return ManoeuvreGlyph.ARRIVAL
    return progress.nextManoeuvre?:manoeuvreGlyph(progress.nextInstruction)
}
