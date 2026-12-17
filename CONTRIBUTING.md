# Contributing to Motoveyn

Contributions from the motorcycle and Android community are welcome — whether you are testing on another Bajaj OTC instrument cluster (NS200, NS160, N250, Dominar), improving Google Maps / Waze notification parsing, or refining the Jetpack Compose UI.

## Getting Started

1. **Fork** the repository and clone your fork locally.
2. **Create a feature branch:**
   ```bash
   git checkout -b feature/my-feature
   ```
3. **Build the debug APK** to verify your environment (JDK 17 + Android SDK 36):
   ```bash
   ./gradlew assembleDebug
   ```
   On Windows PowerShell:
   ```powershell
   .\gradlew.bat assembleDebug
   ```

## Guidelines

- **Offline-first & zero cloud:** Keep all user data, backups, and telemetry strictly on-device. Do not introduce analytics SDKs, logins, or paid API keys.
- **Light & OLED Dark parity:** Any UI change must maintain clear contrast in both Light Mode and true `#000000` OLED Dark Mode, using `LocalMotoveynColors.current` tokens (`accent`, `onAccent`, `inkPrimary`, `onInkPrimary`, `bento`, `card`).
- **Clean-room BLE protocol:** Do not commit proprietary binaries, APKs, or vendor assets.
- **No personal paths or secrets:** Never commit `local.properties`, keystores (`*.jks`, `*.keystore`), or machine-specific file paths.

## Reporting Cluster / BLE Issues

If something behaves differently on your Bajaj cluster:
1. Open **Settings → BLE Diagnostics & LCD Simulator**.
2. Tap **Export & Share Redacted Debug Log** (saved to `Downloads/Motoveyn/`).
3. Attach the redacted `.txt` log to your GitHub Issue along with your bike model, year, and Android version.

## Pull Request Checklist

- [ ] `./gradlew assembleDebug` completes without errors.
- [ ] Tested on an Android device (both Light Mode and OLED Dark Mode if UI changed).
- [ ] Clear conventional commit messages (e.g., `feat(ble): ...`, `fix(ui): ...`, `docs: ...`).
- [ ] Target the `main` branch when opening your Pull Request.
