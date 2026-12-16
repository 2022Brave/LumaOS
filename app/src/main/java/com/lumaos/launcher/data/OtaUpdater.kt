package com.lumaos.launcher.data
import android.app.DownloadManager
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Environment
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

data class OtaState(val phase:String="idle",val detail:String="",val version:String="",val fraction:Float?=null,val receivedBytes:Long=0,val totalBytes:Long=0,val transferStatus:String="")
class OtaUpdater(context:Context){
    private val app=context.applicationContext
    private val prefs=app.getSharedPreferences("luma_ota",Context.MODE_PRIVATE)
    private val dm=app.getSystemService(DownloadManager::class.java)
    private val directory=File(app.filesDir,"verified-updates")
    private val verified=File(directory,"update.apk")
    private val ownCode:Long get()=app.packageManager.getPackageInfo(app.packageName,0).longVersionCode
    private var available:ReleaseAsset?=null
    private fun read(url:String,limit:Int):String{
        val c=URL(url).openConnection() as HttpURLConnection
        try{
            c.connectTimeout=12000;c.readTimeout=15000
            c.setRequestProperty("User-Agent","LumaOS/2.0 (github.com/2022Brave/LumaOS)")
            require(c.responseCode==200)
            return c.inputStream.bufferedReader().use{reader->
                val buf=CharArray(4096);val out=StringBuilder()
                while(true){val n=reader.read(buf);if(n<0)break;require(out.length+n<=limit);out.append(buf,0,n)}
                out.toString()
            }
        }finally{c.disconnect()}
    }
    suspend fun check():OtaState=withContext(Dispatchers.IO){
        if(prefs.contains("id")){
            val existing=pollInternal()
            if(existing.phase!="current")return@withContext existing
        }
        available=null
        val root=JSONObject(read("https://api.github.com/repos/2022Brave/LumaOS/releases/latest",500_000))
        require(!root.getBoolean("draft")&&!root.getBoolean("prerelease"))
        val tag=root.getString("tag_name");require(tag.startsWith("v"))
        val version=tag.removePrefix("v")
        val code=Regex("""(?m)^LumaOS versionCode: ([0-9]+)\s*$""").find(root.getString("body"))?.groupValues?.get(1)?.toLong()?:error("Missing release version code")
        val assets=root.getJSONArray("assets")
        var apk:JSONObject?=null;var checksum:JSONObject?=null
        for(i in 0 until assets.length()){
            val a=assets.getJSONObject(i)
            when(a.getString("name")){"LumaOS-$version.apk"->apk=a;"LumaOS-$version.apk.sha256"->checksum=a}
        }
        val a=requireNotNull(apk);val c=requireNotNull(checksum)
        val release=UpdatePolicy.asset(version,code,a.getString("browser_download_url"),c.getString("browser_download_url"),a.getLong("size"))
        if(!UpdatePolicy.newer(release,ownCode))return@withContext OtaState("current","No newer stable release.",version)
        available=release
        OtaState("available",if(BuildConfig.DEBUG)"Development build: installation disabled." else "Verified release metadata. Download when ready.",version)
    }
    suspend fun download():OtaState=withContext(Dispatchers.IO){
        require(!BuildConfig.DEBUG)
        if(prefs.contains("id"))return@withContext pollInternal()
        val a=requireNotNull(available);require(UpdatePolicy.newer(a,ownCode))
        val digest=UpdatePolicy.digest(read(a.checksumUrl,2048),a.version)
        val manager=requireNotNull(dm)
        val filename="LumaOS-${a.version}-${System.currentTimeMillis()}.apk"
        val request=DownloadManager.Request(Uri.parse(a.apkUrl))
            .setTitle("LumaOS ${a.version}").setDescription("Downloading signed update")
            .setMimeType("application/vnd.android.package-archive")
            .setNotificationVisibility(DownloadManager.Request.VISIBILITY_VISIBLE_NOTIFY_COMPLETED)
            .setAllowedOverMetered(true).setAllowedOverRoaming(false)
            .setDestinationInExternalFilesDir(app,Environment.DIRECTORY_DOWNLOADS,filename)
        val id=manager.enqueue(request)
        if(!prefs.edit().putLong("id",id).putString("version",a.version).putLong("code",a.code).putLong("size",a.size).putString("sha",digest).commit()){
            manager.remove(id);error("Cannot persist update")
        }
        OtaState("downloading","Waiting for Android DownloadManager.",a.version,null,totalBytes=a.size,transferStatus="Waiting to start")
    }
    suspend fun poll():OtaState=withContext(Dispatchers.IO){pollInternal()}
    private fun pollInternal():OtaState{
        if(!prefs.contains("id"))return if(available!=null)OtaState("available","Update available",available!!.version)else OtaState()
        val id=prefs.getLong("id",-1);val version=prefs.getString("version","").orEmpty()
        val code=prefs.getLong("code",0)
        if(code<=ownCode){clearInternal();return OtaState("current","Already installed.",version)}
        val manager=requireNotNull(dm)
        manager.query(DownloadManager.Query().setFilterById(id)).use{cursor->
            if(!cursor.moveToFirst()){clearInternal();return OtaState("error","Download record no longer available.",version)}
            fun col(name:String)=cursor.getColumnIndexOrThrow(name)
            val status=cursor.getInt(col(DownloadManager.COLUMN_STATUS))
            val bytes=cursor.getLong(col(DownloadManager.COLUMN_BYTES_DOWNLOADED_SO_FAR))
            val size=prefs.getLong("size",0)
            val total=cursor.getLong(col(DownloadManager.COLUMN_TOTAL_SIZE_BYTES))
            val received=bytes.coerceAtLeast(0)
            return when(status){
                DownloadManager.STATUS_SUCCESSFUL->OtaState("downloaded","Ready for security checks.",version,1f,size,size,"Complete")
                DownloadManager.STATUS_FAILED->{clearInternal();OtaState("error","Download failed. Check storage or connection.",version)}
                else->{
                    val stage=when(status){
                        DownloadManager.STATUS_PENDING->"Waiting to start"
                        DownloadManager.STATUS_PAUSED->"Waiting for network"
                        else->if(received==0L)"Connecting to server" else "Downloading"
                    }
                    OtaState("downloading","Android manages this background transfer.",version,
                        transferFraction(received,size,total),received,size.takeIf{it>0}?:total.coerceAtLeast(0),stage)
                }
            }
        }
    }
    private fun hash(bytes:ByteArray)=MessageDigest.getInstance("SHA-256").digest(bytes).joinToString(""){"%02x".format(it.toInt() and 255)}
    private fun signatures(info:android.content.pm.PackageInfo)=info.signingInfo?.apkContentsSigners?.map{hash(it.toByteArray())}?.toSet().orEmpty()
    private fun verify():File{
        require(!BuildConfig.DEBUG&&app.packageName==UpdatePolicy.PACKAGE)
        val id=prefs.getLong("id",-1);val version=prefs.getString("version","").orEmpty()
        val code=prefs.getLong("code",0);val size=prefs.getLong("size",0);val expected=prefs.getString("sha","").orEmpty()
        require(code>ownCode&&size in 1L..UpdatePolicy.MAX_APK_BYTES&&expected.matches(Regex("[0-9a-f]{64}")))
        require(pollInternal().phase=="downloaded")
        directory.mkdirs();verified.delete()
        val temp=File(directory,"checking.apk");temp.delete()
        try{
            val md=MessageDigest.getInstance("SHA-256");var count=0L
            val uri=requireNotNull(dm?.getUriForDownloadedFile(id))
            requireNotNull(app.contentResolver.openInputStream(uri)).use{input->
                temp.outputStream().use{out->
                    val buffer=ByteArray(65536)
                    while(true){val n=input.read(buffer);if(n<0)break;count+=n;require(count<=size);md.update(buffer,0,n);out.write(buffer,0,n)}
                }
            }
            require(count==size&&md.digest().joinToString(""){"%02x".format(it.toInt() and 255)}==expected)
            val pm=app.packageManager
            val info=requireNotNull(pm.getPackageArchiveInfo(temp.absolutePath,PackageManager.GET_SIGNING_CERTIFICATES))
            require(info.packageName==UpdatePolicy.PACKAGE&&info.longVersionCode==code&&info.versionName==version)
            val current=pm.getPackageInfo(app.packageName,PackageManager.GET_SIGNING_CERTIFICATES)
            val pins=setOf(UpdatePolicy.SIGNER)
            require(signatures(current)==pins&&signatures(info)==pins)
            require(temp.renameTo(verified))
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
        verified.delete();File(directory,"checking.apk").delete();prefs.edit().clear().commit();available=null
    }
}
