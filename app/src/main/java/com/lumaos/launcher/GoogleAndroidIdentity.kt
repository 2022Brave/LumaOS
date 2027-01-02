package com.lumaos.launcher

import android.content.Context
import android.content.pm.PackageManager
import java.security.MessageDigest
import java.util.Locale

/** Read only the installed APK's public signing identity. Never access key material or log the API key. */
internal data class GoogleAndroidIdentity(val packageName:String,val sha1:String?) {
    val matchesRelease:Boolean get()=packageName=="com.lumaos.launcher"&&sha1==RELEASE_SHA1
    companion object {
        const val RELEASE_SHA1="CD:D8:CD:AE:E5:BA:E6:84:B4:F5:B5:5F:8F:D5:94:D3:BD:C3:D6:6F"
        @Suppress("DEPRECATION")
        fun read(context:Context):GoogleAndroidIdentity {
            val name=context.packageName
            val digest=runCatching {
                val info=context.packageManager.getPackageInfo(name,PackageManager.GET_SIGNING_CERTIFICATES)
                val signer=info.signingInfo?.apkContentsSigners?.singleOrNull()?:return@runCatching null
                MessageDigest.getInstance("SHA-1").digest(signer.toByteArray())
                    .joinToString(":"){String.format(Locale.ROOT,"%02X",it.toInt() and 255)}
            }.getOrNull()
            return GoogleAndroidIdentity(name,digest)
        }
    }
}
