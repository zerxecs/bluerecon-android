# BlueRecon

BlueRecon is an Android BLE reconnaissance and authorized security-assessment starter app.

## Features
- Scan nearby Bluetooth Low Energy advertisements.
- Display device name (when broadcast), address (as exposed by Android), RSSI, and advertised service UUIDs.
- Inspect GATT services and characteristics on devices you own or are authorized to test.
- Export scan observations as JSON.

## Requirements
- Android 8.0 (API 26) or newer.
- Bluetooth enabled and runtime permissions granted.
- BLE-capable Android device.

## Build
Open this repository in Android Studio, or use GitHub Actions. The workflow builds a debug APK and uploads it as an artifact.

## Safety and privacy
Use only on devices and environments you own or have explicit permission to assess. BlueRecon performs passive BLE discovery and user-initiated GATT service discovery; it does not attempt pairing bypass, exploitation, jamming, or forced disconnection. Android may randomize or withhold device addresses and names. Scan results are local to the app unless you explicitly export them.

## License
MIT
