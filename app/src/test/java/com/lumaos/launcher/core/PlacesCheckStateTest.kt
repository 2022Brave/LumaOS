package com.lumaos.launcher.core

import org.junit.Assert.*
import org.junit.Test

class PlacesCheckStateTest{
    @Test fun predictionAloneDoesNotVerifyEitherService(){
        val searching=PlacesCheckState().begin()
        assertTrue(searching.busy)
        assertEquals(searching,searching.finish(searching.attempt,PlacesCheckPhase.SEARCHING,PlacesCheckPhase.VERIFIED))
        val details=searching.selected(searching.attempt)
        assertEquals(PlacesCheckPhase.DETAILS,details.phase)
        assertEquals(PlacesCheckPhase.VERIFIED,details.finish(details.attempt,PlacesCheckPhase.DETAILS,PlacesCheckPhase.VERIFIED).phase)
    }
    @Test fun lateCallbacksCannotVerifyTimedOutOrNewAttempts(){
        val searching=PlacesCheckState().begin()
        val details=searching.selected(searching.attempt)
        val expired=details.finish(details.attempt,PlacesCheckPhase.DETAILS,PlacesCheckPhase.TIMED_OUT)
        assertFalse(expired.busy)
        assertEquals(expired,expired.finish(details.attempt,PlacesCheckPhase.DETAILS,PlacesCheckPhase.VERIFIED))
        val retry=expired.begin()
        assertEquals(retry,retry.selected(searching.attempt))
        assertEquals(retry,retry.finish(searching.attempt,PlacesCheckPhase.DETAILS,PlacesCheckPhase.VERIFIED))
    }
    @Test fun cancellationAndFailedLocalChecksNeverVerify(){
        val searching=PlacesCheckState().begin()
        assertEquals(searching,searching.begin())
        for(result in listOf(PlacesCheckPhase.CANCELLED,PlacesCheckPhase.LOCAL_BLOCKED,PlacesCheckPhase.INIT_FAILED,PlacesCheckPhase.SEARCH_FAILED)){
            val failed=searching.finish(searching.attempt,PlacesCheckPhase.SEARCHING,result)
            assertFalse(failed.busy)
            assertEquals(result,failed.phase)
        }
    }
}
