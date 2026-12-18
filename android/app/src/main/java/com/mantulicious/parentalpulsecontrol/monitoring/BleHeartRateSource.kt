package com.mantulicious.parentalpulsecontrol.monitoring

import android.annotation.SuppressLint
import android.bluetooth.*
import android.bluetooth.le.ScanCallback
import android.bluetooth.le.ScanFilter
import android.bluetooth.le.ScanResult
import android.bluetooth.le.ScanSettings
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.os.ParcelUuid
import java.util.UUID

interface HeartRateListener {
    fun onBpm(bpm: Int)
    fun onConnection(state: String) // connecting | connected | disconnected
    fun onError(message: String)
}

interface HeartRateSource {
    fun start()
    fun stop()
}

private fun uuid16(id: String) = UUID.fromString("0000$id-0000-1000-8000-00805f9b34fb")
private val HR_SERVICE = uuid16("180d")
private val HR_MEASUREMENT = uuid16("2a37")
private val CCCD = uuid16("2902")

/** Heart Rate Measurement (0x2A37). Returns null for truncated packets and for 0 (no contact). */
fun parseHeartRate(data: ByteArray): Int? {
    if (data.size < 2) return null
    val wide = data[0].toInt() and 1 == 1
    if (wide && data.size < 3) return null
    var bpm = data[1].toInt() and 0xFF
    if (wide) bpm = bpm or ((data[2].toInt() and 0xFF) shl 8)
    return bpm.takeIf { it > 0 }
}

/** Permissions are checked by HeartRatePlugin before anything here runs. */
@SuppressLint("MissingPermission")
class BleHeartRateSource(
    private val context: Context,
    private val deviceId: String,
    private val listener: HeartRateListener,
) : HeartRateSource {
    private val main = Handler(Looper.getMainLooper())
    private val adapter = context.getSystemService(BluetoothManager::class.java).adapter
    private var gatt: BluetoothGatt? = null
    private var active = false
    private val reconnect = Runnable { connect() }

    // Turning Bluetooth off does not reliably produce a GATT callback.
    private val adapterReceiver = object : BroadcastReceiver() {
        override fun onReceive(c: Context, intent: Intent) {
            if (intent.getIntExtra(BluetoothAdapter.EXTRA_STATE, 0) == BluetoothAdapter.STATE_TURNING_OFF) {
                listener.onError("Bluetooth was turned off.")
                dropAndRetry()
            }
        }
    }

    override fun start() {
        active = true
        val filter = IntentFilter(BluetoothAdapter.ACTION_STATE_CHANGED)
        if (Build.VERSION.SDK_INT >= 33) {
            context.registerReceiver(adapterReceiver, filter, Context.RECEIVER_NOT_EXPORTED)
        } else {
            context.registerReceiver(adapterReceiver, filter)
        }
        connect()
    }

    override fun stop() {
        if (!active) return
        active = false
        main.removeCallbacks(reconnect)
        context.unregisterReceiver(adapterReceiver)
        close()
    }

    private fun connect() {
        if (!active) return
        close()
        if (adapter == null || !adapter.isEnabled) {
            listener.onError("Turn on Bluetooth to connect the sensor.")
            main.postDelayed(reconnect, 5000)
            return
        }
        listener.onConnection("connecting")
        gatt = adapter.getRemoteDevice(deviceId)
            .connectGatt(context, false, callback, BluetoothDevice.TRANSPORT_LE)
    }

    private fun close() {
        gatt?.disconnect()
        gatt?.close()
        gatt = null
    }

    private fun dropAndRetry() {
        close()
        listener.onConnection("disconnected")
        main.removeCallbacks(reconnect)
        if (active) main.postDelayed(reconnect, 5000)
    }

    /** GATT callbacks arrive on a binder thread; hop to main and ignore closed connections. */
    private fun onMain(source: BluetoothGatt, block: () -> Unit) {
        main.post { if (active && source === gatt) block() }
    }

    private val callback = object : BluetoothGattCallback() {
        override fun onConnectionStateChange(g: BluetoothGatt, status: Int, newState: Int) = onMain(g) {
            if (status == BluetoothGatt.GATT_SUCCESS && newState == BluetoothProfile.STATE_CONNECTED) {
                g.discoverServices()
            } else {
                dropAndRetry()
            }
        }

        override fun onServicesDiscovered(g: BluetoothGatt, status: Int) = onMain(g) {
            val characteristic = g.getService(HR_SERVICE)?.getCharacteristic(HR_MEASUREMENT)
            val descriptor = characteristic?.getDescriptor(CCCD)
            if (characteristic == null || descriptor == null) {
                listener.onError("This device has no Heart Rate measurement service.")
                dropAndRetry()
                return@onMain
            }
            g.setCharacteristicNotification(characteristic, true)
            val enable = BluetoothGattDescriptor.ENABLE_NOTIFICATION_VALUE
            if (Build.VERSION.SDK_INT >= 33) {
                g.writeDescriptor(descriptor, enable)
            } else {
                @Suppress("DEPRECATION")
                run { descriptor.value = enable; g.writeDescriptor(descriptor) }
            }
        }

        override fun onDescriptorWrite(g: BluetoothGatt, d: BluetoothGattDescriptor, status: Int) = onMain(g) {
            if (status == BluetoothGatt.GATT_SUCCESS) {
                listener.onConnection("connected")
            } else {
                listener.onError("Could not subscribe to the sensor.")
                dropAndRetry()
            }
        }

        override fun onCharacteristicChanged(g: BluetoothGatt, c: BluetoothGattCharacteristic, value: ByteArray) =
            receive(g, value)

        @Deprecated("Called instead of the above below Android 13")
        @Suppress("DEPRECATION")
        override fun onCharacteristicChanged(g: BluetoothGatt, c: BluetoothGattCharacteristic) {
            if (Build.VERSION.SDK_INT < 33) receive(g, c.value)
        }

        private fun receive(g: BluetoothGatt, value: ByteArray) {
            val bpm = parseHeartRate(value) ?: return
            onMain(g) { listener.onBpm(bpm) }
        }
    }
}

/** Lists devices advertising the Heart Rate service for 15 s. */
@SuppressLint("MissingPermission")
class BleScanner(context: Context, private val onFound: (String, String) -> Unit) {
    private val main = Handler(Looper.getMainLooper())
    private val adapter = context.getSystemService(BluetoothManager::class.java).adapter
    private val seen = mutableSetOf<String>()
    private val timeout = Runnable { stop() }

    private val callback = object : ScanCallback() {
        override fun onScanResult(callbackType: Int, result: ScanResult) {
            val address = result.device.address
            if (seen.add(address)) onFound(address, result.scanRecord?.deviceName ?: "Unnamed sensor")
        }
    }

    /** Returns false if Bluetooth is off. */
    fun start(): Boolean {
        stop()
        val scanner = adapter?.takeIf { it.isEnabled }?.bluetoothLeScanner ?: return false
        seen.clear()
        // shortcut: filters on advertised 0x180D; drop the filter if the Magene does not advertise it.
        val filter = ScanFilter.Builder().setServiceUuid(ParcelUuid(HR_SERVICE)).build()
        val settings = ScanSettings.Builder().setScanMode(ScanSettings.SCAN_MODE_LOW_LATENCY).build()
        scanner.startScan(listOf(filter), settings, callback)
        main.postDelayed(timeout, 15000)
        return true
    }

    fun stop() {
        main.removeCallbacks(timeout)
        adapter?.takeIf { it.isEnabled }?.bluetoothLeScanner?.stopScan(callback)
    }
}
