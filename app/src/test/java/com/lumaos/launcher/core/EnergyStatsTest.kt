package com.lumaos.launcher.core
import org.junit.Assert.*
import org.junit.Test
class EnergyStatsTest{
    @Test fun absentThermalIsNotReportedAsNormal(){
        val unknown=EnergyStats.summarize(listOf(EnergySample(0,null,null,null,null),EnergySample(60000,null,null,null,null)))!!
        assertNull(unknown.peakThermal)
        val mixed=EnergyStats.summarize(listOf(EnergySample(0,null,null,null,null),EnergySample(60000,null,null,3,null)))!!
        assertEquals(3,mixed.peakThermal)
    }
    @Test fun supportedAndMissing(){val s=EnergyStats.summarize(listOf(EnergySample(0,2000000,-200000,0,50),EnergySample(60000,1995000,-300000,2,50)))!!;assertEquals(-5.0,s.chargeDeltaMah!!,0.01);assertEquals(-250.0,s.averageCurrentMa!!,0.01);assertEquals(2,s.peakThermal);assertNull(EnergyStats.summarize(listOf(EnergySample(0,null,null,0,null))))}
}
