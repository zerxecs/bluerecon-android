# BlueRecon 2.1

BlueRecon is an Android BLE reconnaissance and authorized diagnostic starter app.

## Features
- Scan nearby Bluetooth Low Energy advertisements and inspect RSSI history.
- Inspect service UUIDs, TX power, advertisement flags, manufacturer data, service data and raw advertisement bytes.
- Copy device summaries, advertisement JSON, GATT metadata and complete scan exports.
- Inspect GATT services, characteristics, properties, permissions and descriptors on devices you own or are authorized to test.
- Run a non-destructive Bluetooth Security Assessment for a selected device.
- Inspect this Android phone's local bond state and summarize observable GATT permission metadata.
- Perform ordinary user-initiated GATT reconnect checks and copy an assessment report.

## Assessment limitations
The assessment is informational, not a penetration test or proof of vulnerability. Android's reported bond state describes the local phone's bond record, not every pairing stored by the remote device. GATT permission metadata may be incomplete; missing or unspecified flags do not prove that a characteristic is unprotected. Ordinary connect/disconnect/reconnect checks do not simulate malicious deauthentication or prove resistance to radio interference. Unexpected-disconnect behavior must be observed during an authorized test manually initiated on the test device.

Manufacturer labels are best-effort hints based on a small local company-ID map. Numeric identifiers and raw hexadecimal payloads are retained for independent checking.

## Requirements
- Android 8.0 (API 26) or newer.
- Bluetooth enabled and runtime permissions granted.
- BLE-capable Android device.

## Build
Open this repository in Android Studio, or use GitHub Actions. The workflow builds a debug APK and uploads it as an artifact.

## Safety and privacy
Use only on devices and environments you own or have explicit permission to assess. BlueRecon performs passive BLE discovery and user-initiated GATT service discovery. The assessment reads local bond metadata and GATT attribute metadata only. It does not read or modify characteristic values, attempt pairing bypass, exploit devices, jam signals, force disconnections, or erase bonds. Scan results remain local unless you explicitly copy or export them.

## License
MIT
