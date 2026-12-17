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
| **Auto Ride & Parking Pin** | In Garage → Recent Rides, choose Delete and confirm to remove a ride without changing your odometer. Automatically records GPS trips when connected (syncing distance into your odometer) and drops a **Find My NS200** parking pin on ignition OFF with 1-tap Walk Back in Google Maps. |
| **Live Media & Widgets** | Controls Android's active `MediaSession` (with media-key fallback) from the cockpit card, plus a **Quick Settings Tile** and **Home Screen Widget**. |
| **Fuel & Multi-Currency** | Logs refuels with backdating, computes tank-to-tank mileage (`km/L`) and cost per kilometre, charts your last six fills, and switches live between **LKR (`Rs.`)** and **INR (`₹`)**. |
| **Bike setup** | On first launch, add your purchase date, current odometer and a previous service, or skip and return via Garage → Bike setup. |
| **NS200 BS6 service schedule** | In Garage → Next service → Last Service Setup, enter the odometer at your last normal or full service and select its type. The next service is 2,500 km later. Normal and full alternate, so full services are 5,000 km apart. Logging individual parts does not reset this cycle. |
| **Garage, Service & Tyres** | Tracks Chain Lube (500 km), Engine Oil (5,000 km), Air Filter (10,000 km), NS200 cold tyre pressure (`25 F / 28–32 R PSI`), and local maintenance reminders. |
| **Owner’s manual** | Open Garage → Digital Glovebox → Owner’s manual to read the [Bajaj NS200 BS6 dual-channel ABS PDF](https://cdn.bajajauto.com/-/media/Assets/bajajauto/customer-service/owners-manual/Owners-Manual-Pdf/Pulsar-NS200.pdf) offline. The February 2023 edition predates Bluetooth. A separate online link covers the 2025 LCD controls on a single-channel variant. |
| **Digital Glovebox & `.pnav`** | Stores RC, insurance, emission certificate (PUC), and license locally with expiry reminders, plus password-encrypted **AES-256-GCM** `.pnav` backup export and restore. |
| **Adaptive Theme** | Follows your phone's **Material You** wallpaper accent automatically, with a crisp warm light theme and a true `#000000` OLED dark mode for night rides. |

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
│   ├── components/  # Reusable bento tiles, arc rings, brand logo & shell
│   ├── screens/     # Home, Fuel, Garage, Service Log, Vault, Settings & Labs
│   └── theme/       # Material You dynamic light & OLED dark color tokens
└── viewmodel/    # Shared UI state, maintenance math & system settings bridges
```

---

## Building and Releasing

### Local Build

Use JDK 17 or newer and Android SDK Platform 37. A clean build fetches Bajaj’s original PDF and verifies its SHA-256 digest before packaging it for offline reading. Open the project in Android Studio, or compile a debug APK straight from the terminal:

```bash
./gradlew assembleDebug
```

On Windows PowerShell:

```powershell
.\gradlew.bat assembleDebug
```

### Automatic GitHub APK Releases

Every time you want to ship a new version:

1. Bump `versionCode` and `versionName` in `app/build.gradle.kts`.
2. Commit and push to `main`.

The [release workflow](.github/workflows/release-apk.yml) reads the new `versionName`, builds an installable APK, generates a SHA-256 checksum, tags `v<versionName>`, and publishes both files on the GitHub Releases page.

To sign releases with your own production keystore instead of the default debug key, add these repository secrets under **Settings &rarr; Secrets and variables &rarr; Actions**:

- `ANDROID_KEYSTORE_BASE64` (base64-encoded `.jks` or `.keystore` file)
- `KEYSTORE_PASSWORD`
- `KEY_ALIAS`
- `KEY_PASSWORD`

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
