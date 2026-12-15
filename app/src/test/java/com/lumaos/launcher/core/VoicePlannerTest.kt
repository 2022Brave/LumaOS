package com.lumaos.launcher.core
import org.junit.Assert.*
import org.junit.Test
class VoicePlannerTest{
    private fun p(d:Double,step:Int=1)=Progress(nextInstruction="Turn right",turnDistanceM=d,gpsLost=false,stepIndex=step)
    @Test fun stagesOnlyOnce(){val v=VoicePlanner();assertNull(v.prompt(p(800.0)));assertNotNull(v.prompt(p(600.0)));assertNull(v.prompt(p(500.0)));assertNotNull(v.prompt(p(150.0)));assertNull(v.prompt(p(190.0)));assertNotNull(v.prompt(p(30.0)));assertNull(v.prompt(p(20.0)));assertNotNull(v.prompt(p(500.0,2)))}
    @Test fun noStaleOrOffRoute(){val v=VoicePlanner();assertNull(v.prompt(p(100.0).copy(gpsLost=true)));assertNull(v.prompt(p(100.0).copy(offRoute=true)));assertNotNull(v.prompt(p(100.0)))}
    @Test fun arrivalOnce(){val v=VoicePlanner();val a=p(0.0).copy(arrived=true);assertNotNull(v.prompt(a));assertNull(v.prompt(a));v.reset();assertNotNull(v.prompt(a))}
    @Test fun headingWrap(){assertEquals(20.0,angularDifference(350.0,10.0),0.001);assertEquals(180.0,angularDifference(0.0,180.0),0.001)}
}
