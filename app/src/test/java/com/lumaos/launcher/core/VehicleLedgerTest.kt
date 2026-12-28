package com.lumaos.launcher.core
import org.junit.Test
import org.junit.Assert.*
import java.time.Instant
import java.time.YearMonth
import java.time.ZoneId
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
    @Test fun completedIntervalsExcludeOpenFillsAndKeepWeightedTotals(){
        val list=listOf(entry(1,1000.0,20.0,2000.0,true),entry(2,1200.0,10.0,1000.0,false),
            entry(3,1400.0,20.0,2000.0,true),entry(4,1600.0,20.0,2400.0,true),
            entry(5,1700.0,10.0,1000.0,false))
        val intervals=completedFuelIntervals(list.reversed())
        assertEquals(2,intervals.size)
        assertEquals(400.0,intervals[0].distanceKm,0.0)
        assertEquals(30.0,intervals[0].litres,0.0)
        assertEquals(7.5,intervals[0].costPerKm,0.0001)
        assertEquals(10.0,intervals[1].kmPerL,0.0)
        val stats=fuelStatistics(list,1,6)
        assertEquals(600.0/50.0,stats.kmPerL!!,0.0001)
        assertEquals(5400.0/600.0,stats.costPerKm!!,0.0001)
    }
    @Test fun monthSeriesUsesLocalCalendarAndSeparatesMissingRecords(){
        val zone=ZoneId.of("Asia/Kolkata")
        val feb=Instant.parse("2026-01-31T20:00:00Z").toEpochMilli()
        val jan=Instant.parse("2026-01-15T08:00:00Z").toEpochMilli()
        val records=listOf(RefuelEntry("a",jan,1000.0,10.0,1000.0,true),
            RefuelEntry("b",feb,1200.0,10.0,0.0,true))
        val months=recordedFuelMonths(records,YearMonth.of(2026,3),zone,4)
        assertEquals(listOf(YearMonth.of(2025,12),YearMonth.of(2026,1),YearMonth.of(2026,2),YearMonth.of(2026,3)),months.map{it.month})
        assertEquals(listOf(0,1,1,0),months.map{it.refuelCount})
        assertEquals(listOf(0.0,1000.0,0.0,0.0),months.map{it.spend})
    }
    @Test fun correctionPreservesIdentityDateAndLinkedAmount(){
        val a=entry(1,1000.0,20.0,2000.0,true)
        val b=entry(2,1200.0,10.0,1000.0,false).copy(id="lumafin:abc")
        val c=entry(3,1400.0,20.0,2000.0,true)
        val list=listOf(a,b,c)
        val fixed=correctRefuel(list,b.id,1250.0,12.0,b.cost,true)!!
        assertEquals(3,fixed.size)
        assertEquals(a,fixed[0]);assertEquals(c,fixed[2])
        assertEquals(b.id,fixed[1].id);assertEquals(b.timeMs,fixed[1].timeMs)
        assertEquals(b.cost,fixed[1].cost,0.0);assertEquals(1250.0,fixed[1].odometerKm,0.0)
        assertEquals(12.0,fixed[1].litres,0.0);assertTrue(fixed[1].full)
        assertNull(correctRefuel(list,b.id,1200.0,10.0,999.0,false))
        assertNull(correctRefuel(list,b.id,1500.0,10.0,b.cost,false))
        assertNull(correctRefuel(list,b.id,1200.0,Double.NaN,b.cost,false))
        assertNull(correctRefuel(list,"unknown",1200.0,10.0,b.cost,false))
        assertEquals(2200.0,correctRefuel(list,a.id,1000.0,20.0,2200.0,true)!!.first().cost,0.0)
    }
}
