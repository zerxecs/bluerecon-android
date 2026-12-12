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
                    val lines = buildList {
                        add("GATT DEVICE: ${g.device.address}")
                        add("Services discovered: ${g.services.size}")
                        g.services.forEachIndexed { index, service ->
                            add("")
                            add("SERVICE ${index + 1}: ${service.uuid}")
                            add("Type: ${if (service.type == android.bluetooth.BluetoothGattService.SERVICE_TYPE_PRIMARY) "PRIMARY" else "SECONDARY"}")
                            service.characteristics.forEachIndexed { cIndex, characteristic ->
                                val p = characteristic.properties
                                val flags = buildList {
                                    if (p and 0x01 != 0) add("BROADCAST")
                                    if (p and 0x02 != 0) add("READ")
                                    if (p and 0x04 != 0) add("WRITE_NO_RESPONSE")
                                    if (p and 0x08 != 0) add("WRITE")
                                    if (p and 0x10 != 0) add("NOTIFY")
                                    if (p and 0x20 != 0) add("INDICATE")
                                    if (p and 0x40 != 0) add("SIGNED_WRITE")
                                    if (p and 0x80 != 0) add("EXTENDED")
                                }.joinToString(", ").ifBlank { "No common properties" }
                                add("  CHARACTERISTIC ${cIndex + 1}: ${characteristic.uuid}")
                                add("    Properties: $flags")
                                add("    Permissions: ${permissionLabels(characteristic.permissions)}")
                                add("    Descriptors: ${characteristic.descriptors.size}")
                                characteristic.descriptors.forEach { descriptor ->
                                    add("      DESCRIPTOR: ${descriptor.uuid}")
                                    add("        Permissions: ${permissionLabels(descriptor.permissions)}")
                                }
                            }
                        }
                    }
                    onServices(lines)
                    onStatus("GATT inspection complete. Metadata only: no characteristic values were read or changed.")
                }
            })
        } catch (_: SecurityException) { onStatus("Bluetooth Connect permission not granted.") }
        catch (e: Exception) { onStatus(e.message ?: "GATT inspection failed.") }
    }

    private fun permissionLabels(value: Int): String = buildList {
        if (value and 0x01 != 0) add("READ")
        if (value and 0x02 != 0) add("READ_ENCRYPTED")
        if (value and 0x04 != 0) add("READ_ENCRYPTED_MITM")
        if (value and 0x10 != 0) add("WRITE")
        if (value and 0x20 != 0) add("WRITE_ENCRYPTED")
        if (value and 0x40 != 0) add("WRITE_ENCRYPTED_MITM")
        if (value and 0x80 != 0) add("WRITE_SIGNED")
        if (value and 0x100 != 0) add("WRITE_SIGNED_MITM")
    }.joinToString(", ").ifBlank { "Not specified" }

    @SuppressLint("MissingPermission")
    fun close() {
        try { gatt?.disconnect(); gatt?.close() } catch (_: Exception) { }
        gatt = null
    }
}
