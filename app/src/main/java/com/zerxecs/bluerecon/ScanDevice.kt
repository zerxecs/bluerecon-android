package com.zerxecs.bluerecon

data class ScanDevice(
    val name: String,
    val address: String,
    val rssi: Int,
    val serviceUuids: List<String>,
    val lastSeen: Long = System.currentTimeMillis(),
    val txPower: Int? = null,
    val advertiseFlags: Int? = null,
    val manufacturerData: Map<Int, String> = emptyMap(),
    val serviceData: Map<String, String> = emptyMap(),
    val rawAdvertisementHex: String? = null,
    val rssiHistory: List<Int> = listOf(rssi)
)
