package com.lumaos.launcher.core
import org.junit.Assert.*
import org.junit.Test
class UpdatePolicyTest{
    private val url="https://github.com/2022Brave/LumaOS/releases/download/v2.0.1/LumaOS-2.0.1.apk"
    @Test fun validAsset(){val a=UpdatePolicy.asset("2.0.1",4,url,"$url.sha256",1024);assertTrue(UpdatePolicy.newer(a,3));assertFalse(UpdatePolicy.newer(a,4))}
    @Test(expected=IllegalArgumentException::class) fun foreignAsset(){UpdatePolicy.asset("2.0.1",4,"https://other.test/file.apk","$url.sha256",1024)}
    @Test fun exactChecksum(){val h="a".repeat(64);assertEquals(h,UpdatePolicy.digest("$h  LumaOS-2.0.1.apk\n","2.0.1"))}
    @Test(expected=IllegalArgumentException::class) fun invalidChecksumFile(){UpdatePolicy.digest("a".repeat(64)+"  other.apk","2.0.1")}
}
