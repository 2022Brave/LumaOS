package com.lumaos.launcher

import com.lumaos.launcher.core.ObdReading
import com.luma.shared.carlink.*
import org.junit.Assert.*
import org.junit.Test
import java.io.*

class FinanceLinkSnapshotTest{
    @Test fun onlyFreshAdvertisedAndValidPidsAreSent(){
        val state=ObdState(connected=true,supported=setOf(0x0D,0x5E,0x2F),readings=mapOf(
            0x0D to ObdReading(42f,9000),0x5E to ObdReading(2f,1),0x2F to ObdReading(101f,9000),0x05 to ObdReading(70f,9000)),fromPhone=true)
        val snapshot=financeObdSnapshot(state,10000)
        assertTrue(snapshot.valid());assertTrue(snapshot.relayed)
        assertEquals(listOf(0x0D),snapshot.readings.map{it.pid})
        val disconnected=financeObdSnapshot(state.copy(connected=false),10000)
        assertTrue(disconnected.readings.isEmpty());assertFalse(disconnected.relayed)
        assertTrue(financeObdSnapshot(state.copy(readings=mapOf(0x0D to ObdReading(20f,11000))),10000).readings.isEmpty())
    }
    @Test fun carLinkProtocolRoundTripCompatibleWithLumaFIN(){
        val packet=CarLinkProtocol.Reply(true,ObdSnapshot(true,false,setOf(0x0D),listOf(CarReading(0x0D,0f,500))))
        val bytes=ByteArrayOutputStream()
        CarLinkProtocol.write(DataOutputStream(bytes),packet)
        assertEquals(packet,CarLinkProtocol.read(DataInputStream(ByteArrayInputStream(bytes.toByteArray()))))
    }
}
