package com.lumaos.launcher.core

data class ReleaseAsset(val version:String,val code:Long,val apkUrl:String,val checksumUrl:String,val size:Long,val edition:BuildEdition=BuildEdition.UNIVERSAL)
object UpdatePolicy{
    const val MAX_APK_BYTES=350_000_000L
    const val PACKAGE="com.lumaos.launcher"
    const val SIGNER="20c52c0288dc97d7fcadcdee86e37c2b53bf81ea33affd647edabab92f2dbd85"
    const val EDITION_META="com.lumaos.launcher.EDITION"
    fun apkName(version:String,edition:BuildEdition=BuildEdition.UNIVERSAL):String{
        require(Regex("""\d+\.\d+\.\d+""").matches(version)&&version.length<=32)
        val suffix=if(edition==BuildEdition.UNIVERSAL)"" else "-${edition.wireId}"
        return "LumaOS-$version$suffix.apk"
    }
    /** Untagged legacy releases are Universal only; malformed or unknown markers fail closed. */
    fun editionMatches(expected:BuildEdition,marker:String?,present:Boolean):Boolean=
        if(present)marker==expected.wireId else marker==null&&expected==BuildEdition.UNIVERSAL
    fun asset(version:String,code:Long,apk:String,checksum:String,size:Long,edition:BuildEdition=BuildEdition.UNIVERSAL):ReleaseAsset{
        val name=apkName(version,edition)
        require(code>0&&size in 1L..MAX_APK_BYTES)
        val prefix="https://github.com/2022Brave/LumaOS/releases/download/v$version/$name"
        require(apk==prefix&&checksum=="$prefix.sha256")
        return ReleaseAsset(version,code,apk,checksum,size,edition)
    }
    fun digest(raw:String,version:String,edition:BuildEdition=BuildEdition.UNIVERSAL):String{
        val pattern=Regex("""([a-fA-F0-9]{64})[ \t]+\*?"""+Regex.escape(apkName(version,edition)))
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

/** Require room for the download plus verified staging copy and safety headroom. */
fun hasEnoughStorage(availableBytes:Long,apkSizeBytes:Long,copies:Int=2):Boolean{
    if(availableBytes<0L||apkSizeBytes<=0L||copies<1)return false
    val headroom=20_000_000L
    val needed=apkSizeBytes*copies+headroom
    return availableBytes>=needed
}

/** Remove internal release metadata headers before showing notes in the updater UI. */
fun cleanReleaseNotes(raw:String,maxChars:Int=1200):String{
    val cleaned=raw.lineSequence()
        .filterNot{line->
            val t=line.trim()
            t.startsWith("LumaOS versionCode:",ignoreCase=true)||
                t.startsWith("Commit:",ignoreCase=true)||
                t.equals("Independent signed OTA release.",ignoreCase=true)
        }
        .joinToString("\n")
        .replace(Regex("\n{3,}"),"\n\n")
        .trim()
    return if(cleaned.length<=maxChars)cleaned else cleaned.take(maxChars-1).trimEnd()+"…"
}

/** Human-readable Android DownloadManager pause/error reasons (numeric constants avoid Android SDK dependency in JVM tests). */
fun formatDownloadReason(reasonCode:Int):String=when(reasonCode){
    1->"Waiting to retry download."
    2->"Waiting for network connection."
    3->"Queued for Wi-Fi connection."
    1006->"Not enough storage space to download update."
    1004->"Network error during download. Try again."
    1008->"Download was interrupted and cannot resume. Download again."
    1009->"A download with this filename already exists."
    1007->"Storage device unavailable."
    1001,1002,1005->"Download server error. Try again."
    else->"Download interrupted. Check storage or connection and try again."
}
