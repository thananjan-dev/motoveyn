<div align="center">
  <br />
  <img src="assets/brand/motoveyn-logo.svg" alt="Motoveyn" width="240" />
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
    <a href="#screenshots">Screenshots</a>
    &nbsp;&middot;&nbsp;
    <a href="#features">Features</a>
    &nbsp;&middot;&nbsp;
    <a href="#building-and-releasing">Build &amp; Release</a>
    &nbsp;&middot;&nbsp;
    <a href="https://www.figma.com/design/iN2z90owtfT3OLNGHr2O5u?node-id=7-2">Figma UI</a>
  </p>
</div>

<br />

## Why Motoveyn

Stock bike companion apps tend to feel sluggish, lock features behind accounts, or drop support for apps you actually use while riding. Motoveyn is a native Jetpack Compose rebuild inspired by [PulsarNav](https://github.com/nikhilmaity00/pulsarnav), written around the 2025 Bajaj Pulsar NS200 BS6 segmented LCD cluster and its OTC Engineering BLE protocol.

Everything stays on your phone. No login screen, no cloud sync, and no analytics.

---

## Screenshots

<div align="center">
  <table>
    <tr>
      <td align="center" width="33%">
        <img src="assets/screenshots/home-dark.png" alt="Home Cockpit (OLED Dark)" width="230" /><br />
        <sub><strong>Cockpit &middot; OLED Dark</strong></sub>
      </td>
      <td align="center" width="33%">
        <img src="assets/screenshots/home-light.png" alt="Home Cockpit (Warm Light)" width="230" /><br />
        <sub><strong>Cockpit &middot; Warm Light</strong></sub>
      </td>
      <td align="center" width="33%">
        <img src="assets/screenshots/fuel-dark.png" alt="Fuel & Efficiency" width="230" /><br />
        <sub><strong>Fuel &amp; Efficiency</strong></sub>
      </td>
    </tr>
    <tr>
      <td align="center" width="33%">
        <img src="assets/screenshots/garage-dark.png" alt="Garage & Maintenance" width="230" /><br />
        <sub><strong>Garage &amp; Glovebox</strong></sub>
      </td>
      <td align="center" width="33%">
        <img src="assets/screenshots/service-log-dark.png" alt="Service Records" width="230" /><br />
        <sub><strong>Service Records</strong></sub>
      </td>
      <td align="center" width="33%">
        <img src="assets/screenshots/settings-dark.png" alt="Settings & Currency" width="230" /><br />
        <sub><strong>Settings &amp; Currency</strong></sub>
      </td>
    </tr>
  </table>
</div>

---

## Features

| Category | What it does |
| :--- | :--- |
| **Cluster BLE Bridge** | Connects directly to the NS200 OTC Engineering BLE service, sends keepalive heartbeats, and mirrors phone battery status to the instrument cluster. |
| **Turn-by-Turn Nav** | Reads live turn instructions from Google Maps and Waze through Android's `NotificationListenerService`. Flashes the LCD turn indicator automatically when you are within 100 metres of a turn. |
| **WhatsApp & Cellular Calls** | Shows incoming cellular and WhatsApp voice callers (`NAME (WA)`) on the bike cluster and hooks into notification actions so you can answer or decline from the handlebar. |
| **Live Media Controls** | Connects to Android's active `MediaSession` (Spotify, YouTube Music, local players) for play, pause, and track skips directly from the cockpit card. |
| **Fuel & Multi-Currency** | Logs refuels with backdating, computes tank-to-tank mileage (`km/L`) and cost per kilometre, charts your last six fills, and switches live between **USD (`$`)**, **LKR (`Rs.`)**, and **INR (`₹`)**. |
| **Service Records & Garage** | Log Chain Lube (500 km), Engine Oil (5,000 km), Air Filter (10,000 km), or full services, or enter your last service odometer once. Gauges recalculate automatically whenever your odometer moves. |
| **Digital Glovebox** | Stores your RC book, insurance, emission certificate (PUC), and license locally through Android's document picker, with password-encrypted **AES-256-GCM** `.pnav` backups. |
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

Open the project in Android Studio, or compile a debug APK straight from the terminal:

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

## Legal Notice & Disclaimer

Motoveyn is an independent, open-source community project. It is **not affiliated with, endorsed by, sponsored by, or officially connected to** Bajaj Auto Ltd., OTC Engineering, Google LLC, Meta Platforms Inc. (WhatsApp), Waze, or any of their subsidiaries.

- **Trademarks:** All brand names, model designations (including *Bajaj*, *Pulsar*, and *NS200*), and product names mentioned in this repository belong to their respective owners and are used strictly to describe compatibility.
- **Clean-Room Interoperability:** This project contains no proprietary binaries, firmware, or copyrighted assets from any manufacturer. Protocol documentation is derived from independent clean-room interoperability research.
- **Safety & Liability:** Do not interact with your phone while riding. Always keep your eyes on the road and follow local traffic laws. This software is provided "as is", without warranty of any kind, under the terms of the MIT License.

## Credits & License

Protocol research and clean-room foundations draw from [nikhilmaity00/pulsarnav](https://github.com/nikhilmaity00/pulsarnav). Released under the **MIT License**.
