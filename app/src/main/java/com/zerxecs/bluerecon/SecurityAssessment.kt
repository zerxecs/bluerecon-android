package com.zerxecs.bluerecon

import android.annotation.SuppressLint
import android.bluetooth.BluetoothDevice
import android.bluetooth.BluetoothManager
import android.content.Context

object SecurityAssessment {
    @SuppressLint("MissingPermission")
    fun buildReport(context: Context, address: String, gattLines: List<String>): List<String> {
        val report = mutableListOf<String>()
        report += "SCOPE: Non-destructive, local Android observations."
        report += "TARGET: $address"
        try {
            val manager = context.getSystemService(Context.BLUETOOTH_SERVICE) as BluetoothManager
            val device = manager.adapter.getRemoteDevice(address)
            report += when (device.bondState) {
                BluetoothDevice.BOND_BONDED -> "ANDROID BOND: BONDED (this phone records a bond)."
                BluetoothDevice.BOND_BONDING -> "ANDROID BOND: BONDING IN PROGRESS."
                else -> "ANDROID BOND: NOT BONDED (this phone reports no active bond)."
            }
        } catch (ex: SecurityException) {
            report += "ANDROID BOND: Unavailable; Bluetooth Connect permission is required."
        } catch (ex: Exception) {
            report += "ANDROID BOND: Could not inspect (unexpected error)."
        }
        val permissions = gattLines.filter { it.contains("Permissions:") }
        val encrypted = permissions.filter { it.contains("ENCRYPTED", true) || it.contains("MITM", true) }
        val plain = permissions.filter {
            it.contains("Permissions: Not specified", true) ||
                it.contains("Permissions: READ", true) || it.contains("Permissions: WRITE", true)
        }
        when {
            permissions.isEmpty() -> report += "GATT SECURITY: Not assessed yet; run GATT inspection."
            encrypted.isNotEmpty() -> report += "GATT SECURITY: Android metadata exposes encrypted/authenticated permission flags on " + encrypted.size + " attribute(s)."
            plain.isNotEmpty() -> report += "GATT SECURITY: No encrypted/authenticated flags were visible in the reported permission metadata."
            else -> report += "GATT SECURITY: Permission metadata was present but inconclusive."
        }
        report += "LIMITATION: Missing or unspecified flags do not prove unauthenticated access is allowed."
        report += "CONNECTION TEST: Inspect GATT, tap Disconnect, then inspect again. This tests ordinary client reconnection only."
        report += "UNEXPECTED DISCONNECT: No deauthentication is sent. Observe recovery only during an authorized, manually initiated test."
        report += "PAIRING RESILIENCE: Bond state describes this phone's local bond record; it cannot reveal or erase the remote device's complete pairing database."
        report += "RESULT: Informational assessment; metadata alone does not establish a vulnerability."
        return report
    }
}
