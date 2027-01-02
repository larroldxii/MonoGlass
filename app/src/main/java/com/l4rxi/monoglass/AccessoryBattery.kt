package com.l4rxi.monoglass

import android.Manifest
import android.annotation.SuppressLint
import android.bluetooth.*
import android.content.Context
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Column
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.platform.LocalContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.util.UUID
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit

@SuppressLint("MissingPermission")
internal object AccessoryBattery {
    private val service = UUID.fromString("0000180f-0000-1000-8000-00805f9b34fb")
    private val level = UUID.fromString("00002a19-0000-1000-8000-00805f9b34fb")
    private fun prefs(c:Context) = c.getSharedPreferences("accessory",0)
    fun allowed(c:Context) = Build.VERSION.SDK_INT < 31 ||
        c.checkSelfPermission(Manifest.permission.BLUETOOTH_CONNECT)==0

    fun devices(c:Context):List<Pair<String,String>> {
        if (!allowed(c)) return emptyList()
        return runCatching {
            c.getSystemService(BluetoothManager::class.java)?.adapter?.bondedDevices.orEmpty()
                .filter { it.type != BluetoothDevice.DEVICE_TYPE_CLASSIC }
                .map { it.address to (it.name ?: "Accessory") }.sortedBy { it.second }
        }.getOrDefault(emptyList())
    }

    fun select(c:Context,address:String?) {
        prefs(c).edit().clear().putString("address",address).apply()
    }

    /** The last reading of the chosen accessory, while it is recent enough to trust. */
    fun level(c:Context):Int? {
        val state=prefs(c)
        if (!state.contains("address") || !allowed(c)) return null
        return state.getInt("level",-1).takeIf {
            it in 0..100 && System.currentTimeMillis()-state.getLong("read",0) in 0..3600000L
        }
    }

    @SuppressLint("MissingPermission")
    fun audio(c:Context):Boolean = allowed(c) && runCatching {
        val address=prefs(c).getString("address",null)
        c.getSystemService(BluetoothManager::class.java)?.adapter?.bondedDevices?.find { it.address==address }
            ?.bluetoothClass?.majorDeviceClass==BluetoothClass.Device.Major.AUDIO_VIDEO
    }.getOrDefault(false)

    fun label(c:Context):String {
        val state=prefs(c)
        if (!state.contains("address")) return "Choose accessory"
        if (!allowed(c)) return "Allow Bluetooth"
        return level(c)?.let { "$it%" } ?: "Unavailable"
    }

    // Called on a worker thread for the user's selected paired accessory only.
    @Synchronized fun refresh(c:Context) {
        val address=prefs(c).getString("address",null) ?: return
        if (!allowed(c)) return
        val done=CountDownLatch(1)
        var result=-1
        val callback=object:BluetoothGattCallback() {
            override fun onConnectionStateChange(gatt:BluetoothGatt,status:Int,newState:Int) {
                if (status!=BluetoothGatt.GATT_SUCCESS || newState!=BluetoothProfile.STATE_CONNECTED ||
                    !runCatching { gatt.discoverServices() }.getOrDefault(false)) done.countDown()
            }
            override fun onServicesDiscovered(gatt:BluetoothGatt,status:Int) {
                val started=runCatching {
                    val battery=gatt.getService(service)?.getCharacteristic(level)
                    status==BluetoothGatt.GATT_SUCCESS && battery!=null && gatt.readCharacteristic(battery)
                }.getOrDefault(false)
                if (!started) done.countDown()
            }
            @Deprecated("Callback for Android 12 and earlier")
            override fun onCharacteristicRead(gatt:BluetoothGatt,ch:BluetoothGattCharacteristic,status:Int) {
                @Suppress("DEPRECATION")
                finish(ch.value,status)
            }
            override fun onCharacteristicRead(gatt:BluetoothGatt,ch:BluetoothGattCharacteristic,value:ByteArray,status:Int) {
                finish(value,status)
            }
            private fun finish(value:ByteArray?,status:Int) {
                if (status==BluetoothGatt.GATT_SUCCESS) result=value?.firstOrNull()?.toInt() ?: -1
                done.countDown()
            }
        }
        val gatt=runCatching {
            val device=c.getSystemService(BluetoothManager::class.java)?.adapter?.bondedDevices
                ?.find { it.address==address }
            device?.connectGatt(c.applicationContext,false,callback,BluetoothDevice.TRANSPORT_LE)
        }.getOrNull() ?: return
        try {
            if (done.await(8,TimeUnit.SECONDS) && result in 0..100 && prefs(c).getString("address",null)==address) {
                prefs(c).edit().putInt("level",result).putLong("read",System.currentTimeMillis()).apply()
            }
        } finally {
            runCatching { gatt.close() }
        }
    }
}

@Composable internal fun AccessoryPicker() {
    val c=LocalContext.current
    val scope=rememberCoroutineScope()
    var devices by remember { mutableStateOf(AccessoryBattery.devices(c)) }
    var status by remember { mutableStateOf(AccessoryBattery.label(c)) }
    var busy by remember { mutableStateOf(false) }
    val permission=rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) {
        devices=AccessoryBattery.devices(c)
        status=if (it) "Choose a paired accessory" else "Nearby devices access denied"
    }
    Column {
        Text("Bluetooth battery · $status")
        Text("Choose one paired Bluetooth LE device with Battery Service for all battery indicators. Readings expire after one hour.",style=MaterialTheme.typography.bodySmall)
        TextButton(enabled=!busy,onClick={
            if (!AccessoryBattery.allowed(c)) permission.launch(Manifest.permission.BLUETOOTH_CONNECT)
            else {
                devices=AccessoryBattery.devices(c)
                status=if(devices.isEmpty()) "No paired LE devices" else "Select a device"
            }
        }) { Text("List paired devices") }
        devices.forEach { (address,name) ->
            TextButton(enabled=!busy,onClick={
                AccessoryBattery.select(c,address)
                busy=true
                status="Reading…"
                scope.launch {
                    withContext(Dispatchers.IO) { AccessoryBattery.refresh(c) }
                    status=AccessoryBattery.label(c)
                    busy=false
                    GlassWidget.renderAll(c)
                }
            }) { Text(name+" · "+address.takeLast(5)) }
        }
        TextButton(enabled=!busy,onClick={
            AccessoryBattery.select(c,null)
            status=AccessoryBattery.label(c)
            GlassWidget.renderAll(c)
        }) { Text("Disconnect accessory") }
    }
}
