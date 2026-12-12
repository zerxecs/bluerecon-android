package com.zerxecs.bluerecon
data class ScanDevice(
    val name: String,
    val address: String,
    val rssi: Int,
    val serviceUuids: List<String>,
    val lastSeen: Long = System.currentTimeMillis()
)
