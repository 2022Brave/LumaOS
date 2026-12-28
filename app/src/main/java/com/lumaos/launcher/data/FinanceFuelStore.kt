package com.lumaos.launcher.data

import android.content.Context
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.AtomicFile
import com.luma.shared.carlink.CarLinkProtocol
import com.luma.shared.carlink.FuelBatch
import java.io.*
import java.security.KeyStore
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec

data class SyncedFuel(val receivedAt:Long,val batch:FuelBatch)

/** Separate encrypted snapshot; never appends to the manual refuel ledger. */
class FinanceFuelStore(context:Context){
    private val file=AtomicFile(File(context.noBackupFilesDir,"lumafin-fuel-v1.enc"))
    companion object{private val lock=Any();private const val ALIAS="lumaos-finance-fuel-v1"}
    private fun key():SecretKey{
        val ks=KeyStore.getInstance("AndroidKeyStore").apply{load(null)}
        (ks.getKey(ALIAS,null) as? SecretKey)?.let{return it}
        return KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES,"AndroidKeyStore").apply{
            init(KeyGenParameterSpec.Builder(ALIAS,KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT)
                .setBlockModes(KeyProperties.BLOCK_MODE_GCM).setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
                .setKeySize(256).build())
        }.generateKey()
    }
    fun load():SyncedFuel?=synchronized(lock){
        if(!file.baseFile.exists())return@synchronized null
        val bytes=file.openRead().use{it.readBytes()}
        require(bytes.size in 30..CarLinkProtocol.MAX_FRAME+64&&bytes[0]==1.toByte())
        val cipher=Cipher.getInstance("AES/GCM/NoPadding").apply{
            init(Cipher.DECRYPT_MODE,key(),GCMParameterSpec(128,bytes.copyOfRange(1,13)))
            updateAAD(ALIAS.toByteArray())
        }
        DataInputStream(ByteArrayInputStream(cipher.doFinal(bytes.copyOfRange(13,bytes.size)))).use{d->
            val time=d.readLong();val batch=CarLinkProtocol.readFuel(d);require(d.available()==0)
            SyncedFuel(time,batch)
        }
    }
    fun save(batch:FuelBatch,receivedAt:Long):Boolean=synchronized(lock){
        require(batch.valid())
        // Retry/reconnect replaces an identical snapshot instead of double-counting it.
        val bytes=ByteArrayOutputStream()
        DataOutputStream(bytes).use{d->d.writeLong(receivedAt);CarLinkProtocol.writeFuel(d,batch)}
        val cipher=Cipher.getInstance("AES/GCM/NoPadding").apply{
            init(Cipher.ENCRYPT_MODE,key());updateAAD(ALIAS.toByteArray())
        }
        require(cipher.iv.size==12)
        val encrypted=cipher.doFinal(bytes.toByteArray())
        val stream=file.startWrite()
        try{stream.write(byteArrayOf(1)+cipher.iv+encrypted);file.finishWrite(stream);true}
        catch(e:Exception){file.failWrite(stream);throw e}
    }
    fun clear()=synchronized(lock){file.delete()}
}
