package com.lumaos.launcher.core

import org.junit.Assert.*
import org.junit.Test

class GoogleNavigatorAcquisitionTest {
    @Test fun cancelledAcquisitionNeverResumesOldGuidance(){
        val gate=GoogleNavigatorAcquisition()
        val ticket=gate.begin(1)!!
        gate.cancel()
        assertNull(gate.complete(ticket)!!.request)
        assertNull(gate.complete(ticket))
    }

    @Test fun retryDuringAcquisitionUsesOneSdkCallAndLatestRequest(){
        val gate=GoogleNavigatorAcquisition()
        val first=gate.begin(10)!!
        gate.cancel()
        assertNull(gate.begin(12))
        assertEquals(12,gate.complete(first)!!.request)
    }

    @Test fun staleCallbackCannotCompleteSubsequentAcquisition(){
        val gate=GoogleNavigatorAcquisition()
        val first=gate.begin(1)!!
        assertNotNull(gate.complete(first))
        val second=gate.begin(2)!!
        assertNotEquals(first,second)
        assertNull(gate.complete(first))
        assertEquals(2,gate.complete(second)!!.request)
    }

    @Test fun placeRecoveryNeverRetainsProviderCoordinates(){
        val target=googleResumeTarget("verified-place",28.61,77.23,"anything")!!
        assertEquals("verified-place",target.placeId)
        assertNull(target.point)
        assertEquals("Selected Google place",target.label)
    }

    @Test fun invalidPlaceIdCannotFallBackToCoordinates(){
        assertNull(googleResumeTarget("bad\nplace",28.61,77.23,"Pin"))
        assertNull(googleResumeTarget("",28.61,77.23,"Pin"))
        assertNull(googleResumeTarget("a".repeat(513),28.61,77.23,null))
    }

    @Test fun explicitPointAndClearedStateRecovery(){
        val point=googleResumeTarget(null,28.61,77.23,"My pin")!!
        assertEquals(Coordinates(28.61,77.23),point.point)
        assertEquals("My pin",point.label)
        assertNull(point.placeId)
        assertNull(googleResumeTarget(null,Double.NaN,Double.NaN,null))
        assertNull(googleResumeTarget(null,91.0,77.23,"Invalid"))
    }

    @Test fun routeCancellationAndRetryRejectOldResultAndArrival(){
        val epoch=GoogleRouteEpoch()
        epoch.begin(1)
        assertTrue(epoch.isPending(1))
        epoch.cancel()
        epoch.begin(3)
        assertFalse(epoch.activate(1))
        assertTrue(epoch.activate(3))
        assertTrue(epoch.isActive(3))
        epoch.begin(4)
        assertFalse(epoch.isActive(3))
        assertFalse(epoch.activate(3))
        assertTrue(epoch.activate(4))
        assertFalse(epoch.activate(4))
        epoch.cancel()
        assertFalse(epoch.isActive(4))
    }
    @Test fun previewRequiresExplicitConfirmationAndCannotRestartOldRoute(){
        val epoch=GoogleRouteEpoch()
        epoch.begin(7)
        assertFalse(epoch.claimGuidance(7))
        assertTrue(epoch.activate(7))
        assertFalse(epoch.claimGuidance(6))
        assertTrue(epoch.claimGuidance(7))
        assertFalse(epoch.claimGuidance(7))
        epoch.cancel()
        assertFalse(epoch.claimGuidance(7))
        epoch.begin(8)
        assertTrue(epoch.activate(8))
        assertTrue(epoch.claimGuidance(8))
    }
}
