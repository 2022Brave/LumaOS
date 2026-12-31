package com.lumaos.launcher.data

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

data class SyncedFuel(val receivedAt:Long?,val batch:FuelBatch)

/**
 * Main's version-1 peer-bound format (same file names, header, AAD and Keystore alias).
 * The earlier candidate's unassigned snapshot is never shown as belonging to any phone.
 * All reads, writes and migration operations serialize across instances.
 */
class FinanceFuelStore(context:Context){
    private val directory=context.noBackupFilesDir
    private val legacyFile=AtomicFile(File(directory,"lumafin-fuel-v1.enc"))
    companion object{
        private val lock=Any()
        private const val PEER_ALIAS="lumaos-finance-carlink-aes-v1"
        private const val LEGACY_ALIAS="lumaos-finance-fuel-v1"
        private const val MAX_FILE=CarLinkProtocol.MAX_FRAME+64
    }
    private fun peer(address:String):String{
        require(address.matches(Regex("(?i)[0-9a-f]{2}(:[0-9a-f]{2}){5}")))
        return MessageDigest.getInstance("SHA-256").digest(address.uppercase(Locale.ROOT).toByteArray())
            .joinToString(""){"%02x".format(Locale.ROOT,it.toInt() and 255)}
    }
    private fun file(p:String)=AtomicFile(File(directory,"finance-carlink-$p.enc"))
    private fun key(alias:String,create:Boolean):SecretKey{
        val ks=KeyStore.getInstance("AndroidKeyStore").apply{load(null)}
        (ks.getKey(alias,null) as? SecretKey)?.let{return it}
        check(create){"Encryption key unavailable"}
        return KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES,"AndroidKeyStore").apply{
            init(KeyGenParameterSpec.Builder(alias,KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT)
                .setBlockModes(KeyProperties.BLOCK_MODE_GCM).setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
                .setKeySize(256).build())
        }.generateKey()
    }
    private fun raw(file:AtomicFile):ByteArray?{
        val stream=try{file.openRead()}catch(e:FileNotFoundException){
            if(file.baseFile.exists()||File(file.baseFile.path+".bak").exists())throw e
            return null
        }
        return stream.use{input->
            val out=ByteArrayOutputStream()
            val buffer=ByteArray(2048)
            while(true){
                val n=input.read(buffer)
                if(n<0)break
                require(out.size()+n<=MAX_FILE)
                out.write(buffer,0,n)
            }
            out.toByteArray()
        }
    }
    private fun read(p:String):SyncedFuel?{
        val file=file(p)
        val bytes=raw(file)?:return null
        require(bytes.size in 37..(CarLinkProtocol.MAX_FRAME+32)&&bytes[0]==1.toByte()&&bytes[1]==12.toByte())
        val plain=Cipher.getInstance("AES/GCM/NoPadding").apply{
            init(Cipher.DECRYPT_MODE,key(PEER_ALIAS,false),GCMParameterSpec(128,bytes.copyOfRange(2,14)))
            updateAAD("LumaOS/CarLink/1/$p".toByteArray())
        }.doFinal(bytes.copyOfRange(14,bytes.size))
        val batch=DataInputStream(ByteArrayInputStream(plain)).use{d->
            CarLinkProtocol.readFuel(d).also{require(d.available()==0)}
        }
        // Main's original format has no embedded receive time. Local file mtime is
        // only the last local save, not the source's transaction or sync timestamp.
        return SyncedFuel(file.baseFile.lastModified().takeIf{it>0L},batch)
    }
    fun load(address:String):SyncedFuel?=synchronized(lock){read(peer(address))}
    fun save(address:String,batch:FuelBatch):Boolean=synchronized(lock){
        require(batch.valid())
        val p=peer(address)
        val current=read(p) // Never silently replace unreadable/corrupt state.
        if(current?.batch==batch)return@synchronized true
        val plain=ByteArrayOutputStream().also{out->
            DataOutputStream(out).use{CarLinkProtocol.writeFuel(it,batch)}
        }.toByteArray()
        require(plain.size<=CarLinkProtocol.MAX_FRAME)
        val cipher=Cipher.getInstance("AES/GCM/NoPadding").apply{
            init(Cipher.ENCRYPT_MODE,key(PEER_ALIAS,true))
            updateAAD("LumaOS/CarLink/1/$p".toByteArray())
        }
        val encrypted=cipher.doFinal(plain)
        require(cipher.iv.size==12)
        val file=file(p);val stream=file.startWrite()
        try{stream.write(byteArrayOf(1,12)+cipher.iv+encrypted);file.finishWrite(stream);true}
        catch(e:Exception){file.failWrite(stream);throw e}
    }
    fun clear(address:String)=synchronized(lock){
        val f=file(peer(address));f.delete();check(raw(f)==null)
    }

    private fun readLegacy():SyncedFuel?{
        val bytes=raw(legacyFile)?:return null
        require(bytes.size in 30..MAX_FILE&&bytes[0]==1.toByte())
        val plain=Cipher.getInstance("AES/GCM/NoPadding").apply{
            init(Cipher.DECRYPT_MODE,key(LEGACY_ALIAS,false),GCMParameterSpec(128,bytes.copyOfRange(1,13)))
            updateAAD(LEGACY_ALIAS.toByteArray())
        }.doFinal(bytes.copyOfRange(13,bytes.size))
        return DataInputStream(ByteArrayInputStream(plain)).use{d->
            val time=d.readLong();val batch=CarLinkProtocol.readFuel(d);require(d.available()==0)
            SyncedFuel(time.takeIf{it>0L},batch)
        }
    }
    /** Expose only existence; old candidate never stored the sending phone identity. */
    fun legacyPresent():Boolean=synchronized(lock){
        legacyFile.baseFile.exists()||File(legacyFile.baseFile.path+".bak").exists()
    }
    /** Explicit user-confirmed assignment only. Do not merge or overwrite differing data.
     * Verify encrypted destination before removing the original; a failed copy leaves it intact. */
    fun adoptLegacy(address:String):Boolean=synchronized(lock){
        val legacy=readLegacy()?:return@synchronized false
        val p=peer(address)
        val existing=read(p)
        if(existing!=null&&existing.batch!=legacy.batch)return@synchronized false
        if(!save(address,legacy.batch)||read(p)?.batch!=legacy.batch)return@synchronized false
        legacyFile.delete()
        check(raw(legacyFile)==null){"Copy verified, but legacy file could not be removed"}
        true
    }
    fun clearLegacy()=synchronized(lock){legacyFile.delete();check(raw(legacyFile)==null)}
}
