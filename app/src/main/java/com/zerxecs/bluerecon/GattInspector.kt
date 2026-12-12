package com.zerxecs.bluerecon

import android.annotation.SuppressLint
import android.bluetooth.BluetoothDevice
import android.bluetooth.BluetoothGatt
import android.bluetooth.BluetoothGattCallback
import android.bluetooth.BluetoothProfile
import android.content.Context

class GattInspector(
    private val context: Context,
    private val onStatus: (String) -> Unit,
    private val onServices: (List<String>) -> Unit
) {
    private var gatt: BluetoothGatt? = null

    @SuppressLint("MissingPermission")
    fun inspect(device: BluetoothDevice) {
        close()
        onStatus("Connecting to ${device.address}…")
        try {
            gatt = device.connectGatt(context, false, object : BluetoothGattCallback() {
                override fun onConnectionStateChange(g: BluetoothGatt, status: Int, newState: Int) {
                    if (status != BluetoothGatt.GATT_SUCCESS) {
                        onStatus("GATT connection failed (status $status).")
                        g.close()
                        return
                    }
                    if (newState == BluetoothProfile.STATE_CONNECTED) {
                        onStatus("Connected. Discovering services…")
                        g.discoverServices()
                    } else if (newState == BluetoothProfile.STATE_DISCONNECTED) {
                        onStatus("Disconnected.")
                        g.close()
                    }
                }
                override fun onServicesDiscovered(g: BluetoothGatt, status: Int) {
                    if (status != BluetoothGatt.GATT_SUCCESS) {
                        onStatus("Service discovery failed (status $status).")
                        return
                    }
                    val lines = g.services.flatMap { service ->
                        buildList {
                            add("Service: ${service.uuid}")
                            service.characteristics.forEach { characteristic ->
                                val p = characteristic.properties
                                val flags = buildList {
                                    if (p and 0x02 != 0) add("READ")
                                    if (p and 0x04 != 0) add("WRITE_NO_RESPONSE")
                                    if (p and 0x08 != 0) add("WRITE")
                                    if (p and 0x10 != 0) add("NOTIFY")
                                    if (p and 0x20 != 0) add("INDICATE")
                                }.joinToString(", ").ifBlank { "No common properties" }
                                add("  Characteristic: ${characteristic.uuid} [$flags]")
                            }
                        }
                    }
                    onServices(lines)
                    onStatus("Service discovery complete. No characteristic values were read or changed.")
                }
            })
        } catch (_: SecurityException) { onStatus("Bluetooth Connect permission not granted.") }
        catch (e: Exception) { onStatus(e.message ?: "GATT inspection failed.") }
    }

    @SuppressLint("MissingPermission")
    fun close() {
        try { gatt?.disconnect(); gatt?.close() } catch (_: Exception) { }
        gatt = null
    }
}
