package com.lumaos.launcher.core
import org.junit.Assert.*
import org.junit.Test
class FrameStatsTest{
    @Test fun percentile(){val s=FrameStats.from((1..100).map{it.toDouble()},3)!!;assertEquals(50.0,s.medianMs,0.0);assertEquals(95.0,s.p95Ms,0.0);assertEquals(100.0,s.worstMs,0.0);assertEquals(3,s.droppedReports)}
    @Test fun invalid(){assertNull(FrameStats.from(listOf(0.0,Double.NaN,-1.0),0))}
}
