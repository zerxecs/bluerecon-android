package com.zerxecs.bluerecon

import android.annotation.SuppressLint
import android.bluetooth.BluetoothAdapter
import android.bluetooth.BluetoothManager
import android.bluetooth.le.ScanCallback
import android.bluetooth.le.ScanResult
import android.content.Context

class BleScanner(context: Context, private val onDevice: (ScanDevice) -> Unit, private val onError: (String) -> Unit) {
    private val adapter: BluetoothAdapter? =
        (context.getSystemService(Context.BLUETOOTH_SERVICE) as BluetoothManager).adapter
    private val scanner get() = adapter?.bluetoothLeScanner
    private var scanning = false

    private val callback = object : ScanCallback() {
        override fun onScanResult(callbackType: Int, result: ScanResult) {
            val record = result.scanRecord
            val device = result.device
            val name = record?.deviceName ?: runCatching { device.name }.getOrNull() ?: "Unknown device"
            val uuids = record?.serviceUuids?.map { it.toString() }.orEmpty()
            onDevice(ScanDevice(name, device.address ?: "Unavailable", result.rssi, uuids))
        }
        override fun onScanFailed(errorCode: Int) {
            scanning = false
            onError("BLE scan failed (code $errorCode). Check Bluetooth and permissions.")
        }
    }

    @SuppressLint("MissingPermission")
    fun start() {
        if (scanning) return
        val bleScanner = scanner
        if (adapter == null || bleScanner == null) {
            onError("Bluetooth adapter unavailable. Enable Bluetooth and try again.")
            return
        }
        try { bleScanner.startScan(callback); scanning = true }
        catch (e: SecurityException) { onError("Bluetooth permission not granted.") }
        catch (e: Exception) { onError(e.message ?: "Unable to start scan.") }
    }

    @SuppressLint("MissingPermission")
    fun stop() {
        if (!scanning) return
        try { scanner?.stopScan(callback) } catch (_: Exception) { }
        scanning = false
    }
}
