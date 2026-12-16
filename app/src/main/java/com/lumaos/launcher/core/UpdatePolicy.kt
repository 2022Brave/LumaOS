package com.lumaos.launcher.core

data class ReleaseAsset(val version:String,val code:Long,val apkUrl:String,val checksumUrl:String,val size:Long)
object UpdatePolicy{
    const val MAX_APK_BYTES=350_000_000L
    const val PACKAGE="com.lumaos.launcher"
    const val SIGNER="20c52c0288dc97d7fcadcdee86e37c2b53bf81ea33affd647edabab92f2dbd85"
    fun asset(version:String,code:Long,apk:String,checksum:String,size:Long):ReleaseAsset{
        require(Regex("""\d+\.\d+\.\d+""").matches(version)&&version.length<=32&&code>0&&size in 1L..MAX_APK_BYTES)
        val prefix="https://github.com/2022Brave/LumaOS/releases/download/v$version/LumaOS-$version.apk"
        require(apk==prefix&&checksum=="$prefix.sha256")
        return ReleaseAsset(version,code,apk,checksum,size)
    }
    fun digest(raw:String,version:String):String{
        val pattern=Regex("""([a-fA-F0-9]{64})[ \t]+\*?LumaOS-"""+Regex.escape(version)+"""\.apk""")
        return requireNotNull(pattern.matchEntire(raw.trim())).groupValues[1].lowercase()
    }
    fun newer(asset:ReleaseAsset,installed:Long)=asset.code>installed
}

/** Informational only: installation is controlled by package verification and Android approval. */
fun updateInstallNotice(navigating:Boolean):String=
    if(navigating)"Installing may restart LumaOS and interrupt active guidance. Continue only if the passenger can manage navigation. Android will ask you to approve installation."
    else "Installing may restart LumaOS. Android will ask you to approve installation."

/** Unknown transfer counts must not be rendered as a frozen zero percent. */
fun transferFraction(bytes:Long,expected:Long,reportedTotal:Long):Float?{
    if(bytes<=0L)return null
    val total=expected.takeIf{it>0L}?:reportedTotal.takeIf{it>0L}?:return null
    return (bytes.toDouble()/total).toFloat().coerceIn(0f,.999f)
}
