package com.lumaos.launcher.core
import org.junit.Assert.*
import org.junit.Test

class GoogleJourneyMetricsTest {
    @Test fun rejectsUnknownAndInvalidProviderEstimates() {
        assertNull(GoogleJourneyMetrics.from(-1,0))
        assertNull(GoogleJourneyMetrics.from(100,-1))
        assertNull(GoogleJourneyMetrics.from(100,Int.MAX_VALUE))
    }
    @Test fun keepsActualProviderValuesAndRoundsTimeUp() {
        val m=GoogleJourneyMetrics.from(450,61)!!
        assertEquals(450,m.meters)
        assertEquals(61,m.seconds)
        assertEquals("450 m",m.distanceLabel())
        assertEquals("2 min",m.durationLabel())
    }
    @Test fun formatsLongDurations() {
        assertEquals("1 h 5 min",GoogleJourneyMetrics.from(5000,3900)!!.durationLabel())
    }
    @Test fun sdkFreshnessRejectsStaleFutureAndOutOfOrderLocations(){
        val f=GoogleLocationFreshness()
        val second=1_000_000_000L
        assertFalse(f.isRecent(20*second))
        assertFalse(f.observe(0,20*second))
        assertFalse(f.observe(21*second,20*second))
        assertFalse(f.observe(5*second,20*second))
        assertTrue(f.observe(20*second,20*second))
        assertTrue(f.observe(19*second,30*second))
        assertFalse(f.observe(20*second,30*second+1))
        assertTrue(f.observe(31*second,31*second))
        f.reset()
        assertFalse(f.isRecent(31*second))
    }
}
