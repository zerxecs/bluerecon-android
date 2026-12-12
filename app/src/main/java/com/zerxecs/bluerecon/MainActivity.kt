package com.zerxecs.bluerecon

import android.Manifest
import android.bluetooth.BluetoothManager
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import org.json.JSONArray
import org.json.JSONObject

class MainActivity : ComponentActivity() {
    private lateinit var bleScanner: BleScanner
    private lateinit var gattInspector: GattInspector
    private val devices = mutableStateListOf<ScanDevice>()
    private var scanning by mutableStateOf(false)
    private var status by mutableStateOf("Ready. Scan only in environments where you have permission.")
    private var gattLines by mutableStateOf(emptyList<String>())

    private val permissionLauncher = registerForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) { result ->
        if (result.values.all { it }) startScan() else status = "Bluetooth permissions are required to scan."
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        bleScanner = BleScanner(this, { found ->
            runOnUiThread {
                val index = devices.indexOfFirst { it.address == found.address }
                if (index >= 0) devices[index] = found else devices.add(found)
                devices.sortByDescending { it.rssi }
            }
        }, { message -> runOnUiThread { status = message; scanning = false } })
        gattInspector = GattInspector(this, { message -> runOnUiThread { status = message } },
            { lines -> runOnUiThread { gattLines = lines } })

        setContent {
            MaterialTheme(colorScheme = darkColorScheme(
                primary = androidx.compose.ui.graphics.Color(0xFF54E3B2),
                background = androidx.compose.ui.graphics.Color(0xFF0B1014),
                surface = androidx.compose.ui.graphics.Color(0xFF151D23)
            )) {
                Surface(Modifier.fillMaxSize()) {
                    Column(Modifier.fillMaxSize().padding(18.dp)) {
                        Text("BlueRecon", style = MaterialTheme.typography.headlineLarge)
                        Text("BLE RECONNAISSANCE  /  ANDROID", style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.primary)
                        Spacer(Modifier.height(14.dp))
                        Text(status, style = MaterialTheme.typography.bodySmall)
                        Spacer(Modifier.height(12.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Button(onClick = { requestPermissionsAndScan() }, enabled = !scanning) { Text("Start scan") }
                            OutlinedButton(onClick = { bleScanner.stop(); scanning = false; status = "Scan stopped." }, enabled = scanning) { Text("Stop") }
                            OutlinedButton(onClick = { exportJson() }, enabled = devices.isNotEmpty()) { Text("Export JSON") }
                        }
                        Spacer(Modifier.height(12.dp))
                        Text("DISCOVERED DEVICES (${devices.size})", style = MaterialTheme.typography.titleSmall)
                        LazyColumn(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            items(devices, key = { it.address }) { item ->
                                Card(Modifier.fillMaxWidth().clickable { inspect(item) }) {
                                    Column(Modifier.padding(12.dp)) {
                                        Text(item.name, style = MaterialTheme.typography.titleMedium)
                                        Text(item.address, style = MaterialTheme.typography.bodySmall)
                                        Text("RSSI: ${item.rssi} dBm  •  ${signalLabel(item.rssi)}", style = MaterialTheme.typography.bodySmall)
                                        Text("Advertised services: ${item.serviceUuids.size}", style = MaterialTheme.typography.bodySmall)
                                        item.serviceUuids.forEach { Text(it, style = MaterialTheme.typography.labelSmall) }
                                        Text("Tap to inspect GATT services", color = MaterialTheme.colorScheme.primary, style = MaterialTheme.typography.labelSmall)
                                    }
                                }
                            }
                        }
                        if (gattLines.isNotEmpty()) {
                            Text("GATT SERVICES", style = MaterialTheme.typography.titleSmall)
                            LazyColumn(Modifier.heightIn(max = 180.dp)) { items(gattLines) { Text(it, style = MaterialTheme.typography.bodySmall) } }
                        }
                        Text("Passive BLE discovery. GATT inspection is user-initiated and lists metadata only.",
                            style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.secondary)
                    }
                }
            }
        }
    }

    private fun requiredPermissions(): Array<String> = if (Build.VERSION.SDK_INT >= 31) {
        arrayOf(Manifest.permission.BLUETOOTH_SCAN, Manifest.permission.BLUETOOTH_CONNECT)
    } else arrayOf(Manifest.permission.ACCESS_FINE_LOCATION)

    private fun requestPermissionsAndScan() {
        val missing = requiredPermissions().filter { ContextCompat.checkSelfPermission(this, it) != PackageManager.PERMISSION_GRANTED }
        if (missing.isEmpty()) startScan() else permissionLauncher.launch(missing.toTypedArray())
    }

    private fun startScan() {
        val adapter = (getSystemService(BLUETOOTH_SERVICE) as BluetoothManager).adapter
        if (adapter?.isEnabled != true) {
            status = "Bluetooth is off. Enable it in Android Settings, then scan again."
            return
        }
        devices.clear()
        gattLines = emptyList()
        status = "Scanning nearby BLE advertisements…"
        scanning = true
        bleScanner.start()
    }

    private fun inspect(item: ScanDevice) {
        if (Build.VERSION.SDK_INT >= 31 &&
            ContextCompat.checkSelfPermission(this, Manifest.permission.BLUETOOTH_CONNECT) != PackageManager.PERMISSION_GRANTED) {
            status = "Bluetooth Connect permission is required."
            requestPermissionsAndScan()
            return
        }
        try {
            val adapter = (getSystemService(BLUETOOTH_SERVICE) as BluetoothManager).adapter
            val device = adapter.getRemoteDevice(item.address)
            gattLines = emptyList()
            gattInspector.inspect(device)
        } catch (e: Exception) { status = e.message ?: "Unable to inspect this device." }
    }

    private fun signalLabel(rssi: Int) = when {
        rssi >= -55 -> "Very strong"
        rssi >= -70 -> "Strong"
        rssi >= -85 -> "Moderate"
        else -> "Weak"
    }

    private fun exportJson() {
        val json = JSONArray()
        devices.forEach { d ->
            json.put(JSONObject().apply {
                put("name", d.name); put("address", d.address); put("rssi_dbm", d.rssi)
                put("service_uuids", JSONArray(d.serviceUuids)); put("last_seen_epoch_ms", d.lastSeen)
            })
        }
        val intent = android.content.Intent(android.content.Intent.ACTION_SEND).apply {
            type = "application/json"
            putExtra(android.content.Intent.EXTRA_TEXT, json.toString(2))
        }
        startActivity(android.content.Intent.createChooser(intent, "Share scan results"))
    }

    override fun onDestroy() {
        bleScanner.stop()
        gattInspector.close()
        super.onDestroy()
    }
}
