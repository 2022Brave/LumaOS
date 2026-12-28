package com.lumaos.launcher.core
import com.luma.shared.carlink.FuelPayment
import org.junit.Assert.*
import org.junit.Test
class FuelPaymentMatchingTest{
    private val time=1700000000000L
    private val p=FuelPayment("abc",time,300000,300000)
    private val record=RefuelEntry("manual",time-600000L,3500.0,30.0,3000.0,true)
    @Test fun linkingDoesNotChangeMileageOrSpend(){
        val first=RefuelEntry("first",time-10000000L,3200.0,30.0,3000.0,true)
        val original=listOf(first,record)
        assertEquals(listOf(record),candidateRefuels(original,p))
        val linked=associateFuelPayment(original,record.id,p)!!
        assertEquals(linkedFuelId(p),linked[1].id)
        assertEquals(fuelStatistics(original,0,Long.MAX_VALUE),fuelStatistics(linked,0,Long.MAX_VALUE))
        assertNull(associateFuelPayment(linked,record.id,p))
        assertTrue(linkedFuelAmountChanged(linked[1],p.copy(netMinor=250000)))
    }
    @Test fun ambiguousCandidatesMustBeChosenAndWrongAmountOrDateNotSuggested(){
        val close=record.copy(id="second",timeMs=time+1000)
        val records=listOf(record,close,record.copy(id="wrong",cost=2900.0),record.copy(id="old",timeMs=time-50000000))
        assertEquals(listOf(close,record),candidateRefuels(records,p))
        assertNull(associateFuelPayment(records,"wrong",p))
        assertTrue(candidateRefuels(records,p.copy(netMinor=0)).isEmpty())
    }
}
