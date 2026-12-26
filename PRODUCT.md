# Product

<!-- impeccable:product-schema 1 -->

## Platform

android

## Users
Riders of the **2025 Bajaj Pulsar NS200 BS6** (dual-channel ABS) with the monochrome segmented LCD Bluetooth cluster, using their Android phone before and after rides to navigate, monitor bike health, track fuel, and keep documents offline.

## Product Purpose
Motoveyn replaces sluggish, account-gated stock motorcycle companion apps with a fast, offline-first Kotlin and Jetpack Compose cockpit that mirrors Google Maps/Waze turn-by-turn navigation, WhatsApp/cellular caller ID, and handlebar controls onto the NS200 cluster while keeping fuel, service, rides, parking, and documents on the rider's device.

## Positioning
Built specifically around the 2025 Bajaj Pulsar NS200 BS6 OTC Engineering BLE protocol and its authentic 8-bar segmented LCD fuel gauge. Zero cloud sync, zero logins, zero analytics, and encrypted local `.pnav` backups.

## Operating Context
- **Outdoors & daylight:** Checking bike status, matching fuel bars after a fill, reading range, or opening documents in bright sunlight (Light mode with positive reflective silver-ice LCD).
- **Night & gloved riding:** Quick glance checks before/after rides on OLED screens (OLED Dark mode with pure black canvas, negative backlit LCD, and 48 dp+ gloved touch targets).
- **On-bike BLE bridge:** Phone stays in pocket/mount while the cluster shows turns, caller names, and receives handlebar M-button actions.
- **Reference material:** Official 45-page DPMC Sri Lanka NS200 owner's manual (May 2025) bundled offline after SHA-256 verification.

## Capabilities and Constraints
- **Package & compatibility:** `com.motoveyn.app`; Android 9+ release APK with v3 signing lineage (`motoveyn-vX.Y.Z.apk`) and separate Android 8 APK (`motoveyn-vX.Y.Z-android8.apk`).
- **Data preservation:** Never lose existing ride, fuel, service, parking, settings, or vault data across updates. Older preferences and `.pnav` backups remain readable.
- **Fuel gauge:** 8-bar NS200 BS6 LCD mirror (`12 L` tank, `3 L` reserve warning), inline `−/+` stepper, interactive `Match fuel bars` sheet (`0–8` bars or exact litres), and full-tank auto-sync on refuel (`8/8 bars`). Backdated refuels must not overwrite today's active gauge.
- **Maintenance intervals:** Alternating Normal / Full service every `2,500 km`; Engine Oil (`20W-50`) every `2,500 km` (DPMC manual p. 34); Chain Lube every `500 km`; Air Filter every `10,000 km`.
- **Currencies:** Live `LKR` (`Rs.`) and `INR` (`₹`).
- **Releases:** Published exclusively through GitHub Actions (`release-apk.yml`) with verified SHA-256 checksums.

## Brand Commitments
- **Name:** Motoveyn (`moto` bold, `veyn` light accent).
- **Iconography:** Unified 24-unit outline vector set (`RideIcons`).
- **Voice:** Direct, calm, rider-facing copy with concrete units (`km`, `L`, `km/L`, `PSI`) and zero hype or filler.
- **Disclaimer:** Independent open-source MIT project, not affiliated with Bajaj Auto Ltd. or OTC Engineering.

## Evidence on Hand
- Bundled DPMC Sri Lanka NS200 owner's manual (`ns200-dpmc-2025.pdf`, fetched and SHA-256 verified during Gradle build).
- Tested on real hardware (`CPH2219`, Android 13) with both `Motoveyn` release and side-by-side `Motoveyn Debug` builds.
- Automated JVM regression suite (`43` unit tests covering protocol/navigation, rides, backups, service schedule, garage records, and fuel gauge).
- Live bike road checks remain explicitly tracked as open in `AGENTS.md` (battery indication, turn geometry, false arrivals, reconnects, WhatsApp messages, ended/missed calls).

## Product Principles
1. **Offline & private by default:** Every feature works without accounts or servers.
2. **Preserve rider history:** Every update is additive and backward-compatible.
3. **Glanceable under real light:** Distinct Light reflective and OLED Dark negative LCD palettes.
4. **Hardware truth over guesses:** Match the real NS200 BS6 8-bar silhouette and DPMC 2,500 km intervals.
5. **Restraint over clutter:** One primary action per card; progressive disclosure for secondary tasks.

## Accessibility & Inclusion
- Minimum `48 × 48 dp` touch targets for gloved operation.
- WCAG AA text contrast (`>= 4.5:1`) and non-text control/LCD contrast (`>= 3.0:1`) in both Light and OLED Dark modes.
- Native TalkBack roles (`Role.Tab`, `Role.RadioButton`, `Role.Switch`), `selectableGroup()` announcements, and explicit `contentDescription` on icon-only controls.
- Respects Android `ANIMATOR_DURATION_SCALE` (reduced motion) across transitions, snackbars, dock pills, and the low-reserve pulse.
