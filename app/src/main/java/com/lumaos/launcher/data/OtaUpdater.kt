package com.lumaos.launcher.data
import android.app.DownloadManager
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Environment
import android.os.StatFs
import android.provider.Settings
import androidx.core.content.FileProvider
import com.lumaos.launcher.BuildConfig
import com.lumaos.launcher.core.*
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.io.File
import java.net.HttpURLConnection
import java.net.URL
import java.security.MessageDigest

data class OtaState(
    val phase:String="idle",
    val detail:String="",
    val version:String="",
    val fraction:Float?=null,
    val receivedBytes:Long=0,
    val totalBytes:Long=0,
    val transferStatus:String="",
    val releaseNotes:String=""
)
class OtaUpdater(context:Context){
    private val app=context.applicationContext
    private val edition=BuildEdition.parse(BuildConfig.LUMA_EDITION)
    private val prefs=app.getSharedPreferences("luma_ota",Context.MODE_PRIVATE)
    private val dm=app.getSystemService(DownloadManager::class.java)
    private val directory=File(app.filesDir,"verified-updates")
    private val verified=File(directory,"update.apk")
    private val ownCode:Long get()=app.packageManager.getPackageInfo(app.packageName,0).longVersionCode
    private var available:ReleaseAsset?=null
    private var availableNotes:String=""
    private fun freeBytes(path:File):Long=runCatching{
        val target=if(path.exists())path else path.parentFile?:app.filesDir
        target.mkdirs()
        StatFs(target.absolutePath).availableBytes
    }.getOrDefault(Long.MAX_VALUE)
    private fun totalBytes(path:File):Long=runCatching{
        val target=if(path.exists())path else path.parentFile?:app.filesDir
        target.mkdirs()
        StatFs(target.absolutePath).totalBytes
    }.getOrDefault(-1L)
    private fun read(url:String,limit:Int):String{
        val c=URL(url).openConnection() as HttpURLConnection
        try{
            c.connectTimeout=12000;c.readTimeout=15000
            c.setRequestProperty("User-Agent","LumaOS/${BuildConfig.VERSION_NAME} (github.com/2022Brave/LumaOS)")
            if(c.responseCode!=200)throw IllegalStateException("GitHub returned HTTP ${c.responseCode}. Try again later.")
            return c.inputStream.bufferedReader().use{reader->
                val buf=CharArray(4096);val out=StringBuilder()
                while(true){val n=reader.read(buf);if(n<0)break;if(out.length+n>limit)throw IllegalStateException("Release metadata exceeded size limit.");out.append(buf,0,n)}
                out.toString()
            }
        }finally{c.disconnect()}
    }
    suspend fun check():OtaState=withContext(Dispatchers.IO){
        if(prefs.contains("id")){
            val existing=pollInternal()
            if(existing.phase in listOf("downloaded","verified"))return@withContext existing
            if(existing.phase=="downloading"&&existing.transferStatus!="Waiting for network")return@withContext existing
        }
        available=null;availableNotes=""
        val root=JSONObject(read("https://api.github.com/repos/2022Brave/LumaOS/releases/latest",500_000))
        if(root.getBoolean("draft")||root.getBoolean("prerelease"))throw IllegalStateException("Latest GitHub release is not stable.")
        val tag=root.getString("tag_name");if(!tag.startsWith("v"))throw IllegalStateException("Unexpected release tag format.")
        val version=tag.removePrefix("v")
        val rawBody=root.optString("body","")
        val code=Regex("""(?m)^LumaOS versionCode: ([0-9]+)\s*$""").find(rawBody)?.groupValues?.get(1)?.toLong()
            ?:throw IllegalStateException("Release is missing version code metadata.")
        val name=UpdatePolicy.apkName(version,edition)
        val assets=root.getJSONArray("assets")
        var apk:JSONObject?=null;var checksum:JSONObject?=null
        for(i in 0 until assets.length()){
            val a=assets.getJSONObject(i)
            when(a.getString("name")){name->apk=a;"$name.sha256"->checksum=a}
        }
        if(apk==null&&checksum==null&&edition!=BuildEdition.UNIVERSAL)
            return@withContext OtaState("current","No signed ${edition.label} update is published.",version)
        val a=apk?:throw IllegalStateException("Release APK asset is missing.")
        val c=checksum?:throw IllegalStateException("Release checksum asset is missing.")
        val release=UpdatePolicy.asset(version,code,a.getString("browser_download_url"),c.getString("browser_download_url"),a.getLong("size"),edition)
        val notes=cleanReleaseNotes(rawBody)
        if(!UpdatePolicy.newer(release,ownCode))return@withContext OtaState("current","No newer stable release.",version,releaseNotes=notes)
        available=release;availableNotes=notes
        OtaState("available",if(BuildConfig.DEBUG)"Development build: installation disabled." else "Verified release metadata. Download when ready.",version,releaseNotes=notes)
    }
    suspend fun download():OtaState=withContext(Dispatchers.IO){
        if(BuildConfig.DEBUG)throw IllegalStateException("Installation disabled in development builds.")
        if(prefs.contains("id")){
            val current=pollInternal()
            if(current.phase in listOf("downloading","downloaded","verified"))return@withContext current
        }
        val a=available?:throw IllegalStateException("Check for updates first.")
        if(!UpdatePolicy.newer(a,ownCode))throw IllegalStateException("This version is already installed.")
        val downloadDir=app.getExternalFilesDir(Environment.DIRECTORY_DOWNLOADS)?:app.filesDir
        val dlTotal=totalBytes(downloadDir)
        val verTotal=totalBytes(directory)
        val sharedPartition=dlTotal>0L&&dlTotal==verTotal
        val ok=if(sharedPartition){
            hasEnoughStorage(minOf(freeBytes(downloadDir),freeBytes(directory)),a.size,copies=2)
        }else{
            hasEnoughStorage(freeBytes(downloadDir),a.size,copies=1)&&hasEnoughStorage(freeBytes(directory),a.size,copies=1)
        }
        if(!ok){
            throw IllegalStateException("Not enough free storage. Free at least ${((a.size*2+20_000_000L)/1_000_000L)} MB and retry.")
        }
        val digest=UpdatePolicy.digest(read(a.checksumUrl,2048),a.version,a.edition)
        val manager=dm?:throw IllegalStateException("Android DownloadManager is unavailable.")
        val filename="${UpdatePolicy.apkName(a.version,a.edition).removeSuffix(".apk")}-${System.currentTimeMillis()}.apk"
        val request=DownloadManager.Request(Uri.parse(a.apkUrl))
            .setTitle("LumaOS ${a.version}").setDescription("Downloading signed update")
            .setMimeType("application/vnd.android.package-archive")
            .setNotificationVisibility(DownloadManager.Request.VISIBILITY_VISIBLE_NOTIFY_COMPLETED)
            .setAllowedOverMetered(true).setAllowedOverRoaming(false)
            .setDestinationInExternalFilesDir(app,Environment.DIRECTORY_DOWNLOADS,filename)
        val id=manager.enqueue(request)
        if(!prefs.edit().putLong("id",id).putString("version",a.version).putString("edition",a.edition.wireId).putLong("code",a.code).putLong("size",a.size).putString("sha",digest).putString("notes",availableNotes).commit()){
            manager.remove(id);throw IllegalStateException("Could not save download metadata.")
        }
        OtaState("downloading","Waiting for Android DownloadManager.",a.version,null,totalBytes=a.size,transferStatus="Waiting to start",releaseNotes=availableNotes)
    }
    suspend fun poll():OtaState=withContext(Dispatchers.IO){pollInternal()}
    private fun pollInternal():OtaState{
        if(!prefs.contains("id"))return if(available!=null)OtaState("available","Update available",available!!.version,releaseNotes=availableNotes)else OtaState()
        val id=prefs.getLong("id",-1);val version=prefs.getString("version","").orEmpty()
        val code=prefs.getLong("code",0)
        val notes=prefs.getString("notes","").orEmpty()
        if(!storedEditionMatches()){clearInternal();return OtaState("error","Download belongs to another LumaOS edition. Check again.",version)}
        if(code<=ownCode){clearInternal();return OtaState("current","Already installed.",version,releaseNotes=notes)}
        val manager=dm?:return OtaState("error","Android DownloadManager is unavailable.",version,releaseNotes=notes)
        manager.query(DownloadManager.Query().setFilterById(id)).use{cursor->
            if(!cursor.moveToFirst()){clearInternal();return OtaState("error","Download record no longer available. Check and download again.",version,releaseNotes=notes)}
            fun col(name:String)=cursor.getColumnIndexOrThrow(name)
            val status=cursor.getInt(col(DownloadManager.COLUMN_STATUS))
            val reason=runCatching{cursor.getInt(col(DownloadManager.COLUMN_REASON))}.getOrDefault(0)
            val bytes=cursor.getLong(col(DownloadManager.COLUMN_BYTES_DOWNLOADED_SO_FAR))
            val size=prefs.getLong("size",0)
            val total=cursor.getLong(col(DownloadManager.COLUMN_TOTAL_SIZE_BYTES))
            val received=bytes.coerceAtLeast(0)
            return when(status){
                DownloadManager.STATUS_SUCCESSFUL->{
                    if(verified.exists()&&verified.length()==size&&verifyFileHash(verified,prefs.getString("sha","").orEmpty())){
                        OtaState("verified","Checksum, package, edition and certificate verified.",version,1f,size,size,"Verified",notes)
                    }else{
                        OtaState("downloaded","Ready for security checks.",version,1f,size,size,"Complete",notes)
                    }
                }
                DownloadManager.STATUS_FAILED->{
                    clearInternal()
                    OtaState("error",formatDownloadReason(reason),version,releaseNotes=notes)
                }
                else->{
                    val stage=when(status){
                        DownloadManager.STATUS_PENDING->"Waiting to start"
                        DownloadManager.STATUS_PAUSED->"Waiting for network"
                        else->if(received==0L)"Connecting to server" else "Downloading"
                    }
                    val detail=if(status==DownloadManager.STATUS_PAUSED&&reason!=0)formatDownloadReason(reason) else "Android manages this background transfer."
                    OtaState("downloading",detail,version,
                        transferFraction(received,size,total),received,size.takeIf{it>0}?:total.coerceAtLeast(0),stage,notes)
                }
            }
        }
    }
    private fun verifyFileHash(file:File,expected:String):Boolean=runCatching{
        if(expected.length!=64)return false
        val md=MessageDigest.getInstance("SHA-256")
        file.inputStream().use{input->
            val buffer=ByteArray(65536)
            while(true){val n=input.read(buffer);if(n<0)break;md.update(buffer,0,n)}
        }
        md.digest().joinToString(""){"%02x".format(it.toInt() and 255)}==expected
    }.getOrDefault(false)
    private fun hash(bytes:ByteArray)=MessageDigest.getInstance("SHA-256").digest(bytes).joinToString(""){"%02x".format(it.toInt() and 255)}
    private fun signatures(info:android.content.pm.PackageInfo)=info.signingInfo?.apkContentsSigners?.map{hash(it.toByteArray())}?.toSet().orEmpty()
    private fun storedEditionMatches()=UpdatePolicy.editionMatches(edition,
        runCatching{prefs.getString("edition",null)}.getOrNull(),prefs.contains("edition"))
    private fun archiveMatchesEdition(info:android.content.pm.PackageInfo):Boolean{
        val application=info.applicationInfo?:return false
        val metadata=application.metaData
        val present=metadata?.containsKey(UpdatePolicy.EDITION_META)==true
        val marker=if(present)runCatching{metadata?.getString(UpdatePolicy.EDITION_META)}.getOrNull()else null
        return UpdatePolicy.editionMatches(edition,marker,present)
    }
    private fun verify():File{
        if(BuildConfig.DEBUG||app.packageName!=UpdatePolicy.PACKAGE)throw IllegalStateException("Installation disabled in development builds.")
        val id=prefs.getLong("id",-1);val version=prefs.getString("version","").orEmpty()
        val code=prefs.getLong("code",0);val size=prefs.getLong("size",0);val expected=prefs.getString("sha","").orEmpty()
        if(!storedEditionMatches())throw IllegalStateException("Download edition mismatch. Clear and check again.")
        if(code<=ownCode)throw IllegalStateException("Downloaded update is not newer than the installed version.")
        if(size !in 1L..UpdatePolicy.MAX_APK_BYTES||!expected.matches(Regex("[0-9a-f]{64}")))throw IllegalStateException("Update metadata is invalid. Check for updates again.")
        val currentPhase=pollInternal().phase
        if(currentPhase!="downloaded"&&currentPhase!="verified")throw IllegalStateException("Download is not complete yet.")
        if(currentPhase=="verified"&&verified.exists()&&verified.length()==size){
            // Still re-check hash, package identity and pinned signing certificate on every install request.
            val pm=app.packageManager
            val info=pm.getPackageArchiveInfo(verified.absolutePath,PackageManager.GET_SIGNING_CERTIFICATES or PackageManager.GET_META_DATA)
                ?:throw IllegalStateException("Verified APK could not be read. Download again.")
            val current=pm.getPackageInfo(app.packageName,PackageManager.GET_SIGNING_CERTIFICATES or PackageManager.GET_META_DATA)
            val pins=setOf(UpdatePolicy.SIGNER)
            if(verifyFileHash(verified,expected)&&info.packageName==UpdatePolicy.PACKAGE&&info.longVersionCode==code&&info.versionName==version&&archiveMatchesEdition(current)&&archiveMatchesEdition(info)&&signatures(current)==pins&&signatures(info)==pins){
                return verified
            }
        }
        directory.mkdirs()
        if(!hasEnoughStorage(freeBytes(directory),size,copies=1))throw IllegalStateException("Not enough storage to verify update. Free at least ${((size+20_000_000L)/1_000_000L)} MB.")
        verified.delete()
        val temp=File(directory,"checking.apk");temp.delete()
        try{
            val md=MessageDigest.getInstance("SHA-256");var count=0L
            val uri=dm?.getUriForDownloadedFile(id)?:throw IllegalStateException("Downloaded file is missing. Clear and download again.")
            val stream=app.contentResolver.openInputStream(uri)?:throw IllegalStateException("Could not read downloaded APK.")
            stream.use{input->
                temp.outputStream().use{out->
                    val buffer=ByteArray(65536)
                    while(true){val n=input.read(buffer);if(n<0)break;count+=n;if(count>size)throw IllegalStateException("Downloaded APK size mismatch.");md.update(buffer,0,n);out.write(buffer,0,n)}
                }
            }
            if(count!=size)throw IllegalStateException("Download is incomplete ($count of $size bytes). Download again.")
            if(md.digest().joinToString(""){"%02x".format(it.toInt() and 255)}!=expected)throw IllegalStateException("SHA-256 checksum mismatch. Clear and download again.")
            val pm=app.packageManager
            val info=pm.getPackageArchiveInfo(temp.absolutePath,PackageManager.GET_SIGNING_CERTIFICATES or PackageManager.GET_META_DATA)
                ?:throw IllegalStateException("Downloaded file is not a valid Android APK.")
            if(info.packageName!=UpdatePolicy.PACKAGE)throw IllegalStateException("Package identity mismatch. Installation blocked.")
            if(info.longVersionCode!=code||info.versionName!=version)throw IllegalStateException("Version mismatch in APK metadata. Installation blocked.")
            val current=pm.getPackageInfo(app.packageName,PackageManager.GET_SIGNING_CERTIFICATES or PackageManager.GET_META_DATA)
            val pins=setOf(UpdatePolicy.SIGNER)
            if(!archiveMatchesEdition(current)||!archiveMatchesEdition(info))throw IllegalStateException("APK edition mismatch. Installation blocked.")
            if(signatures(current)!=pins||signatures(info)!=pins)throw IllegalStateException("Signing certificate mismatch. Installation blocked.")
            if(!temp.renameTo(verified))throw IllegalStateException("Could not finalize verified APK.")
            return verified
        }finally{temp.delete()}
    }
    suspend fun installIntent():Intent=withContext(Dispatchers.IO){
        val file=verify()
        val uri=FileProvider.getUriForFile(app,app.packageName+".updates",file)
        Intent(Intent.ACTION_VIEW).setDataAndType(uri,"application/vnd.android.package-archive").addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
    }
    fun canInstall()=!BuildConfig.DEBUG&&app.packageManager.canRequestPackageInstalls()
    fun permissionIntent()=Intent(Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES,Uri.parse("package:"+app.packageName))
    suspend fun cancel()=withContext(Dispatchers.IO){clearInternal()}
    private fun clearInternal(){
        val id=prefs.getLong("id",-1);if(id>=0)dm?.remove(id)
        verified.delete();File(directory,"checking.apk").delete();prefs.edit().clear().commit();available=null;availableNotes=""
    }
}
