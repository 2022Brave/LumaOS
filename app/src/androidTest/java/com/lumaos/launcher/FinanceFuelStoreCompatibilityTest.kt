package com.lumaos.launcher

import android.content.Context
import android.content.ContextWrapper
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.luma.shared.carlink.CarLinkProtocol
import com.luma.shared.carlink.FuelBatch
import com.luma.shared.carlink.FuelPayment
import com.lumaos.launcher.data.FinanceFuelStore
import java.io.*
import java.security.KeyStore
import java.security.MessageDigest
import java.util.Locale
import java.util.UUID
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class FinanceFuelStoreCompatibilityTest {
    private val a="02:00:00:00:00:A1"
    private val b="02:00:00:00:00:B2"
    private val first=FuelBatch(1,listOf(FuelPayment("first",1700000000000L,50000,45000)))
    private val second=FuelBatch(1,listOf(FuelPayment("second",1700000000100L,30000,30000)))
    private fun withStore(block:(File,FinanceFuelStore)->Unit){
        val context=InstrumentationRegistry.getInstrumentation().targetContext
        // Isolated directory; never clear the user's real no-backup files.
        val directory=File(context.cacheDir,"finance-store-test-"+UUID.randomUUID()).apply{mkdirs()}
        val isolated=object:ContextWrapper(context){override fun getNoBackupFilesDir():File=directory}
        try{block(directory,FinanceFuelStore(isolated))}finally{directory.deleteRecursively()}
    }
    private fun digest(address:String)=MessageDigest.getInstance("SHA-256")
        .digest(address.uppercase(Locale.ROOT).toByteArray()).joinToString(""){"%02x".format(Locale.ROOT,it.toInt() and 255)}
    private fun peerFile(directory:File,address:String)=File(directory,"finance-carlink-${digest(address)}.enc")
    private fun key(alias:String):SecretKey{
        val ks=KeyStore.getInstance("AndroidKeyStore").apply{load(null)}
        (ks.getKey(alias,null) as? SecretKey)?.let{return it}
        return KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES,"AndroidKeyStore").apply{
            init(KeyGenParameterSpec.Builder(alias,KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT)
                .setBlockModes(KeyProperties.BLOCK_MODE_GCM).setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
                .setKeySize(256).build())
        }.generateKey()
    }
    private fun fixture(file:File,alias:String,aad:String,header:ByteArray,batch:FuelBatch,legacy:Boolean=false){
        // Encode with the historical layouts independently of FinanceFuelStore.
        val plain=ByteArrayOutputStream().also{raw->DataOutputStream(raw).use{d->
            if(legacy)d.writeLong(1700000000000L)
            CarLinkProtocol.writeFuel(d,batch)
        }}.toByteArray()
        val enc=Cipher.getInstance("AES/GCM/NoPadding").apply{init(Cipher.ENCRYPT_MODE,key(alias));updateAAD(aad.toByteArray())}
        val encrypted=enc.doFinal(plain)
        assertEquals(12,enc.iv.size)
        file.writeBytes(header+enc.iv+encrypted)
    }
    @Test fun readsMainFormatAndIsolatesPeersAndClears(){
        withStore{dir,store->
            fixture(peerFile(dir,a),"lumaos-finance-carlink-aes-v1","LumaOS/CarLink/1/${digest(a)}",byteArrayOf(1,12),first)
            assertEquals(first,store.load(a.lowercase(Locale.ROOT))?.batch)
            assertNull(store.load(b))
            assertTrue(store.save(b,second))
            assertTrue(store.save(b,second))
            assertEquals(first,store.load(a)?.batch)
            assertEquals(second,store.load(b)?.batch)
            store.clear(a)
            assertNull(store.load(a));assertEquals(second,store.load(b)?.batch)
        }
    }
    @Test fun legacyRequiresExplicitAssignmentWithoutOverwrite(){
        withStore{dir,store->
            fixture(File(dir,"lumafin-fuel-v1.enc"),"lumaos-finance-fuel-v1","lumaos-finance-fuel-v1",byteArrayOf(1),first,true)
            assertTrue(store.legacyPresent())
            assertNull(store.load(a));assertNull(store.load(b))
            assertTrue(store.save(a,second))
            assertFalse(store.adoptLegacy(a));assertTrue(store.legacyPresent())
            assertEquals(second,store.load(a)?.batch)
            assertTrue(store.adoptLegacy(b));assertFalse(store.legacyPresent())
            assertEquals(first,store.load(b)?.batch);assertEquals(second,store.load(a)?.batch)
        }
    }
    @Test fun peerAadRejectsSwappedCiphertextAndDoesNotSilentlyReplace(){
        withStore{dir,store->
            assertTrue(store.save(a,first))
            val swapped=peerFile(dir,b)
            peerFile(dir,a).copyTo(swapped)
            val original=swapped.readBytes()
            assertTrue(runCatching{store.load(b)}.isFailure)
            assertTrue(runCatching{store.save(b,second)}.isFailure)
            assertArrayEquals(original,swapped.readBytes())
            assertEquals(first,store.load(a)?.batch)
            store.clear(b);assertTrue(store.save(b,second))
            assertEquals(second,store.load(b)?.batch)
        }
    }
}
