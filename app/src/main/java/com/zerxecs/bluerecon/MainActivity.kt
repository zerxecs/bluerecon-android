package com.zerxecs.bluerecon

import android.Manifest
import android.bluetooth.BluetoothManager
import android.content.ClipData
import android.content.ClipboardManager
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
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
    private val rssiHistory = mutableMapOf<String, List<Int>>()
    private var scanning by mutableStateOf(false)
    private var status by mutableStateOf("Ready. Scan only in environments where you have permission.")
    private var gattLines by mutableStateOf(emptyList<String>())
    private var selectedDevice by mutableStateOf<ScanDevice?>(null)
    private var showAssessment by mutableStateOf(false)
    private var assessmentLines by mutableStateOf(emptyList<String>())

    private val permissionLauncher = registerForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) { result ->
        if (result.values.all { it }) startScan() else status = "Bluetooth permissions are required to scan."
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        bleScanner = BleScanner(this, { found ->
            runOnUiThread {
                val history = (rssiHistory[found.address].orEmpty() + found.rssi).takeLast(30)
                rssiHistory[found.address] = history
                val enriched = found.copy(rssiHistory = history)
                val index = devices.indexOfFirst { it.address == found.address }
                if (index >= 0) devices[index] = enriched else devices.add(enriched)
                devices.sortByDescending { it.rssi }
                if (selectedDevice?.address == found.address) selectedDevice = enriched
            }
        }, { message -> runOnUiThread { status = message; scanning = false } })
        gattInspector = GattInspector(this, { message -> runOnUiThread { status = message } },
            { lines -> runOnUiThread {
                gattLines = lines
                if (showAssessment && selectedDevice != null) assessmentLines = SecurityAssessment.buildReport(this, selectedDevice!!.address, lines)
            } })

        setContent {
            MaterialTheme(colorScheme = darkColorScheme(
                primary = androidx.compose.ui.graphics.Color(0xFF54E3B2),
                background = androidx.compose.ui.graphics.Color(0xFF0B1014),
                surface = androidx.compose.ui.graphics.Color(0xFF151D23)
            )) {
                Surface(Modifier.fillMaxSize()) {
                    Column(Modifier.fillMaxSize().padding(16.dp)) {
                        Text("BlueRecon 2.1", style = MaterialTheme.typography.headlineLarge)
                        Text("BLE RECONNAISSANCE / SECURITY ASSESSMENT", style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.primary)
                        Spacer(Modifier.height(12.dp))
                        Text(status, style = MaterialTheme.typography.bodySmall)
                        Spacer(Modifier.height(10.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Button(onClick = { requestPermissionsAndScan() }, enabled = !scanning) { Text("Scan") }
                            OutlinedButton(onClick = { bleScanner.stop(); scanning = false; status = "Scan stopped." }, enabled = scanning) { Text("Stop") }
                            OutlinedButton(onClick = { exportJson() }, enabled = devices.isNotEmpty()) { Text("Export") }
                            OutlinedButton(onClick = { showAssessment = !showAssessment; if (!showAssessment) assessmentLines = emptyList() }) { Text(if (showAssessment) "Hide assessment" else "Security lab") }
                        }
                        Spacer(Modifier.height(10.dp))
                        Text("DISCOVERED DEVICES (${devices.size})", style = MaterialTheme.typography.titleSmall)
                        LazyColumn(Modifier.heightIn(max = 190.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            items(devices, key = { it.address }) { item ->
                                DeviceCard(
                                    item = item,
                                    onCopyDevice = { copyText("BLE device", deviceSummary(item)) },
                                    onCopyAdvertisement = { copyText("BLE advertisement JSON", deviceJson(item).toString(2)) },
                                    onInspect = { inspect(item) },
                                    onAssess = { selectedDevice = item; showAssessment = true; assessmentLines = SecurityAssessment.buildReport(this@MainActivity, item.address, emptyList()); inspect(item) }
                                )
                            }
                        }
                        if (showAssessment) {
                            Spacer(Modifier.height(8.dp))
                            Card(Modifier.fillMaxWidth()) {
                                Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(5.dp)) {
                                    Text("BLUETOOTH SECURITY ASSESSMENT", style = MaterialTheme.typography.titleSmall)
                                    Text(selectedDevice?.let { "${it.name} • ${it.address}" } ?: "Select a discovered device", style = MaterialTheme.typography.bodySmall)
                                    if (assessmentLines.isEmpty()) Text("Select Security assessment on a device to begin.", style = MaterialTheme.typography.bodySmall)
                                    assessmentLines.forEach { line -> Text(line, style = MaterialTheme.typography.bodySmall) }
                                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                        TextButton(onClick = { selectedDevice?.let { inspect(it) } }, enabled = selectedDevice != null) { Text("Refresh GATT") }
                                        TextButton(onClick = { selectedDevice?.let { assessmentLines = SecurityAssessment.buildReport(this@MainActivity, it.address, gattLines); copyText("BlueRecon security assessment", assessmentLines.joinToString("\n")) } }, enabled = selectedDevice != null) { Text("Copy report") }
                                    }
                                }
                            }
                        }
                        if (gattLines.isNotEmpty()) {
                            Spacer(Modifier.height(8.dp))
                            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                Text("GATT INSPECTION", style = MaterialTheme.typography.titleSmall)
                                Row {
                                    TextButton(onClick = { copyText("GATT inspection", gattLines.joinToString("\n")) }) { Text("Copy all") }
                                    TextButton(onClick = { gattInspector.close(); status = "GATT connection closed." }) { Text("Disconnect") }
                                }
                            }
                            LazyColumn(Modifier.weight(1f).heightIn(min = 100.dp), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                                items(gattLines) { line ->
                                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                        Text(line, Modifier.weight(1f), style = MaterialTheme.typography.bodySmall)
                                        TextButton(onClick = { copyText("GATT detail", line) }, contentPadding = PaddingValues(horizontal = 5.dp)) { Text("Copy") }
                                    }
                                }
                            }
                        }
                        Text("Passive BLE discovery. GATT inspection lists metadata only; no characteristic values are read or changed.",
                            style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.secondary)
                    }
                }
            }
        }
    }

    @Composable
    private fun DeviceCard(item: ScanDevice, onCopyDevice: () -> Unit, onCopyAdvertisement: () -> Unit, onInspect: () -> Unit, onAssess: () -> Unit) {
        Card(Modifier.fillMaxWidth()) {
            Column(Modifier.padding(12.dp)) {
                Text(item.name, style = MaterialTheme.typography.titleMedium)
                Text(item.address, style = MaterialTheme.typography.bodySmall)
                Text("RSSI: ${item.rssi} dBm • ${signalLabel(item.rssi)}", style = MaterialTheme.typography.bodySmall)
                Text("RSSI history (old → new): ${item.rssiHistory.joinToString(" → ")}", style = MaterialTheme.typography.labelSmall)
                Text("Services: ${item.serviceUuids.size} • Manufacturer records: ${item.manufacturerData.size} • Service data: ${item.serviceData.size}",
                    style = MaterialTheme.typography.bodySmall)
                item.serviceUuids.take(4).forEach { Text(it, style = MaterialTheme.typography.labelSmall) }
                item.txPower?.let { Text("Advertised TX power: $it dBm", style = MaterialTheme.typography.labelSmall) }
                item.manufacturerData.forEach { (id, data) ->
                    Text("Manufacturer: ${manufacturerName(id)} (ID 0x${id.toString(16).uppercase().padStart(4, '0')}) • $data",
                        style = MaterialTheme.typography.labelSmall)
                }
                item.serviceData.forEach { (uuid, data) ->
                    Text("Service data • $uuid: $data", style = MaterialTheme.typography.labelSmall)
                }
                item.advertiseFlags?.let { Text("Advertisement flags: 0x${it.toString(16).uppercase()}", style = MaterialTheme.typography.labelSmall) }
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    TextButton(onClick = onCopyDevice) { Text("Copy device") }
                    TextButton(onClick = onCopyAdvertisement) { Text("Copy advertisement") }
                    TextButton(onClick = onInspect) { Text("Inspect GATT") }
                    TextButton(onClick = onAssess) { Text("Security assessment") }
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
        rssiHistory.clear()
        selectedDevice = null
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
            selectedDevice = item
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

    private fun manufacturerName(id: Int): String = when (id) {
        0x0006 -> "Microsoft"
        0x000F -> "Broadcom"
        0x004C -> "Apple"
        0x0075 -> "Samsung"
        0x00E0 -> "Google"
        0x0131 -> "Xiaomi"
        0x0157 -> "Huawei"
        0x02E5 -> "Nordic Semiconductor"
        else -> "Unknown vendor"
    }

    private fun deviceSummary(d: ScanDevice): String = buildString {
        appendLine("Name: ${d.name}")
        appendLine("Address: ${d.address}")
        appendLine("RSSI: ${d.rssi} dBm")
        appendLine("RSSI history: ${d.rssiHistory.joinToString(", ")}")
        appendLine("Service UUIDs: ${d.serviceUuids.joinToString(", ").ifBlank { "None advertised" }}")
        appendLine("TX power: ${d.txPower ?: "Not advertised"}")
        appendLine("Manufacturer data: ${d.manufacturerData}")
        appendLine("Service data: ${d.serviceData}")
        append("Last seen: ${d.lastSeen}")
    }

    private fun deviceJson(d: ScanDevice): JSONObject = JSONObject().apply {
        put("name", d.name)
        put("address", d.address)
        put("rssi_dbm", d.rssi)
        put("rssi_history_dbm", JSONArray(d.rssiHistory))
        put("service_uuids", JSONArray(d.serviceUuids))
        put("tx_power_dbm", d.txPower ?: JSONObject.NULL)
        put("advertise_flags", d.advertiseFlags ?: JSONObject.NULL)
        val manufacturer = JSONObject()
        d.manufacturerData.forEach { (id, value) ->
            manufacturer.put(id.toString(), JSONObject().put("vendor", manufacturerName(id)).put("hex", value))
        }
        put("manufacturer_data", manufacturer)
        val serviceData = JSONObject()
        d.serviceData.forEach { (uuid, value) -> serviceData.put(uuid, value) }
        put("service_data", serviceData)
        put("raw_advertisement_hex", d.rawAdvertisementHex ?: JSONObject.NULL)
        put("last_seen_epoch_ms", d.lastSeen)
    }

    private fun exportJson() {
        val json = JSONArray()
        devices.forEach { json.put(deviceJson(it)) }
        copyText("BlueRecon scan JSON", json.toString(2))
    }

    private fun copyText(label: String, value: String) {
        val clipboard = getSystemService(CLIPBOARD_SERVICE) as ClipboardManager
        clipboard.setPrimaryClip(ClipData.newPlainText(label, value))
        Toast.makeText(this, "Copied to clipboard", Toast.LENGTH_SHORT).show()
    }

    override fun onDestroy() {
        bleScanner.stop()
        gattInspector.close()
        super.onDestroy()
    }
}
