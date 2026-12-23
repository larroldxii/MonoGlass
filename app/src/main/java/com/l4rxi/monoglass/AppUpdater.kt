package com.l4rxi.monoglass

import android.content.Context
import android.content.Intent
import android.content.pm.PackageInfo
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.core.content.FileProvider
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import org.json.JSONObject
import java.io.File
import java.net.URL
import javax.net.ssl.HttpsURLConnection
import java.security.MessageDigest

object AppUpdater {
    private const val API="https://api.github.com/repos/larroldxii/MonoGlass/releases/latest"
    private const val DOWNLOAD="https://github.com/larroldxii/MonoGlass/releases/download/"
    private const val MAX=150L*1024*1024
    data class Release(val tag:String,val code:Long,val notes:String,val url:String,val size:Long,val digest:String?)
    fun parse(json:JSONObject):Release {
        val tag=json.getString("tag_name")
        require(tag.matches(Regex("v[0-9]{1,3}\\.[0-9]{1,3}\\.[0-9]{1,9}"))){"Unsupported release version"}
        require(!json.optBoolean("draft")&&!json.optBoolean("prerelease"))
        val assets=json.getJSONArray("assets")
        require((0 until assets.length()).any{assets.getJSONObject(it).optString("name")=="signing-certificate-sha256.txt"}){"Latest release is not permanently signed"}
        val asset=(0 until assets.length()).map{assets.getJSONObject(it)}.firstOrNull{it.optString("name")=="MonoGlass.apk"}?:error("APK not found")
        val url=asset.getString("browser_download_url")
        require(url==DOWNLOAD+tag+"/MonoGlass.apk"){"Unexpected download location"}
        val size=asset.getLong("size");require(size in 1..MAX){"Invalid APK size"}
        val digest=asset.optString("digest").takeIf{it.matches(Regex("sha256:[a-fA-F0-9]{64}"))}?.substringAfter(':')?.lowercase()
        val declared=Regex("""(?m)^Android build ([1-9][0-9]{0,8})[.]""").find(json.optString("body"))?.groupValues?.get(1)?.toLong()
        val build=declared ?: (tag.substringAfterLast('.').toLong()+when {
            tag.startsWith("v0.6.") -> 200L
            tag.startsWith("v0.5.") -> 190L
            tag.startsWith("v0.4.") -> 189L
            tag.startsWith("v0.3.") -> 188L
            tag.startsWith("v0.2.") -> 182L
            tag.startsWith("v0.1.") -> 0L
            else -> error("Missing Android build number")
        })
        return Release(tag,build,json.optString("body").take(12000),url,size,digest)
    }
    private fun allowed(url:URL)=url.protocol=="https"&&url.userInfo==null&&(url.port==-1||url.port==443)&&url.host.lowercase() in setOf("api.github.com","github.com","release-assets.githubusercontent.com","objects.githubusercontent.com","github-releases.githubusercontent.com")
    private fun connect(start:String):HttpsURLConnection {
        var url=URL(start)
        repeat(6){
            require(allowed(url)){"Unexpected update server"}
            val c=url.openConnection() as HttpsURLConnection
            c.instanceFollowRedirects=false;c.connectTimeout=15000;c.readTimeout=30000;c.setRequestProperty("User-Agent","MonoGlass-Android");c.setRequestProperty("Accept",if(url.host=="api.github.com")"application/vnd.github+json" else "application/octet-stream")
            val status=c.responseCode
            if(status in listOf(301,302,303,307,308)){
                val next=c.getHeaderField("Location");c.disconnect();require(!next.isNullOrBlank());url=URL(url,next)
            }else{if(status!=200){c.disconnect();error("GitHub returned HTTP "+status)};return c}
        }
        error("Too many redirects")
    }
    suspend fun history():List<Pair<String,String>> = withContext(Dispatchers.IO){
        val c=connect(API.substringBeforeLast("/")+"?per_page=10")
        try{
            val data=java.io.ByteArrayOutputStream()
            c.inputStream.use{input->
                val buffer=ByteArray(8192)
                while(true){
                    val n=input.read(buffer)
                    if(n<0)break
                    require(data.size()+n<=2*1024*1024)
                    data.write(buffer,0,n)
                }
            }
            val array=org.json.JSONArray(data.toString("UTF-8"))
            (0 until array.length()).mapNotNull{i->
                val entry=array.getJSONObject(i)
                if(entry.optBoolean("draft") || entry.optBoolean("prerelease"))null
                else entry.getString("tag_name") to entry.optString("body").take(6000)
            }
        }finally{c.disconnect()}
    }
    suspend fun check():Release=withContext(Dispatchers.IO){
        val c=connect(API)
        try{val bytes=java.io.ByteArrayOutputStream();c.inputStream.use{input->val buf=ByteArray(8192);while(true){val n=input.read(buf);if(n<0)break;require(bytes.size()+n<=1024*1024){"Release response too large"};bytes.write(buf,0,n)}};parse(JSONObject(bytes.toString("UTF-8")))}finally{c.disconnect()}
    }
    @Suppress("DEPRECATION") private fun code(info:PackageInfo):Long=if(Build.VERSION.SDK_INT>=28)info.longVersionCode else info.versionCode.toLong()
    @Suppress("DEPRECATION") private fun flags()=if(Build.VERSION.SDK_INT>=28)PackageManager.GET_SIGNING_CERTIFICATES else PackageManager.GET_SIGNATURES
    @Suppress("DEPRECATION") private fun signers(info:PackageInfo):Set<String> {
        val signatures=if(Build.VERSION.SDK_INT>=28)info.signingInfo?.apkContentsSigners else info.signatures
        return signatures.orEmpty().map{hex(MessageDigest.getInstance("SHA-256").digest(it.toByteArray()))}.toSet()
    }
    private fun hex(bytes:ByteArray)=bytes.joinToString(""){"%02x".format(it.toInt() and 255)}
    fun installedCode(c:Context)=code(c.packageManager.getPackageInfo(c.packageName,0))
    fun installedName(c:Context)=c.packageManager.getPackageInfo(c.packageName,0).versionName.orEmpty()
    fun verify(c:Context,file:File,release:Release){
        val pm=c.packageManager
        val candidate=pm.getPackageArchiveInfo(file.absolutePath,flags())?:error("Invalid APK")
        val installed=pm.getPackageInfo(c.packageName,flags())
        require(candidate.packageName==c.packageName){"Wrong application package"}
        require(code(candidate)==release.code&&code(candidate)>code(installed)){"APK version mismatch"}
        val cert=signers(installed)
        require(cert.isNotEmpty()&&cert==signers(candidate)){"Signing key differs. No update installed."}
    }
    suspend fun download(c:Context,r:Release,progress:(Float)->Unit):File=withContext(Dispatchers.IO){
        require(r.code>installedCode(c)){"Already up to date"}
        val dir=File(c.cacheDir,"updates").apply{mkdirs()}
        val dest=File(dir,"MonoGlass-"+r.code+".apk");val temp=File(dir,"MonoGlass-"+r.code+".part")
        dir.listFiles()?.filter{it!=dest}?.forEach{it.delete()}
        dest.delete()
        val connection=connect(r.url)
        try{
            val hash=MessageDigest.getInstance("SHA-256");var total=0L;var last=0L
            connection.inputStream.use{input->temp.outputStream().use{out->val buf=ByteArray(65536);while(true){currentCoroutineContext().ensureActive();val n=input.read(buf);if(n<0)break;total+=n;require(total<=r.size&&total<=MAX){"Download exceeds expected size"};out.write(buf,0,n);hash.update(buf,0,n);if(total-last>=262144){last=total;progress(total.toFloat()/r.size)}}}}
            require(total==r.size){"Incomplete download"};if(r.digest!=null)require(hex(hash.digest())==r.digest){"APK checksum mismatch"}
            require(temp.renameTo(dest)){"Cannot save downloaded APK"}
            try{verify(c,dest,r)}catch(e:Exception){dest.delete();throw e}
            progress(1f);dest
        }finally{connection.disconnect();temp.delete()}
    }
    fun install(c:Context,file:File,r:Release){
        require(file.canonicalFile.parentFile==File(c.cacheDir,"updates").canonicalFile)
        verify(c,file,r)
        if(!c.packageManager.canRequestPackageInstalls()){
            c.startActivity(Intent(Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES,Uri.parse("package:"+c.packageName)))
            return
        }
        val uri=FileProvider.getUriForFile(c,c.packageName+".designs",file)
        c.startActivity(Intent(Intent.ACTION_VIEW).setDataAndType(uri,"application/vnd.android.package-archive").addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION))
    }
}
