package com.lumaos.launcher.core

import org.junit.Assert.*
import org.junit.Test

class ProviderManoeuvreTest {
    @Test fun osrmRampForkAndEndOfRoadUseStructuredDirection(){
        val ramp=osrmManoeuvre("off ramp","slight left",null,"NH 709B")
        assertEquals(ManoeuvreGlyph.SLIGHT_LEFT,ramp.glyph)
        assertEquals("Take the ramp left onto NH 709B",ramp.instruction)
        val fork=osrmManoeuvre("fork","right",null,"Left Bank Road")
        assertEquals(ManoeuvreGlyph.RIGHT,fork.glyph)
        assertTrue(fork.instruction.startsWith("Keep right"))
        val end=osrmManoeuvre("end of road","sharp right",null,null)
        assertEquals(ManoeuvreGlyph.SHARP_RIGHT,end.glyph)
        assertEquals("Turn sharp right",end.instruction)
    }
    @Test fun osrmDoesNotInventRoundaboutExit(){
        val a=osrmManoeuvre("roundabout","right",null,"Road")
        assertEquals("Enter the roundabout",a.instruction)
        assertEquals(ManoeuvreGlyph.ROUNDABOUT,a.glyph)
        val b=osrmManoeuvre("roundabout","right",3,"Road")
        assertEquals("At the roundabout, take exit 3 onto Road",b.instruction)
        assertEquals(ManoeuvreGlyph.LEFT,osrmManoeuvre("roundabout turn","left",null,null).glyph)
        assertEquals("Exit the roundabout",osrmManoeuvre("exit rotary","right",null,null).instruction)
    }
    @Test fun osrmNonTurnAndUnknownDirectionsRemainHonest(){
        for(type in listOf("new name","notification")){
            assertEquals(ManoeuvreGlyph.UNKNOWN,osrmManoeuvre(type,"left",null,"Right Road").glyph)
        }
        assertEquals(ManoeuvreGlyph.UNKNOWN,osrmManoeuvre("turn","",null,"Left Road").glyph)
        assertEquals(ManoeuvreGlyph.UNKNOWN,osrmManoeuvre("","right",null,null).glyph)
        assertEquals(ManoeuvreGlyph.RIGHT,osrmManoeuvre("future turn","right",null,null).glyph)
        assertEquals("Make a U-turn",osrmManoeuvre("turn","uturn",null,null).instruction)
        assertEquals(ManoeuvreGlyph.ARRIVAL,osrmManoeuvre("arrive","left",null,null).glyph)
    }
    @Test fun valhallaKeepsRealTextAndUsesDocumentedTypes(){
        val a=valhallaManoeuvre(19,"Take the ramp toward City Centre")
        assertEquals("Take the ramp toward City Centre",a.instruction)
        assertEquals(ManoeuvreGlyph.SLIGHT_LEFT,a.glyph)
        assertEquals(ManoeuvreGlyph.SHARP_RIGHT,valhallaManoeuvre(11,"").glyph)
        assertEquals("Turn sharp right",valhallaManoeuvre(11,"").instruction)
        assertEquals(ManoeuvreGlyph.UTURN,valhallaManoeuvre(13,"").glyph)
        assertEquals(ManoeuvreGlyph.ROUNDABOUT,valhallaManoeuvre(27,"").glyph)
        assertEquals(ManoeuvreGlyph.UNKNOWN,valhallaManoeuvre(999,"Keep left").glyph)
        assertEquals(ManoeuvreGlyph.LEFT,valhallaManoeuvre(null,"Turn left").glyph)
        assertEquals(ManoeuvreGlyph.UNKNOWN,valhallaManoeuvre(7,"Continue on Right Road").glyph)
    }
    @Test fun trackerCarriesStructuredArrowAndSuppressesItWithoutConfirmedFix(){
        val points=(0..5).map{Coordinates(30.0+it*.0005,78.0)}
        val route=DrivingRoute(Destination("Test","",points.last()),points,listOf(
            RouteStep(0,"Depart",30.0),
            RouteStep(2,"Take the exit toward City Centre",30.0,manoeuvre=ManoeuvreGlyph.SLIGHT_LEFT),
            RouteStep(5,"Arrive",0.0,manoeuvre=ManoeuvreGlyph.ARRIVAL)),278.0,60.0,"fixture")
        val tracker=RouteTracker(route)
        val p=tracker.update(Fix(points.first(),5f,20f,1000,0f),1000)
        assertEquals(ManoeuvreGlyph.SLIGHT_LEFT,progressManoeuvre(p))
        assertEquals(ManoeuvreGlyph.UNKNOWN,progressManoeuvre(p.copy(matchAmbiguous=true)))
        assertEquals(ManoeuvreGlyph.UNKNOWN,progressManoeuvre(p.copy(offRoute=true)))
        assertEquals(ManoeuvreGlyph.UNKNOWN,progressManoeuvre(tracker.update(null,12000)))
        for(i in 1..3)tracker.update(Fix(points[i],5f,20f,12000+i*4000L,0f),12000+i*4000L)
        val next=tracker.update(Fix(points[4],5f,20f,28000,0f),28000)
        assertEquals(ManoeuvreGlyph.ARRIVAL,progressManoeuvre(next))
    }
    @Test fun explicitUnknownNeverFallsBackToAmbiguousRoadText(){
        val p=Progress(nextInstruction="Turn left",turnDistanceM=100.0,gpsLost=false)
        assertEquals(ManoeuvreGlyph.LEFT,progressManoeuvre(p))
        assertEquals(ManoeuvreGlyph.UNKNOWN,progressManoeuvre(p.copy(nextManoeuvre=ManoeuvreGlyph.UNKNOWN)))
    }
}
