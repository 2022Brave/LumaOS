package com.lumaos.launcher.core
import org.junit.Assert.*
import org.junit.Test
class DashboardPolicyTest{
    private fun fix(t:Long,speed:Float)=Fix(Coordinates(30.0,78.0),5f,speed,t)
    @Test fun threeDistinctFixesAndHysteresis(){
        val m=OverspeedMonitor();val s=DashboardSettings(warning=true,warningKmh=80,sound=true)
        assertFalse(m.update(fix(1000,90f),1000,s).active)
        assertFalse(m.update(fix(1000,90f),2000,s).active)
        assertFalse(m.update(fix(2000,90f),2000,s).active)
        assertTrue(m.update(fix(3000,90f),3000,s).beep)
        assertTrue(m.update(fix(4000,79f),4000,s).active)
        assertFalse(m.update(fix(5000,77f),5000,s).active)
    }
    @Test fun staleClears(){val m=OverspeedMonitor();val s=DashboardSettings(warning=true);for(i in 1..3)m.update(fix(i*1000L,100f),i*1000L,s);assertFalse(m.update(fix(3000,100f),15000,s).active)}
    @Test fun correctionDoesNotChangeWarning(){val s=DashboardSettings(speedCorrection=10,warning=true,warningKmh=80);assertEquals(88f,s.corrected(80f)!!,.01f);val m=OverspeedMonitor();for(i in 1..3)assertFalse(m.update(fix(i*1000L,79f),i*1000L,s).active)}
    @Test fun grid(){val p=weatherGrid(Coordinates(29.983,78.034));assertEquals(30.0,p.lat,.00001);assertEquals(78.05,p.lon,.00001)}
}
