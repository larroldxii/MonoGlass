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
    @Synchronized fun save(c:Context,address:String,token:String){
        val base=origin(address)?:error("Enter an HTTPS origin, without a path")
        val p=prefs(c);if(token.isBlank()){require(base==server(c)&&configured(c)){"Enter a token for this server"};return}
        require(token.length<=8192&&token.none{it.isWhitespace()}){"Invalid token"}
        val cipher=Cipher.getInstance("AES/GCM/NoPadding");cipher.init(Cipher.ENCRYPT_MODE,key());val result=cipher.doFinal(token.toByteArray(Charsets.UTF_8))
        p.edit().clear().putString("server",base).putString("token",Base64.encodeToString(result,Base64.NO_WRAP)).putString("iv",Base64.encodeToString(cipher.iv,Base64.NO_WRAP)).apply()
    }
    @Synchronized fun clear(c:Context){prefs(c).edit().clear().apply()}
    private fun token(c:Context):String{
        val p=prefs(c);val encrypted=Base64.decode(p.getString("token",""),Base64.NO_WRAP);val iv=Base64.decode(p.getString("iv",""),Base64.NO_WRAP)
        val cipher=Cipher.getInstance("AES/GCM/NoPadding");cipher.init(Cipher.DECRYPT_MODE,key(),GCMParameterSpec(128,iv));return String(cipher.doFinal(encrypted),Charsets.UTF_8)
    }
    fun pending(c:Context,id:Int,layer:String):PendingIntent?{
        if(id<0)return null
        val i=Intent(c,HomeAssistantActivity::class.java).putExtra("widget",id).putExtra("layer",layer).setData(Uri.parse("monoglass://ha/$id/"+Uri.encode(layer)))
        return PendingIntent.getActivity(c,(id.toString()+layer).hashCode(),i,PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
    }
    fun sensor(l:CanvasLayer)=l.option in listOf("Temperature","Humidity","Sensor")
    fun needsRefresh(p:Preset)=p.layers.any{readable(it)}||Weather.locations(p).isNotEmpty()
    fun readable(l:CanvasLayer)=l.kind=="HA control" && !l.hidden && valid(l) && l.option !in listOf("Activate scene","Run script")
    fun service(l:CanvasLayer):Pair<String,String>?=when(l.option){
        "Light color","Brightness"->"light" to "turn_on";"Toggle light"->"light" to "toggle";"Toggle switch"->"switch" to "toggle";"Run script"->"script" to "turn_on";"Activate scene"->"scene" to "turn_on";else->null
    }
    fun valid(l:CanvasLayer):Boolean{
        val domain=if(sensor(l))"sensor" else service(l)?.first?:return false
        return l.value.matches(Regex(Regex.escape(domain)+"\\.[a-z0-9_]+"))
    }
    private data class Connection(val server:String,val token:String)
    @Synchronized private fun connection(c:Context)=Connection(origin(server(c))?:error("Configure Home Assistant first"),token(c))
    private fun open(auth:Connection,path:String):HttpsURLConnection{
        val conn=URI(auth.server+path).toURL().openConnection() as HttpsURLConnection
        conn.instanceFollowRedirects=false
        conn.connectTimeout=3500
        conn.readTimeout=5000
        conn.setRequestProperty("Authorization","Bearer "+auth.token)
        return conn
    }
    private fun request(auth:Connection,path:String,template:String?=null):String{
        val conn=open(auth,path)
        try{
            if(template!=null){
                conn.requestMethod="POST"
                conn.doOutput=true
                conn.setRequestProperty("Content-Type","application/json")
                conn.outputStream.use{it.write(JSONObject().put("template",template).toString().toByteArray())}
            }
            if(conn.responseCode in listOf(401,403))throw SecurityException()
            check(conn.responseCode==200)
            return conn.inputStream.bufferedReader().use{reader->
                val buf=CharArray(8192)
                val out=StringBuilder()
                while(true){
                    val n=reader.read(buf)
                    if(n<0)break
                    require(out.length+n<=8388608)
                    out.append(buf,0,n)
                }
                out.toString()
            }
        }finally{conn.disconnect()}
    }
    fun test(c:Context,address:String,entered:String):Boolean{
        val base=origin(address)?:return false
        val auth=if(entered.isBlank())connection(c).also{require(base==it.server)}
            else Connection(base,entered.also{require(it.length<=8192 && it.none(Char::isWhitespace))})
        return JSONObject(request(auth,"/api/")).has("message")
    }
    internal fun discover(c:Context):List<RoomEntity>{
        val auth=connection(c)
        val result=try{
            RoomEntity.parse(request(auth,"/api/template",RoomEntity.query))
        }catch(e:SecurityException){throw e}
        catch(e:Exception){RoomEntity.parse(request(auth,"/api/states"))}
        check(auth==connection(c))
        return result
    }
    data class Reading(val display:String,val percent:Int?,val time:Long)
    fun parseReading(raw:JSONObject,now:Long):Reading {
        val state=raw.getString("state").take(48)
        val a=raw.optJSONObject("attributes")
        val percent=a?.optInt("brightness",-1)?.takeIf{it in 0..255 && state=="on"}?.let{(it*100+127)/255}
        val unit=a?.optString("unit_of_measurement","")?.take(12).orEmpty()
        val display=when{
            state in listOf("unknown","unavailable")->"Unavailable"
            percent!=null->"On · $percent%"
            state=="off"->"Off"
            state=="on"->"On"
            else->(state+" "+unit).trim()
        }
        return Reading(display,percent,now)
    }
    fun reading(c:Context,l:CanvasLayer):Reading?{
        if(!readable(l))return null
        return prefs(c).getString("state/"+l.value,null)?.let{raw->runCatching{
            val o=JSONObject(raw)
            Reading(o.getString("label"),o.optInt("percent",-1).takeIf{it>=0},o.getLong("time"))
        }.getOrNull()}
    }
    fun status(c:Context,l:CanvasLayer):String{
        if(!valid(l))return "Set entity"
        if(!configured(c))return "Connect"
        if(!readable(l))return l.option
        val r=reading(c,l)?:return if(prefs(c).contains("error/"+l.value))"Check entity" else "Refresh"
        return if(prefs(c).contains("error/"+l.value)||System.currentTimeMillis()-r.time !in 0L..3600000L)"Stale · "+r.display else r.display
    }
    fun refresh(c:Context,l:CanvasLayer,force:Boolean=false):Boolean{
        if(!readable(l)||!configured(c))return false
        val old=reading(c,l)
        if(!force && old!=null && System.currentTimeMillis()-old.time in 0L..30000L)return true
        val auth=runCatching{connection(c)}.getOrNull()?:return false
        val result=runCatching{
            val conn=open(auth,"/api/states/"+l.value)
            try{
                check(conn.responseCode==200)
                val body=conn.inputStream.bufferedReader().use{reader->
                    val buffer=CharArray(4096);val text=StringBuilder()
                    while(true){val n=reader.read(buffer);if(n<0)break;require(text.length+n<=524288);text.append(buffer,0,n)}
                    text.toString()
                }
                val o=JSONObject(body)
                require(o.optString("entity_id")==l.value)
                parseReading(o,System.currentTimeMillis())
            }finally{conn.disconnect()}
        }
        synchronized(this){
            if(server(c)!=auth.server || !configured(c))return false
            val e=prefs(c).edit()
            result.onSuccess{r->
                e.putString("state/"+l.value,JSONObject().put("label",r.display).put("time",r.time).put("percent",r.percent?:-1).toString()).remove("error/"+l.value)
            }.onFailure{e.putBoolean("error/"+l.value,true)}
            e.apply()
        }
        return result.isSuccess
    }
    fun command(l:CanvasLayer,percent:Int?,rgb:List<Int>?=null):JSONObject{
        require(valid(l)&&service(l)!=null)
        val body=JSONObject().put("entity_id",l.value)
        if(l.option=="Light color"){
            require(rgb!=null && rgb.size==3 && rgb.all{it in 0..255})
            body.put("rgb_color",org.json.JSONArray(rgb))
        }
        if(l.option=="Brightness"||l.option=="Light color"){require(percent!=null && percent in 1..100);body.put("brightness_pct",percent)}
        return body
    }
    fun execute(c:Context,l:CanvasLayer,percent:Int?=null,expectedServer:String=server(c),rgb:List<Int>?=null){
        val (domain,service)=service(l)?:error("Unsupported action")
        val body=command(l,percent,rgb).toString().toByteArray(Charsets.UTF_8)
        val auth=connection(c)
        require(auth.server==expectedServer)
        val conn=open(auth,"/api/services/$domain/$service")
        try{
            conn.requestMethod="POST";conn.doOutput=true;conn.setRequestProperty("Content-Type","application/json")
            conn.setFixedLengthStreamingMode(body.size);conn.outputStream.use{it.write(body)}
            check(conn.responseCode in 200..299)
        }finally{conn.disconnect()}
    }
}

class HomeAssistantActivity:Activity(){
    override fun onCreate(savedInstanceState:Bundle?){super.onCreate(savedInstanceState);if(intent.getBooleanExtra("settings",false)){settings();return}
        val id=intent.getIntExtra("widget",-1);val layer=Store(this).widget(id)?.layers?.find{it.id==intent.getStringExtra("layer")&&!it.hidden&&it.action=="Home Assistant"}
        if(layer==null||!HomeAssistant.valid(layer)){Toast.makeText(this,"Configure a valid Home Assistant entity in the widget editor.",Toast.LENGTH_LONG).show();finish();return}
        if(!HomeAssistant.configured(this)){Toast.makeText(this,"Set your Home Assistant connection in MonoGlass first.",Toast.LENGTH_LONG).show();settings();return}
        if(id !in GlassWidget.ids(this)){finish();return}
        val expected=HomeAssistant.server(this)
        val box=LinearLayout(this).apply{orientation=LinearLayout.VERTICAL;setPadding(36,12,36,12)}
        val state=TextView(this).apply{text=HomeAssistant.status(this@HomeAssistantActivity,layer)}
        box.addView(state)
        var value=HomeAssistant.reading(this,layer)?.percent?.coerceIn(1,100)?:50
        var touched=false
        val color=layer.option=="Light color"
        val brightness=layer.option=="Brightness" || color
        val palette=listOf("Amber","Rose","Green","Sky","Blue","Violet","White")
        val colors=listOf(0xffaa44,0xff4060,0x36ef89,0x48caff,0x3650ff,0xb342ff,0xffffff)
        val choice=Spinner(this)
        if(color){
            val swatch=TextView(this).apply{height=(22*resources.displayMetrics.density).toInt()}
            choice.adapter=ArrayAdapter(this,android.R.layout.simple_spinner_dropdown_item,palette)
            choice.onItemSelectedListener=object:AdapterView.OnItemSelectedListener{
                override fun onItemSelected(parent:AdapterView<*>?,view:android.view.View?,position:Int,id:Long){
                    swatch.setBackgroundColor(colors[position] or android.graphics.Color.BLACK)
                }
                override fun onNothingSelected(parent:AdapterView<*>?){}
            }
            box.addView(choice);box.addView(swatch)
        }
        val slider=SeekBar(this)
        val label=TextView(this)
        if(brightness){
            slider.max=99;slider.progress=value-1
            label.text="Brightness · $value%"
            slider.setOnSeekBarChangeListener(object:SeekBar.OnSeekBarChangeListener{
                override fun onProgressChanged(bar:SeekBar?,v:Int,user:Boolean){
                    if(user)touched=true
                    value=v+1;label.text="Brightness · $value%"
                }
                override fun onStartTrackingTouch(bar:SeekBar?){touched=true}
                override fun onStopTrackingTouch(bar:SeekBar?){}
            })
            box.addView(label);box.addView(slider)
        }
        val readOnly=HomeAssistant.sensor(layer)
        val dialog=AlertDialog.Builder(this).setTitle(layer.label)
            .setMessage(layer.option+"\n"+layer.value+"\n"+expected).setView(ScrollView(this).apply{addView(box)})
            .setOnCancelListener{finish()}
        if(!readOnly)dialog.setNegativeButton("Cancel"){_,_->finish()}
        dialog.setPositiveButton(if(readOnly)"Done" else if(color)"Set color" else if(brightness)"Set brightness" else "Run"){_,_->
            if(readOnly)finish() else {
                val rgb=if(color)colors[choice.selectedItemPosition.coerceIn(colors.indices)].let{
                    listOf(android.graphics.Color.red(it),android.graphics.Color.green(it),android.graphics.Color.blue(it))
                }else null
                runAction(id,layer,if(brightness)value else null,expected,rgb)
            }
        }.show()
        if(HomeAssistant.readable(layer)){
            val executor=Executors.newSingleThreadExecutor()
            executor.execute{
                try{
                    val ok=HomeAssistant.refresh(applicationContext,layer,true)
                    runOnUiThread{
                        if(!isFinishing&&!isDestroyed){
                            state.text=HomeAssistant.status(this,layer)
                            if(brightness&&!touched)HomeAssistant.reading(this,layer)?.percent?.let{slider.progress=(it-1).coerceAtLeast(0)}
                            if(ok)runCatching{GlassWidget.render(this,id)}
                        }
                    }
                }finally{executor.shutdown()}
            }
        }
    }
    private fun runAction(id:Int,layer:CanvasLayer,percent:Int?,expected:String,rgb:List<Int>?){
        setContentView(ProgressBar(this))
        val executor=Executors.newSingleThreadExecutor()
        executor.execute{
            try{
                val result=runCatching{
                    val root=Store(this).widget(id)?:error("Removed")
                    check(id in GlassWidget.ids(this)&&StackEngine.resolve(this,id,root).index==0)
                    check(root.layers.any{it==layer})
                    HomeAssistant.execute(this,layer,percent,expected,rgb)
                }
                if(result.isSuccess)Weather.refreshOne(this,id,true)
                runOnUiThread{
                    Toast.makeText(this,if(result.isSuccess)"Command accepted" else "Command failed. Check the connection and entity.",Toast.LENGTH_LONG).show()
                    finish()
                }
            }finally{executor.shutdown()}
        }
    }
    private fun settings(){
        val scroll=ScrollView(this);val form=LinearLayout(this).apply{orientation=LinearLayout.VERTICAL;val pad=(20*resources.displayMetrics.density).toInt();setPadding(pad,pad,pad,pad)}
        fun title(t:String){form.addView(TextView(this).apply{text=t;textSize=16f;setPadding(0,8,0,8)})}
        title("Home Assistant connection")
        title("Use your HTTPS server address and a long-lived access token from your Home Assistant profile. The token stays encrypted on this device and is never included in widget exports.")
        val address=EditText(this).apply{hint="https://your-ha.example.com";setText(HomeAssistant.server(this@HomeAssistantActivity));inputType=InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_VARIATION_URI;setSingleLine(true)}
        val token=EditText(this).apply{hint=if(HomeAssistant.configured(this@HomeAssistantActivity))"Token saved · blank to keep" else "Long-lived access token";inputType=InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_VARIATION_PASSWORD;setSingleLine(true)}
        form.addView(address);form.addView(token)
        val result=TextView(this)
        form.addView(Button(this).apply{
            text="Test connection"
            setOnClickListener{
                val base=address.text.toString()
                val secret=token.text.toString()
                isEnabled=false
                result.text="Checking…"
                val worker=Executors.newSingleThreadExecutor()
                worker.execute{
                    val ok=runCatching{HomeAssistant.test(applicationContext,base,secret)}.getOrDefault(false)
                    worker.shutdown()
                    runOnUiThread{
                        if(!isDestroyed && !isFinishing){
                            isEnabled=true
                            result.text=if(base!=address.text.toString() || secret!=token.text.toString())"Connection changed. Test again."
                                else if(ok)"Connected · "+HomeAssistant.origin(base) else "Check the HTTPS address and token."
                        }
                    }
                }
            }
        })
        form.addView(result)
        form.addView(Button(this).apply{text="Save connection";setOnClickListener{runCatching{HomeAssistant.save(this@HomeAssistantActivity,address.text.toString(),token.text.toString())}.onSuccess{Weather.refreshAll(this@HomeAssistantActivity);Toast.makeText(this@HomeAssistantActivity,"Connection saved. Refreshing widgets.",Toast.LENGTH_SHORT).show();finish()}.onFailure{Toast.makeText(this@HomeAssistantActivity,"Enter a valid HTTPS origin and token.",Toast.LENGTH_LONG).show()}}})
        form.addView(Button(this).apply{text="Remove saved connection";setOnClickListener{HomeAssistant.clear(this@HomeAssistantActivity);Weather.refreshAll(this@HomeAssistantActivity);finish()}})
        form.addView(Button(this).apply{text="Back";setOnClickListener{finish()}})
        scroll.addView(form);setContentView(scroll)
    }
}
