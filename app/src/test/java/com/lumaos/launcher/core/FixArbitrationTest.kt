package com.lumaos.launcher.core
import org.junit.Assert.*
import org.junit.Test
class FixArbitrationTest{
    private fun fix(t:Long,a:Float)=Fix(Coordinates(28.6,77.2),a,0f,t)
    @Test fun preciseProviderWinsAndLossFallsBack(){
        val a=FixArbitration()
        a.offer("gps",fix(1000,5f),2000)
        a.offer("network",fix(2000,35f),2000)
        assertEquals(fix(1000,5f),a.best(2000))
        a.remove("gps")
        assertEquals(fix(2000,35f),a.best(2000))
        assertNull(a.best(13000))
    }
    @Test fun rejectsStaleImpreciseAndOutOfOrderSamples(){
        val a=FixArbitration()
        a.offer("gps",fix(1000,5f),2000)
        a.offer("gps",fix(999,1f),2000)
        a.offer("network",fix(2000,120f),2000)
        assertEquals(fix(1000,5f),a.best(2000))
        a.offer("fused",fix(5000,20f),5000)
        assertEquals(fix(5000,20f),a.best(5000))
        a.clear()
        assertNull(a.best(5000))
    }
}
