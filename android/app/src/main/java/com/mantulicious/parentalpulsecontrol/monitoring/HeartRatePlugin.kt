package com.mantulicious.parentalpulsecontrol.monitoring

import android.Manifest
import android.os.Build
import com.getcapacitor.JSObject
import com.getcapacitor.PermissionState
import com.getcapacitor.Plugin
import com.getcapacitor.PluginCall
import com.getcapacitor.PluginMethod
import com.getcapacitor.annotation.CapacitorPlugin
import com.getcapacitor.annotation.Permission
import com.getcapacitor.annotation.PermissionCallback

@CapacitorPlugin(
    name = "HeartRate",
    permissions = [
        Permission(
            alias = "bluetooth",
            strings = [Manifest.permission.BLUETOOTH_SCAN, Manifest.permission.BLUETOOTH_CONNECT],
        ),
        Permission(alias = "location", strings = [Manifest.permission.ACCESS_FINE_LOCATION]),
        Permission(alias = "notifications", strings = [Manifest.permission.POST_NOTIFICATIONS]),
    ],
)
class HeartRatePlugin : Plugin() {
    private var scanner: BleScanner? = null
    private val forward: (String, JSObject) -> Unit = { event, data -> notifyListeners(event, data) }

    override fun load() {
        HeartRateService.onEvent = forward
    }

    override fun handleOnDestroy() {
        // A replaced activity can be destroyed after the new one has loaded; leave the new one's listener alone.
        if (HeartRateService.onEvent === forward) HeartRateService.onEvent = null
        scanner?.stop()
    }

    // Android 14+ needs a Bluetooth permission for a connectedDevice service, even in demo mode.
    private fun requiredAliases(): List<String> = buildList {
        add(if (Build.VERSION.SDK_INT >= 31) "bluetooth" else "location")
        if (Build.VERSION.SDK_INT >= 33) add("notifications")
    }

    private fun missingAliases() = requiredAliases().filter { getPermissionState(it) != PermissionState.GRANTED }

    private fun withPermissions(call: PluginCall, action: (PluginCall) -> Unit) {
        val missing = missingAliases()
        if (missing.isEmpty()) action(call)
        else requestPermissionForAliases(missing.toTypedArray(), call, "permissionsResult")
    }

    @PermissionCallback
    private fun permissionsResult(call: PluginCall) {
        if (missingAliases().isNotEmpty()) {
            call.reject("Allow Nearby devices (or Location) and Notifications in Android settings.")
        } else if (call.methodName == "scanDevices") {
            scan(call)
        } else {
            begin(call)
        }
    }

    @PluginMethod
    fun startMonitoring(call: PluginCall) = withPermissions(call, ::begin)

    private fun begin(call: PluginCall) {
        val maxBpm = call.getInt("maxBpm") ?: 0
        val margin = call.getInt("warningMargin") ?: 0
        val demo = call.getBoolean("demoMode") ?: false
        val deviceId = call.getString("deviceId")
        if (!WarningEngine.isValid(maxBpm, margin)) return call.reject("Max BPM must be 60-250 and margin 20 or 30.")
        if (!demo && (deviceId == null || !android.bluetooth.BluetoothAdapter.checkBluetoothAddress(deviceId))) {
            return call.reject("Select a sensor first.")
        }
        scanner?.stop()
        HeartRateService.start(context, maxBpm, margin, demo, deviceId)
        call.resolve()
    }

    @PluginMethod
    fun stopMonitoring(call: PluginCall) {
        HeartRateService.stop(context)
        call.resolve()
    }

    @PluginMethod
    fun updateConfig(call: PluginCall) {
        val maxBpm = call.getInt("maxBpm") ?: 0
        val margin = call.getInt("warningMargin") ?: 0
        if (!WarningEngine.isValid(maxBpm, margin)) return call.reject("Max BPM must be 60-250 and margin 20 or 30.")
        activity.runOnUiThread {
            HeartRateService.updateConfig(maxBpm, margin)
            call.resolve()
        }
    }

    @PluginMethod
    fun getStatus(call: PluginCall) {
        activity.runOnUiThread { call.resolve(HeartRateService.status()) }
    }

    @PluginMethod
    fun scanDevices(call: PluginCall) = withPermissions(call, ::scan)

    private fun scan(call: PluginCall) {
        val active = scanner ?: BleScanner(context) { id, name ->
            notifyListeners("deviceFound", JSObject().put("deviceId", id).put("name", name))
        }.also { scanner = it }
        if (active.start()) call.resolve() else call.reject("Turn on Bluetooth first.")
    }

    @PluginMethod
    fun stopScan(call: PluginCall) {
        scanner?.stop()
        call.resolve()
    }
}
