package com.lumaos.launcher.core
import org.junit.Assert.*
import org.junit.Test
class GoogleSdkPreflightTest{
    private fun check(authorized:Boolean=true,key:Boolean=true,services:Boolean=true,
                      ram:Long?=4_000_000_000L,gles:Int?=0x00030000)=
        googleSdkPreflight(authorized,key,services,ram,gles)
    @Test fun localReadinessNeverBypassesAuthorizationOrKey(){
        assertEquals(GoogleSdkPreflight.COMPILE_ONLY,check(authorized=false))
        assertEquals(GoogleSdkPreflight.KEY_MISSING,check(key=false))
        assertEquals(GoogleSdkPreflight.SERVICES_MISSING,check(services=false))
    }
    @Test fun checksReportedHardwareAndUnknowns(){
        assertEquals(GoogleSdkPreflight.MEMORY_UNVERIFIED,check(ram=null))
        assertEquals(GoogleSdkPreflight.MEMORY_LOW,check(ram=1_999_999_999L))
        assertEquals(GoogleSdkPreflight.GLES_UNVERIFIED,check(gles=0))
        assertEquals(GoogleSdkPreflight.GLES_LOW,check(gles=0x00010000))
        assertEquals(GoogleSdkPreflight.READY,check(ram=2_000_000_000L,gles=0x00020000))
        assertEquals(GoogleSdkPreflight.READY,check())
    }
}
