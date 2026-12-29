package com.lumaos.launcher

import android.content.Context
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.AtomicFile
import com.luma.shared.carlink.CarLinkProtocol
import com.luma.shared.carlink.FuelBatch
import java.io.*
import java.security.KeyStore
import java.security.MessageDigest
import java.util.Locale
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec

/** A replaceable, bounded, per-phone projection; never insert into actual refuel/odometer ledger. */
internal object FinanceFuelStore {
    private val lock=Any()
    private const val ALIAS="lumaos-finance-carlink-aes-v1"
    private fun peer(address:String)=MessageDigest.getInstance("SHA-256").digest(address.uppercase(Locale.ROOT).toByteArray())
        .joinToString(""){"%02x".format(it.toInt() and 255)}
    private fun file(c:Context,peer:String)=AtomicFile(File(c.noBackupFilesDir,"finance-carlink-$peer.enc"))
    private fun key():SecretKey{
        val ks=KeyStore.getInstance("AndroidKeyStore").apply{load(null)}
        (ks.getKey(ALIAS,null) as? SecretKey)?.let{return it}
        return KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES,"AndroidKeyStore").apply{
            init(KeyGenParameterSpec.Builder(ALIAS,KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT)
                .setBlockModes(KeyProperties.BLOCK_MODE_GCM).setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE).setKeySize(256).build())
        }.generateKey()
    }
    private fun cipher()=Cipher.getInstance("AES/GCM/NoPadding")
    fun read(c:Context,address:String):FuelBatch?=synchronized(lock){
        val p=peer(address)
        val raw=try{file(c,p).openRead().use{it.readBytes()}}catch(_:FileNotFoundException){return@synchronized null}
        require(raw.size in 37..(CarLinkProtocol.MAX_FRAME+32)&&raw[0]==1.toByte()&&raw[1]==12.toByte())
        val decrypted=cipher().apply{
            init(Cipher.DECRYPT_MODE,key(),GCMParameterSpec(128,raw.copyOfRange(2,14)))
            updateAAD("LumaOS/CarLink/1/$p".toByteArray())
        }.doFinal(raw.copyOfRange(14,raw.size))
        DataInputStream(ByteArrayInputStream(decrypted)).use{CarLinkProtocol.readFuel(it).also{_->require(it.available()==0)}}
    }
    fun replace(c:Context,address:String,batch:FuelBatch)=synchronized(lock){
        require(batch.valid())
        // Refuse to overwrite corrupt state silently; user may explicitly clear it.
        if(read(c,address)==batch)return@synchronized
        val plain=ByteArrayOutputStream().also{buffer->DataOutputStream(buffer).use{CarLinkProtocol.writeFuel(it,batch)}}.toByteArray()
        require(plain.size<=CarLinkProtocol.MAX_FRAME)
        val p=peer(address)
        val enc=cipher().apply{init(Cipher.ENCRYPT_MODE,key());updateAAD("LumaOS/CarLink/1/$p".toByteArray())}
        val encrypted=enc.doFinal(plain);require(enc.iv.size==12)
        val atomic=file(c,p);val stream=atomic.startWrite()
        try{stream.write(byteArrayOf(1,12)+enc.iv+encrypted);atomic.finishWrite(stream)}
        catch(e:Exception){atomic.failWrite(stream);throw e}
    }
    fun clear(c:Context,address:String)=synchronized(lock){file(c,peer(address)).delete()}
}
