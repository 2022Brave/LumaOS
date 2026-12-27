package com.lumaos.launcher.core
import org.junit.Test
import org.junit.Assert.*
class VehicleLedgerTest{
    private fun entry(i:Int,km:Double,l:Double,c:Double,full:Boolean)=RefuelEntry("$i",i.toLong(),km,l,c,full)
    @Test fun fullTankIntervalsIncludePartialFills(){
        val s=fuelStatistics(listOf(entry(1,1000.0,20.0,2000.0,true),entry(2,1200.0,10.0,1000.0,false),entry(3,1400.0,20.0,2000.0,true)),1,4)
        assertEquals(400.0/30,s.kmPerL!!,0.0001)
        assertEquals(7.5,s.costPerKm!!,0.0001)
        assertEquals(5000.0,s.monthlySpend,0.0)
    }
    @Test fun missingOrInvalidDataNotInvented(){
        assertNull(fuelStatistics(listOf(entry(1,1000.0,20.0,2000.0,true)),0,9).kmPerL)
        assertNull(estimatedFuelRange(null,45.0,12.0))
        assertNull(estimatedFuelRange(25f,null,12.0))
        assertEquals(270,estimatedFuelRange(50f,45.0,12.0))
        assertNull(instantFuelEconomy(0f,4f))
        assertEquals(15.0,instantFuelEconomy(60f,4f)!!,0.0)
        assertNull(parkingElapsed(1000,900))
        assertEquals(2000L,parkingElapsed(1000,3000))
    }
    @Test fun odometerRollbackDiscardsIncompleteWindow(){
        val s=fuelStatistics(listOf(entry(1,1000.0,20.0,2000.0,true),entry(2,900.0,10.0,1000.0,false),entry(3,1400.0,20.0,2000.0,true)),0,9)
        assertNull(s.kmPerL)
    }
    @Test fun homeOrderAlwaysIncludesCriticalShortcuts(){
        assertEquals(listOf("Music","Map","Phone","Cockpit","Vehicle","Apps"),normalizeHomeOrder(listOf("Music","Music","bad")))
        assertEquals("Phone",moveHomeTile(defaultHomeOrder,0,1)[0])
        assertEquals(defaultHomeOrder,moveHomeTile(defaultHomeOrder,0,-1))
    }
}
