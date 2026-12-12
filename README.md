# BlueRecon 2.0

BlueRecon is an Android BLE reconnaissance and authorized diagnostic starter app.

## Features
- Scan nearby Bluetooth Low Energy advertisements.
- Show advertised device name, address as exposed by Android, RSSI and a rolling RSSI history.
- Inspect advertised service UUIDs, TX power (when present), advertisement flags, manufacturer-specific data, service data and raw advertisement bytes.
- Copy a device summary or an individual advertisement as formatted JSON.
- Inspect GATT services, characteristics, characteristic properties, permissions and descriptors on devices you own or are authorized to test.
- Copy an individual GATT line or the complete GATT inspection.
- Export the complete scan as formatted JSON to the clipboard.

Manufacturer labels are best-effort hints based on a small local company-ID map. The numeric company identifier and raw hexadecimal payload are retained so results can be independently checked.

## Requirements
- Android 8.0 (API 26) or newer.
- Bluetooth enabled and runtime permissions granted.
- BLE-capable Android device.

## Build
Open this repository in Android Studio, or use GitHub Actions. The workflow builds a debug APK and uploads it as an artifact.

## Safety and privacy
Use only on devices and environments you own or have explicit permission to assess. BlueRecon performs passive BLE discovery and user-initiated GATT service discovery. It lists GATT metadata only; it does not read or modify characteristic values, attempt pairing bypass, exploit devices, jam signals, or force disconnections. Android may randomize or withhold device addresses and names. Scan results remain local unless you explicitly copy or export them.

## License
MIT
