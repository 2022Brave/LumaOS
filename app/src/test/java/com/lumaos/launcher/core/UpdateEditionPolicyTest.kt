package com.lumaos.launcher.core

import org.junit.Assert.*
import org.junit.Test

class UpdateEditionPolicyTest{
    private val version="4.4.9"
    private val root="https://github.com/2022Brave/LumaOS/releases/download/v$version/"
    private val hash="a".repeat(64)
    @Test fun namesAndChecksumsAreEditionScoped(){
        for(edition in BuildEdition.entries){
            val suffix=if(edition==BuildEdition.UNIVERSAL)"" else "-${edition.wireId}"
            val name="LumaOS-$version$suffix.apk"
            assertEquals(name,UpdatePolicy.apkName(version,edition))
            assertEquals(hash,UpdatePolicy.digest("$hash  $name\n",version,edition))
            val asset=UpdatePolicy.asset(version,58,root+name,root+name+".sha256",1024,edition)
            assertEquals(edition,asset.edition)
            assertTrue(UpdatePolicy.newer(asset,57))
            assertFalse(UpdatePolicy.newer(asset,58))
            for(other in BuildEdition.entries.filter{it!=edition}){
                val wrong=UpdatePolicy.apkName(version,other)
                assertTrue(runCatching{UpdatePolicy.digest("$hash  $wrong",version,edition)}.isFailure)
                assertTrue(runCatching{UpdatePolicy.asset(version,58,root+wrong,root+wrong+".sha256",1024,edition)}.isFailure)
            }
        }
    }
    @Test fun legacyAndMalformedMarkers(){
        for(edition in BuildEdition.entries){
            assertEquals(edition==BuildEdition.UNIVERSAL,UpdatePolicy.editionMatches(edition,null,false))
            for(other in BuildEdition.entries)assertEquals(edition==other,UpdatePolicy.editionMatches(edition,other.wireId,true))
            for(invalid in listOf(null,"","LITE","unknown"," universal"))assertFalse(UpdatePolicy.editionMatches(edition,invalid,true))
            assertFalse(UpdatePolicy.editionMatches(edition,edition.wireId,false))
        }
    }
    @Test fun invalidVersionCannotBecomeAnAssetName(){
        assertTrue(runCatching{UpdatePolicy.apkName("../4.4.9",BuildEdition.LITE)}.isFailure)
    }
}
