# Changelog

All notable changes to **Motoveyn** are documented in this file.

## [1.5.0] - 2026-12-26

### NS200 8-bar fuel gauge & refuel auto-sync

- Added an authentic 2025 DPMC Pulsar NS200 BS6 8-bar fuel cluster gauge (`1` wide top-flared F bar, `5` equal rectangular middle bars, `2` angled lower E parallelograms, `/` → `|` → `\` rail, pump glyph, italic `F`/`FUEL`/`E`) with true OLED negative backlit LCD (`#080B10`) and Light reflective silver-ice LCD (`#DDE7F3`) polarity.
- Added direct bar matching: inline `48 dp` `−` / `X of 8 bars · Match` / `+` stepper inside the Fuel hero card, plus an interactive **Match fuel bars** bottom sheet (`0–8` chip grid or exact litres) and low-reserve safety alert (`<= 1 bar`, DPMC 3 L minimum warning) with reduced-motion-gated pulsing.
- Added **Full tank (set to 8/8 bars)** toggle and live sync preview to `Log refuel`: full fills auto-sync to `8/8 bars`, partial fills add litres onto the current estimate (clamped to tank capacity), and backdated refuels preserve today's active gauge.
- Updated Home `Est. range` and the home screen widget to reflect live remaining fuel range when a baseline is set.

### Maintenance, visuals & adaptive UI

- Corrected the Engine Oil (`20W-50`) replacement interval from `5,000 km` to **`2,500 km`** (DPMC owner's manual p. 34) across Garage, maintenance reminders, and the widget.
- Removed the bright white-matte outline halo around `ns200_profile.png` on OLED Dark Mode without altering opaque bike pixels.
- Completed an Impeccable audit, polish & adapt pass: moved feedback banners to Material 3 Snackbar placement above the dock, restored touch ripples/focus indication and `selectableGroup()` TalkBack semantics, removed duplicate sort controls from `Log refuel`, unified static Light/Dark orange accents, equalized Home setup pill heights, themed `Bike details` inputs/errors, and added an adaptive `MotoveynNavigationRail` for landscape/tablets (`>= 600 dp`) with `1.3x` font-scale hardening.
- Documented durable product truth and design tokens in `PRODUCT.md`, `DESIGN.md`, and `.impeccable/design.json`.
- Added 9 new unit tests in `FuelGaugeTest` (`43` total passing JVM tests).

### Updating

- On Android 9 or newer, install `motoveyn-v1.5.0.apk`. On Android 8, use `motoveyn-v1.5.0-android8.apk`.
- Install over your existing copy to keep your rides. If Android rejects the update, keep the installed app and back up your data before troubleshooting.

## [1.4.0] - 2026-12-26

### Calls, permissions and navigation

- Handlebar M-button and in-app Call Bridge Answer/Decline now control real cellular calls via `TelecomManager` (with runtime `ANSWER_PHONE_CALLS` permission) and only update cluster/UI state on success.
- Added `READ_CALL_LOG`, runtime `READ_CONTACTS` requests, and Android 9+ double-broadcast protection so incoming and missed cellular calls display caller names and numbers accurately.
- Added runtime `ACCESS_FINE_LOCATION` / `ACCESS_COARSE_LOCATION` prompts on Android 12+ for Auto Ride Logging, Parking Pin, and SOS location sharing.
- Replaced the Status & SOS live GPS stub with a real `ACTION_SEND` Google Maps link share (with clipboard fallback).
- Wired `ACTION_SEND` (`text/plain`) and `ACTION_VIEW` (`geo:`) intents into `NavigationHubScreen` so shared pins and links open directly in Motoveyn.
- Fixed thousands-separated distance parsing (`1,200 ft`, `1,000 m`, `1,200 km`) and filtered `FLAG_GROUP_SUMMARY` duplicates for SMS and Telegram alerts.

### Fuel, Garage and Vault

- Backdated fuel refuels now recalculate mileage across the full ordered odometer chain, and `LogRefuelScreen` validates numeric odometer readings without defaulting to `+380 km`.
- Added **Remove document** (with confirmation and unused internal file cleanup), strict persistable URI error handling on add, calendar expiry date picking, and `+1 Yr` extension from the existing future expiry date.
- Legacy v1/v2 `.pnav` restore now clears stale preferences atomically and recalculates maintenance counters from restored service records.

### BLE, UI and performance

- Serialized GATT reads, writes, watchdogs, and teardown under `gattLock` and handled non-disconnected GATT error transitions cleanly.
- Synced Quick Settings tile toggles back into `MotoveynViewModel` and showed `Disconnected` (`STATE_INACTIVE`) after a manual disconnect.
- Replaced hardcoded light-mode warning banners with theme-aware `errorContainer` / `onErrorContainer` tokens for OLED Dark Mode and dynamic color, and added `navigationBarsPadding()` to the first-run Bike details screen.
- Updated `pr-check.yml` to run `testDebugUnitTest` alongside `assembleDebug` on PRs and pushes to `main`.
- Added bit-packed `IconMask` matching with an LRU cache, precompiled regexes, cached TBT frames, batched `RideDiagnostics` disk writes, persistent cached `PdfRenderer` manual pages with viewport scaling, off-main-thread foreground-only polling, faster cold-start reveal (`420 ms`), and R8 release minification (`20.51 MB` debug -> `9.31 MB` release).

### Updating

- On Android 9 or newer, install `motoveyn-v1.4.0.apk`. On Android 8, use `motoveyn-v1.4.0-android8.apk`.
- Install over your existing copy to keep your rides. If Android rejects the update, keep the installed app and back up your data before troubleshooting.

## [1.3.0] - 2026-12-22

### Navigation and gestures

- Swipe across the floating dock to switch tabs. Tap the selected tab to return to its main screen or scroll to the top.
- Tap the centre arrow for Home, Work, nearby petrol stations and recent destinations. Hold Fuel to log a refuel or Garage to log a service.

### Home, Fuel and Garage

- Home puts the odometer, estimated range and next turn together. The bike has softer lighting in OLED mode.
- Fuel groups mileage trends, running costs and recent refuels. Garage separates ride and service history. Tap a maintenance bar to open its service form.
- Outline icons now share a consistent stroke. Dynamic color follows the Android palette across the dock, buttons, switches, progress bars and cards. Turn it off in Settings to restore orange.

### Cluster and notifications

- Updated turn selection and arrival detection to reduce premature destination alerts.
- Corrected how the app sends phone battery levels to the cluster. Bluetooth status updates now give priority to calls and messages.
- Improved handling of WhatsApp messages, ended calls and missed calls. Manage alerts under Settings → Calls & messages.

### Updating

- On Android 9 or newer, install `motoveyn-v1.3.0.apk`. On Android 8, use `motoveyn-v1.3.0-android8.apk`.
- Install over your existing copy to keep your rides. If Android rejects the update, keep the installed app and back up your data before troubleshooting.

## [1.2.0] - 2026-12-17

### What's new

- Name documents when adding them to the vault, or rename them later without changing the file or expiry. Choose Insurance, RC Book, Driving License, PUC, Revenue License or a custom name.
- Pick service and refuel dates from a calendar. Both forms default to today and support backdating. Fuel history and the recent refuel chart use the selected dates.
- Set up your bike and track the next normal or full NS200 service using odometer readings.
- Read the DPMC Sri Lanka NS200 owner's manual offline and remove individual rides from Garage.
- Improved light and dark theme contrast, simplified navigation labels and removed the cluster welcome banner.

## [1.1.1] - 2026-12-17

### Added
- **Pull Request Build Check CI (`.github/workflows/pr-check.yml`):** Automatically runs `./gradlew assembleDebug` on every contributor Pull Request targeting `main` before merge.

### Changed & Improved
- **Cluster Welcome Banner (`0210676e`):** Switched from the icon-only `0410676e` alert slot to a 4.5-second `ACTIVE_CALL → NO_CALL` scroll pulse on `0210676e` (guarded so it never interrupts real calls) so custom text scrolls natively on the NS200 segmented LCD.
- **Impeccable UI Distill, Clarify & Polish Pass:**
  - Removed the non-scannable decorative ASCII QR placeholder from **Backup & Privacy** and replaced it with a clear **100% Offline & Private** info card.
  - Unified **Material You Dynamic Color** into a standard `MotoveynToggleRow` matching **OLED Dark Mode**, and removed redundant helper copy.
  - Replaced ALL-CAPS permission chips and technical jargon with clear rider-facing labels (`Turn on Bluetooth`, `Turn on Location`, `Allow Notifications`, `Scan for Bike`, `Start Navigation`, `Encrypted Backup & Restore`).
  - Replaced hardcoded `"1 due soon"` in **Repair Checklist** with live dynamic counts.
  - Unified secondary pill borders (`Set up`, `Log PSI`, `Pin Now`, `Clear`, `Restore .pnav`) and input label/placeholder contrast across Light Mode and OLED Dark Mode.

## [1.1.0] - 2026-12-17

### Added
- **Auto Parking Pin ("Find My NS200"):** Automatically saves GPS coordinates when the NS200 BLE disconnects (ignition OFF), with **Walk Back** (Google Maps walking directions), manual **Pin Now**, **Clear**, and automatic clear upon reconnecting.
- **Auto Ride Logger (BLE + GPS):** Automatically records trips when the NS200 connects, logs distance/duration/average & top speed to **Garage → Recent Rides**, and syncs ride distance directly into the odometer and maintenance gauges.
- **Full Cellular Caller ID & Missed Call Sync (`0210` + `0310`):** Intercepts `PHONE_STATE` broadcasts, resolves Contact names, mirrors calls to the NS200 LCD with handlebar Short-M Answer / Hold-M Decline, and pushes missed calls to `0310676e`.
- **Custom Cluster Welcome Banner (`0410`):** Configurable greeting flashed on connect (44-byte V2 + 40-byte legacy OTC alert frames) with a 1-tap **Test** button in Settings.
- **Notification App Filters & Quiet Ride Mode:** Independent toggles for WhatsApp, SMS, and Telegram alerts plus **Quiet Ride (DND)** to pause chat popups while navigating.
- **NS200 Tyre Pressure Tracker:** Recommended cold PSI (`25 F / 28–32 R`), live Garage header PSI pill, days-since-check indicator, and inline PSI logger.
- **Document Expiry & Maintenance Alerts:** Local rate-limited notifications for Chain Lube, Engine Oil, Air Filter, Tyre Pressure (14d), and Vault documents expiring within 15 days.
- **Encrypted `.pnav` Backup Export & Restore:** Saves AES-256-GCM encrypted backups to `Downloads/Motoveyn/`, opens the Android Share sheet, and supports full file-picker restore.
- **Quick Settings Tile & Home Screen Widget:** 1-tap **NS200 BLE** Quick Settings shade tile and a **Motoveyn NS200** home screen widget showing Fuel Range, Next Service, and Parking Pin.
- **Documentation:** Added `CONTRIBUTING.md`, `CHANGELOG.md`, and dark-mode adaptive GitHub README logo.

## [1.0.1] - 2026-12-17

### Fixed
- Aligned 48-byte Turn-by-Turn (`0110676e`), 89-byte V2 + 55-byte legacy General Telemetry (`0210676e`), and 44-byte Alert (`0410676e`) frames with verified Bajaj NS200 OTC BLE protocol layouts.
- Added MTU 256 negotiation, serialized GATT write queue with `rc=201` retry backoff, 5-second phone battery/telemetry heartbeat, and 800 ms TBT streaming.
- Added background Auto-Reconnect on Ignition loop and Bluetooth `STATE_ON` wake.
- Added 700 ms handlebar M-button (`0a10676e`) polling with rising-edge detection for WhatsApp call Answer/Decline.
- Upgraded Google Maps / Waze notification parser (subtext, Ongoing Activity / NowBar extras, ETA, total distance, roundabout exits, auto-stop on dismiss).
- Added real PII-redacted Debug Log export to `Downloads/Motoveyn/` + Android Share sheet.
- Added **Stop Nav / Clear LCD** controls in Diagnostics and Navigation Hub, live BLE connection confirmation cards/banners, `AudioManager` media-key fallback, and real local-time Home greeting.
- Restricted currency options to **LKR (`Rs.`)** and **INR (`₹`)**.

## [1.0.0] - 2026-12-16

### Added
- Initial open-source Jetpack Compose release of **Motoveyn** for the Bajaj Pulsar NS200 BS6 segmented LCD cluster.
- Home Cockpit, Fuel & Efficiency tracker, Garage & Maintenance gauges, Service Log, Document Vault, Repair Checklist, BLE Scanner, Diagnostics Simulator, Material You dynamic theme, OLED Dark Mode, and automated GitHub APK release workflow.
