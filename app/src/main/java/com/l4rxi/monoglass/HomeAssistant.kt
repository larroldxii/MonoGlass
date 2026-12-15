package com.l4rxi.monoglass

import android.app.Activity
import android.app.AlertDialog
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.text.InputType
import android.util.Base64
import android.widget.*
import java.net.URI
import javax.net.ssl.HttpsURLConnection
import java.security.KeyStore
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec
import org.json.JSONObject
import java.util.concurrent.Executors

object HomeAssistant {
    private const val KEY="monoglass-ha-v1"
    private fun prefs(c:Context)=c.getSharedPreferences("home_assistant_private",Context.MODE_PRIVATE)
    private fun key():SecretKey {
        val store=KeyStore.getInstance("AndroidKeyStore").apply{load(null)}
        (store.getKey(KEY,null) as? SecretKey)?.let{return it}
        return KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES,"AndroidKeyStore").apply{init(KeyGenParameterSpec.Builder(KEY,KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT).setBlockModes(KeyProperties.BLOCK_MODE_GCM).setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE).build())}.generateKey()
    }
    fun origin(input:String):String?=runCatching{
        val u=URI(input.trim());require(u.scheme.equals("https",true)&&!u.host.isNullOrBlank()&&u.userInfo==null&&u.query==null&&u.fragment==null&&(u.path.isNullOrEmpty()||u.path=="/"))
        URI("https",null,u.host,u.port,null,null,null).toString()
    }.getOrNull()
    fun server(c:Context)=prefs(c).getString("server","").orEmpty()
    fun configured(c:Context)=server(c).isNotEmpty()&&prefs(c).contains("token")
    fun save(c:Context,address:String,token:String){
        val base=origin(address)?:error("Enter an HTTPS origin, without a path")
        val p=prefs(c);if(token.isBlank()){require(base==server(c)&&configured(c)){"Enter a token for this server"};return}
        require(token.length<=8192&&token.none{it.isWhitespace()}){"Invalid token"}
        val cipher=Cipher.getInstance("AES/GCM/NoPadding");cipher.init(Cipher.ENCRYPT_MODE,key());val result=cipher.doFinal(token.toByteArray(Charsets.UTF_8))
        p.edit().putString("server",base).putString("token",Base64.encodeToString(result,Base64.NO_WRAP)).putString("iv",Base64.encodeToString(cipher.iv,Base64.NO_WRAP)).apply()
    }
    fun clear(c:Context){prefs(c).edit().clear().apply()}
    private fun token(c:Context):String{
        val p=prefs(c);val encrypted=Base64.decode(p.getString("token",""),Base64.NO_WRAP);val iv=Base64.decode(p.getString("iv",""),Base64.NO_WRAP)
        val cipher=Cipher.getInstance("AES/GCM/NoPadding");cipher.init(Cipher.DECRYPT_MODE,key(),GCMParameterSpec(128,iv));return String(cipher.doFinal(encrypted),Charsets.UTF_8)
    }
    fun pending(c:Context,id:Int,layer:String):PendingIntent?{
        if(id<0)return null
        val i=Intent(c,HomeAssistantActivity::class.java).putExtra("widget",id).putExtra("layer",layer).setData(Uri.parse("monoglass://ha/$id/"+Uri.encode(layer)))
        return PendingIntent.getActivity(c,(id.toString()+layer).hashCode(),i,PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
    }
    fun service(l:CanvasLayer):Pair<String,String>?=when(l.option){
        "Toggle light"->"light" to "toggle";"Toggle switch"->"switch" to "toggle";"Run script"->"script" to "turn_on";"Activate scene"->"scene" to "turn_on";else->null
    }
    fun valid(l:CanvasLayer):Boolean{
        val domain=service(l)?.first?:return false
        return l.value.matches(Regex(Regex.escape(domain)+"\\.[a-z0-9_]+"))
    }
    fun execute(c:Context,l:CanvasLayer){
        val (domain,service)=service(l)?:error("Unsupported action");require(valid(l))
        val base=origin(server(c))?:error("Configure Home Assistant first")
        val conn=URI("$base/api/services/$domain/$service").toURL().openConnection() as HttpsURLConnection
        conn.instanceFollowRedirects=false;conn.connectTimeout=6000;conn.readTimeout=10000;conn.requestMethod="POST";conn.doOutput=true;conn.setRequestProperty("Authorization","Bearer "+token(c));conn.setRequestProperty("Content-Type","application/json")
        try{val body=JSONObject().put("entity_id",l.value).toString().toByteArray(Charsets.UTF_8);conn.setFixedLengthStreamingMode(body.size);conn.outputStream.use{it.write(body)};val status=conn.responseCode;check(status in 200..299){"Home Assistant returned HTTP $status"}}finally{conn.disconnect()}
    }
}

class HomeAssistantActivity:Activity(){
    override fun onCreate(savedInstanceState:Bundle?){super.onCreate(savedInstanceState);if(intent.getBooleanExtra("settings",false)){settings();return}
        val id=intent.getIntExtra("widget",-1);val layer=Store(this).widget(id)?.layers?.find{it.id==intent.getStringExtra("layer")&&!it.hidden&&it.action=="Home Assistant"}
        if(layer==null||!HomeAssistant.valid(layer)){Toast.makeText(this,"Configure a valid Home Assistant entity in the widget editor.",Toast.LENGTH_LONG).show();finish();return}
        if(!HomeAssistant.configured(this)){Toast.makeText(this,"Set your Home Assistant connection in MonoGlass first.",Toast.LENGTH_LONG).show();settings();return}
        AlertDialog.Builder(this).setTitle("Home Assistant").setMessage(layer.option+"\n"+layer.value+"\n"+HomeAssistant.server(this)).setNegativeButton("Cancel"){_,_->finish()}.setOnCancelListener{finish()}.setPositiveButton("Run"){_,_->runAction(layer)}.show()
    }
    private fun runAction(layer:CanvasLayer){
        val progress=ProgressBar(this);setContentView(progress)
        val executor=Executors.newSingleThreadExecutor()
        executor.execute{try{val result=runCatching{HomeAssistant.execute(this,layer)};runOnUiThread{Toast.makeText(this,if(result.isSuccess)"Command accepted" else "Command failed. Check server, token and entity.",Toast.LENGTH_LONG).show();finish()}}finally{executor.shutdown()}}
    }
    private fun settings(){
        val scroll=ScrollView(this);val form=LinearLayout(this).apply{orientation=LinearLayout.VERTICAL;val pad=(20*resources.displayMetrics.density).toInt();setPadding(pad,pad,pad,pad)}
        fun title(t:String){form.addView(TextView(this).apply{text=t;textSize=16f;setPadding(0,8,0,8)})}
        title("Home Assistant connection")
        title("Use your HTTPS server address and a long-lived access token from your Home Assistant profile. The token stays encrypted on this device and is never included in widget exports.")
        val address=EditText(this).apply{hint="https://your-ha.example.com";setText(HomeAssistant.server(this@HomeAssistantActivity));inputType=InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_VARIATION_URI;setSingleLine(true)}
        val token=EditText(this).apply{hint=if(HomeAssistant.configured(this@HomeAssistantActivity))"Token saved · blank to keep" else "Long-lived access token";inputType=InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_VARIATION_PASSWORD;setSingleLine(true)}
        form.addView(address);form.addView(token)
        form.addView(Button(this).apply{text="Save connection";setOnClickListener{runCatching{HomeAssistant.save(this@HomeAssistantActivity,address.text.toString(),token.text.toString())}.onSuccess{Toast.makeText(this@HomeAssistantActivity,"Connection saved (not tested)",Toast.LENGTH_SHORT).show();finish()}.onFailure{Toast.makeText(this@HomeAssistantActivity,"Enter a valid HTTPS origin and token.",Toast.LENGTH_LONG).show()}}})
        form.addView(Button(this).apply{text="Remove saved connection";setOnClickListener{HomeAssistant.clear(this@HomeAssistantActivity);finish()}})
        form.addView(Button(this).apply{text="Back";setOnClickListener{finish()}})
        scroll.addView(form);setContentView(scroll)
    }
}
