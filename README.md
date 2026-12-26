<div align="center">
  <br />
  <picture>
    <source media="(prefers-color-scheme: dark)" srcset="assets/brand/motoveyn-logo-dark.svg" />
    <source media="(prefers-color-scheme: light)" srcset="assets/brand/motoveyn-logo.svg" />
    <img src="assets/brand/motoveyn-logo.svg" alt="Motoveyn" width="240" />
  </picture>
  <br /><br />

  <p>
    <strong>An open-source Android companion app for the Bajaj Pulsar NS200 BS6.</strong><br />
    Turn-by-turn navigation, WhatsApp caller ID, fuel logs, service tracking, and an offline document vault.
  </p>

  <p>
    <a href="https://github.com/thananjan-dev/motoveyn/releases/latest">
      <img src="https://img.shields.io/github/v/release/thananjan-dev/motoveyn?style=flat-square&label=Latest%20APK&color=1F1F1D" alt="Latest APK" />
    </a>
    <img src="https://img.shields.io/badge/Android-8.0%2B-3DDC84?style=flat-square&logo=android&logoColor=white" alt="Android 8.0+" />
    <img src="https://img.shields.io/badge/Kotlin-Jetpack%20Compose-7F52FF?style=flat-square&logo=kotlin&logoColor=white" alt="Kotlin Jetpack Compose" />
    <img src="https://img.shields.io/badge/License-MIT-E8E6E1?style=flat-square" alt="MIT License" />
  </p>

  <p>
    <a href="https://github.com/thananjan-dev/motoveyn/releases/latest">Download APK</a>
    &nbsp;&middot;&nbsp;
    <a href="#features">Features</a>
    &nbsp;&middot;&nbsp;
    <a href="#building-and-releasing">Build &amp; Release</a>
    &nbsp;&middot;&nbsp;
    <a href="#contributing">Contributing</a>
  </p>
</div>

<br />

## Install Motoveyn v1.5.0

| Phone | Signed APK |
| --- | --- |
| Android 9 and newer | [Download Motoveyn](https://github.com/thananjan-dev/motoveyn/releases/download/v1.5.0/motoveyn-v1.5.0.apk) |
| Android 8.0 and 8.1 | [Download the Android 8 build](https://github.com/thananjan-dev/motoveyn/releases/download/v1.5.0/motoveyn-v1.5.0-android8.apk) |

**Already using Motoveyn?** Open the APK and choose **Update** to keep your ride history. If Android rejects the update, keep your installed copy and back up your data. Some early releases used different signing keys. Uninstalling removes local data.

[Release notes and SHA-256 checksums](https://github.com/thananjan-dev/motoveyn/releases/tag/v1.5.0) · [Changelog](CHANGELOG.md)

### Using the new dock

| Gesture | Result |
| --- | --- |
| Swipe across the dock | Switch between Home, Fuel, Garage and Settings |
| Tap the active tab | Return to its main screen or scroll to the top |
| Tap the centre arrow | Choose Home, Work, nearby petrol stations or recent destinations |
| Hold Fuel or Garage | Log a refuel or service |

In **Settings → Appearance & region**, turn on **Dynamic color** on Android 12 or newer to match the dock, buttons, switches and cards to your phone's palette. Turn it off for Motoveyn orange. **OLED Dark Mode** keeps the background black with either palette.

## Why Motoveyn

Stock bike companion apps tend to feel sluggish, lock features behind accounts, or drop support for apps you actually use while riding. Motoveyn is a native Jetpack Compose rebuild inspired by [PulsarNav](https://github.com/nikhilmaity00/pulsarnav), written around the 2025 Bajaj Pulsar NS200 BS6 segmented LCD cluster and its OTC Engineering BLE protocol.

Everything stays on your phone. No login screen, no cloud sync, and no analytics.

---

## Features

| Category | What it does |
| :--- | :--- |
| **Cluster BLE Bridge** | Auto-connects to the NS200 OTC Engineering BLE service on ignition ON, negotiates MTU and streams 5 s battery/telemetry heartbeats. |
| **Turn-by-Turn Nav** | Reads live turn instructions from Google Maps and Waze through Android's `NotificationListenerService`, with `<100m` proximity blink opcode and 1-tap Stop Nav / Clear LCD. |
| **WhatsApp & Cellular Calls** | Mirrors cellular (with Contacts lookup + missed calls on `0310`) and WhatsApp voice callers (`NAME (WA)`) to the bike cluster with handlebar Short-M Answer / Hold-M Decline. |
| **Notification Filters & DND** | Independent toggles for WhatsApp, SMS, and Telegram cluster alerts plus **Quiet Ride Mode** to pause chat popups while navigating. |
| **Auto Ride & Parking Pin** | In Garage → Ride history, choose Delete and confirm to remove a ride without changing your odometer. Automatically records GPS trips when connected (syncing distance into your odometer) and drops a **Find my bike** parking pin on ignition OFF with 1-tap Walk Back in Google Maps. |
| **Live Media & Widgets** | Controls Android's active `MediaSession` (with media-key fallback) from the Home screen, plus a **Quick Settings Tile** and **Home Screen Widget**. |
| **Fuel & Multi-Currency** | Mirrors the 2025 NS200 BS6 8-bar LCD fuel gauge (Light reflective & OLED negative), lets you match bars (`0–8`) or exact litres, auto-syncs full/partial refuels, alerts below 3 L reserve, charts tank-to-tank mileage (`km/L`), and switches live between **LKR (`Rs.`)** and **INR (`₹`)**. |
| **Bike setup** | On first launch, add your purchase date, current odometer and a previous service, or skip and return via Settings → Bike details. |
| **NS200 BS6 service schedule** | In the service reminder in Garage, enter the odometer at your last normal or full service and select its type. The next service is 2,500 km later. Normal and full alternate, so full services are 5,000 km apart. Logging individual parts does not reset this cycle. |
| **Garage, Service & Tyres** | Tracks Chain Lube (500 km), Engine Oil (2,500 km), Air Filter (10,000 km), NS200 cold tyre pressure (`25 F / 28–32 R PSI`), and local maintenance reminders. |
| **Owner’s manual** | Open Garage → Owner’s manual to read the [Bajaj NS200 BS6 dual-channel ABS PDF](https://www.dpmco.com/public/images/product/user_manual/pulsar-ns200.pdf) offline. The 45-page DPMC Sri Lanka manual, created in May 2025, covers the monochrome Bluetooth LCD, dual-channel ABS and maintenance chart. |
| **Document vault & `.pnav`** | Stores RC, insurance, emission certificate (PUC), and license locally with expiry reminders, plus password-encrypted **AES-256-GCM** `.pnav` backup export and restore. |

---

## Project Layout

```text
app/src/main/java/com/motoveyn/app/
├── ble/          # OTC Engineering BLE GATT scanner & connection manager
├── data/         # Offline JSON repository & AES-256-GCM / PBKDF2 crypto
├── media/        # Real Android MediaSession controller
├── model/        # Fuel, Service, Call, Navigation, Vault & Settings models
├── protocol/     # 48B TBT, 55B Call/General & 44B Alert OTC packet builders
├── service/      # Foreground BLE service & Maps/Waze/WhatsApp listener
├── ui/
│   ├── components/  # Navigation dock, outline icons and shared controls
│   ├── screens/     # Home, Fuel, Garage, Service Log, Vault, Settings & Labs
│   └── theme/       # Material You dynamic light & OLED dark color tokens
└── viewmodel/    # Shared UI state, maintenance math & system settings bridges
```

---

## Building and Releasing

For a fresh checkout, see [AGENTS.md](AGENTS.md) for setup, testing and device update instructions.

### Local Build

Use JDK 17 or newer and Android SDK Platform 37. A clean build fetches DPMC’s original PDF and verifies its SHA-256 digest before packaging it for offline reading. Open the project in Android Studio, or compile a debug APK straight from the terminal:

```bash
./gradlew assembleDebug
```

On Windows PowerShell:

```powershell
.\gradlew.bat assembleDebug
```

### Automatic GitHub APK Releases

GitHub Actions builds, tests, signs and publishes both APKs. The [release workflow](.github/workflows/release-apk.yml) also verifies the signing certificate, Android version requirements and signing history before uploading the APKs and SHA-256 checksums.

1. Increment `versionCode` and set a new `versionName` in `app/build.gradle.kts`.
2. Add a matching heading such as `## [1.3.1] - YYYY-MM-DD` in [CHANGELOG.md](CHANGELOG.md). The workflow uses that section as the release notes.
3. Push the changes to `main` **without creating a tag or uploading local APKs**. The workflow creates the tag and release. An existing tag runs verification only.
4. Check the [workflow run](https://github.com/thananjan-dev/motoveyn/actions/workflows/release-apk.yml) and the [published assets](https://github.com/thananjan-dev/motoveyn/releases/latest).

- Android 9 and newer should use `motoveyn-vX.Y.Z.apk`. This APK includes the signing history for the original local installation.
- Android 8 should use `motoveyn-vX.Y.Z-android8.apk`. This APK uses the same permanent release key, without key rotation.
- Older GitHub releases used temporary keys. Android cannot update those installations with a different signing identity. Keep the installed app if an update is rejected. Uninstalling deletes local app data.

Local Gradle release builds are unsigned. GitHub Actions uses `MOTOVEYN_KEYSTORE_BASE64` (PKCS12, alias `motoveyn`) and `MOTOVEYN_STORE_PASSWORD`. Keep an encrypted offline backup of the key and password. Restore the same secrets if missing. Generating a replacement key would break updates.

The public certificate history in `.github/motoveyn.lineage` is required for the Android 9+ APK. The release signer SHA-256 fingerprint is `1b2c942908e5d4aa1452b7f2f21fa26d2626abc5e508175897803b1f28e38de8`. See [Android signing key rotation](https://developer.android.com/tools/apksigner) for details.

---

## Contributing

Contributions from the motorcycle community are warmly welcomed! Whether you are testing on another Bajaj instrument cluster, improving Google Maps / Waze notification parsing, or polishing the Compose UI:

1. Fork the repository and create your feature branch (`git checkout -b feature/my-feature`).
2. Verify that the debug APK builds cleanly (`./gradlew assembleDebug`).
3. Commit your changes with clear conventional commit messages and open a Pull Request.

See [CONTRIBUTING.md](CONTRIBUTING.md) and [CHANGELOG.md](CHANGELOG.md) for full details.

---

## Legal Notice & Disclaimer

Motoveyn is an independent, open-source community project. It is **not affiliated with, endorsed by, sponsored by, or officially connected to** Bajaj Auto Ltd., OTC Engineering, Google LLC, Meta Platforms Inc. (WhatsApp), Waze, or any of their subsidiaries.

- **Trademarks:** All brand names, model designations (including *Bajaj*, *Pulsar*, and *NS200*), and product names mentioned in this repository belong to their respective owners and are used strictly to describe compatibility.
- **Clean-Room Interoperability:** This project contains no proprietary binaries, firmware, or copyrighted assets from any manufacturer. Protocol documentation is derived from independent clean-room interoperability research.
- **Safety & Liability:** Do not interact with your phone while riding. Always keep your eyes on the road and follow local traffic laws. This software is provided "as is", without warranty of any kind, under the terms of the MIT License.

## Credits & License

Protocol research and clean-room foundations draw from [nikhilmaity00/pulsarnav](https://github.com/nikhilmaity00/pulsarnav). Released under the **MIT License**.
