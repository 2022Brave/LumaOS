package com.luma.shared.carlink

import org.junit.Assert.*
import org.junit.Test
import java.io.*

class CarLinkProtocolTest {
    private fun roundTrip(message:CarLinkProtocol.Message):CarLinkProtocol.Message{
        val bytes=ByteArrayOutputStream()
        CarLinkProtocol.write(DataOutputStream(bytes),message)
        return CarLinkProtocol.read(DataInputStream(ByteArrayInputStream(bytes.toByteArray())))
    }
    @Test fun protocolRoundTrips(){
        val batch=FuelBatch(2,listOf(FuelPayment("fuel-1",1760000000000L,200000,180000),FuelPayment("fuel-2",1760000001000L,30000,30000)))
        val obs=ObdSnapshot(true,false,setOf(0x0D,0x5E),listOf(CarReading(0x0D,72f,100),CarReading(0x5E,4f,100)))
        listOf(CarLinkProtocol.Hello("012345"),CarLinkProtocol.Ready,CarLinkProtocol.Request(batch),CarLinkProtocol.Request(null),CarLinkProtocol.Reply(true,obs)).forEach{assertEquals(it,roundTrip(it))}
    }
    @Test fun invalidFramesRejected(){
        val p=FuelPayment("fuel-1",1760000000000L,10000,10000)
        assertTrue(runCatching{roundTrip(CarLinkProtocol.Request(FuelBatch(2,listOf(p,p))))}.isFailure)
        assertTrue(runCatching{roundTrip(CarLinkProtocol.Reply(false,ObdSnapshot(false,false,setOf(0x0D),listOf(CarReading(0x0D,30f,0)))))}.isFailure)
        val oversized=ByteArrayOutputStream().also{DataOutputStream(it).writeInt(CarLinkProtocol.MAX_FRAME+1)}
        assertTrue(runCatching{CarLinkProtocol.read(DataInputStream(ByteArrayInputStream(oversized.toByteArray())))}.isFailure)
        assertFalse(CarReading(0x0D,500f,0).valid())
    }
    @Test fun tripIntegratesOnlyObservedValues(){
        val a=CarTripAccumulator(0)
        val obs=ObdSnapshot(true,false,setOf(0x0D,0x5E),listOf(CarReading(0x0D,72f,0),CarReading(0x5E,4f,0)))
        for(i in 0L..10L)a.observe(obs,i*1000,100)
        val t=a.snapshot(10000)
        assertEquals(0.2,t.distanceKm,0.00001)
        assertEquals(4.0/360,t.fuelLitres,0.00001)
        assertEquals(18.0,t.economy()!!,0.00001)
        assertEquals(10000L,t.commonCoverageMs)
        a.observe(obs,20000,100)
        a.observe(obs,21000,10000)
        a.observe(obs,22000,100)
        assertEquals(t.distanceKm,a.snapshot(22000).distanceKm,0.00001)
        assertEquals(10000L,a.snapshot(22000).fuelCoverageMs)
    }
    @Test fun missingFuelRateNeverInventsCost(){
        val a=CarTripAccumulator(0)
        val obs=ObdSnapshot(true,false,setOf(0x0D),listOf(CarReading(0x0D,36f,0)))
        a.observe(obs,0,0);a.observe(obs,1000,0)
        val t=a.snapshot(1000)
        assertEquals(0.01,t.distanceKm,0.00001)
        assertNull(t.economy());assertNull(t.costMinor(10000))
    }
}
