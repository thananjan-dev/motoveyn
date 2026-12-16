# Motoveyn — NS200 Companion App

An open-source, privacy-first Android companion app rebuilt from [PulsarNav](https://github.com/nikhilmaity00/pulsarnav) in **Jetpack Compose (Native Kotlin)**, tailored primarily for the **2025 Bajaj Pulsar NS200 BS6 (Segmented LCD · OTC Engineering BLE)**.

Zero accounts. Zero cloud lock-in. Zero Google Maps API keys.

---

## Key Architectural & Product Decisions

| Area | Decision | Rationale |
| :--- | :--- | :--- |
| **Target Motorcycle** | **2025 Bajaj Pulsar NS200 BS6** (Segmented LCD, OTC BLE) | Primary daily rider target. Supports **Segmented LCD**, **Auto-Detect**, and optional **Color TFT** override while automatically hiding TFT-only Wi-Fi screens in LCD mode. |
| **Framework** | **Jetpack Compose (Native Kotlin + Material 3)** | Fastest startup, native 60/120Hz rendering, smallest APK, and direct zero-bridge access to Android BLE GATT, `NotificationListenerService`, Foreground Services, Telephony, and MediaSession. |
| **Target Device** | **OPPO F19** (6.43" AMOLED, `1080 × 2400 px`, 20:9) | UI designed at exact **`360 × 800 dp`** (`3x` density) with top-left punch-hole camera clearance and Android/ColorOS gesture navigation spacing. |
| **Design Language** | **Warm Minimalist + Material You Dynamic Color** | Warm tonal header, rising white rounded sheet (`28dp`), soft bento cards with circular arc gauges, authored `1.75px` vector icons, WCAG AA ≥4.5:1 contrast, and dynamic accent theming derived from the phone's Android **Material You** wallpaper palette (`dynamicLightColorScheme` / `dynamicDarkColorScheme`) with Terracotta fallback. |
| **Official Brand Logo** | **NS200 Ribbon + Space Grotesk (Bold / Light)** | Minimalist Pulsar NS200 side-profile vector paired with `moto` (Space Grotesk Bold) + `veyn` (Space Grotesk Light). All accent strokes & `veyn` tint dynamically to the phone's **Material You** accent color (including Android 13+ themed monochrome launcher icon). Assets saved in `assets/brand/`. |
| **Navigation Cost** | **Zero API Keys (100% Free)** | Intercepts live **Google Maps** & **Waze** turn-by-turn notifications via Android `NotificationListenerService` and launches routes via standard Android intents—no Google Cloud billing or SDK keys required. |
| **WhatsApp Call Bridge** | **Full Caller ID + Handlebar Answer/Decline** | Extends beyond stock Bajaj Ride Connect & PulsarNav by intercepting WhatsApp / WhatsApp Business `CATEGORY_CALL` notifications, mirroring caller names (`NAME (WA)`) to the NS200 LCD via BLE, and firing notification `PendingIntent` actions from the handlebar switch. |
| **Currencies** | **USD (`$`) · LKR (`Rs.`) · INR (`₹`)** | Switchable in **Settings**; dynamically updates Fuel Logs, Cost/km, and default petrol prices. |
| **Privacy & Storage** | **100% Offline-First + AES-256-GCM** | Local encrypted Document Vault (Digital Glovebox), password-derived (PBKDF2) `.pnav` backup/restore, QR device migration, PII-redacted debug logs, and zero telemetry. |

---

## Figma Design Reference

- **Figma File (15 OPPO F19 Screens — Warm Minimalist + Material You UI):**
  https://www.figma.com/design/iN2z90owtfT3OLNGHr2O5u?node-id=7-2
- **Canvas:** **NS200 — Warm Minimalist UI** (`360 × 800 dp` OPPO F19 20:9 layout, 15 complete screens)

### Designed Screens (15 Total)

**Row 1 — Core Daily Riding**
1. **01 / Home (Cockpit)** — BLE connection pill, circular-arc `Next turn` (`<100m` blink) & `Fuel range` bento cards, active Google Maps & WhatsApp Call bridges, and interactive **Media Controls** (track info, progress bar, Previous / Pause / Next linked to handlebar switchgear).
2. **02 / WhatsApp & Cellular Call** — Incoming caller ID, live **NS200 LCD cluster preview** (`RAHUL (WA)`), glove-friendly `Answer`, `Decline`, and `Riding SMS` buttons, plus handlebar switchgear hints.
3. **03 / Fuel & Efficiency** — Multi-currency KPIs (shown in **LKR `Rs.`**), average mileage & cost/km arc gauges, 6-refuel trend chart, and recent refuels.
4. **04 / Garage & Glovebox** — NS200 BS6 (2025) specs (`14,820 km`, `25/28 PSI`, `20W-50`), **Chain Lube (500 km)**, **Engine Oil**, **Air Filter Inspection**, and Glovebox quick links.
5. **05 / Settings & Currency** — **USD (`$`) / LKR (`Rs.`) / INR (`₹`)** currency switcher + toggles for WhatsApp Voice Calls, Cellular Caller ID, Auto-Connect on Ignition, and `<100m` Proximity Blink.
6. **06 / Document Vault (Glovebox)** — Dedicated AES-256 offline storage for **RC Book / Registration**, **Bike Insurance**, **PUC & Revenue License**, and **Driving License (MCWG)**, with PDF/Photo upload and `.pnvault` backup.

**Row 2 — Onboarding, Navigation, Maintenance & Diagnostics**
7. **07 / Onboarding & Bike Setup** — Model selector (`Bajaj Pulsar NS200 BS6 2025`), `Segmented LCD / Auto-Detect / Color TFT` switcher, Region/Currency, Google Maps vs. Waze, and non-blocking `BT / GPS / NOTIF` readiness pills.
8. **08 / Navigation Hub & Search** — Persistent destination search bar, active ETA/reroute/stop card, 5 quick shortcuts (**Home**, **Work**, **Petrol**, **Nearest Hospital**, **Bajaj Service**), and Recent & Favorite routes.
9. **09 / Log Refuel & Sort** — Backdateable date picker, Litres, Expense, Odometer, automatic chronological tank-to-tank `km/L`, and all **5 sort modes** (`Newest`, `Oldest`, `Odometer`, `Fuel Expense`, `Fuel Efficiency`).
10. **10 / Repair Tasks & Issues** — Open & completed counters with checkable repair checklist (add, edit, complete, remove).
11. **11 / Backup & QR Migration** — **AES-256-GCM + PBKDF2** `.pnav` export/restore, offline **QR Device Migration**, and zero-account / zero-telemetry guarantee.
12. **12 / Diagnostics & BLE Labs** — **NS200 LCD Simulator** (`Left`, `Right`, `U-Turn`, `Roundabout Exit 2`, `<100m Blink`, `WA Call`), live **Protocol Packet Inspector**, and **PII-Redacted Debug Log** export.

**Row 3 — Pairing, AMOLED Night Mode & Emergency**
13. **13 / BLE Device Scanner** — Live OTC BLE cluster scanner (`BAJAJ_NS200_4F2A`, `PULSAR_OTC_91C0`), RSSI signal bars, Auto-Reconnect on Ignition toggle, and Demo Mode.
14. **14 / OLED Dark Mode (AMOLED)** — True `#000000` AMOLED Night Cockpit optimized for the OPPO F19's 6.43" OLED screen, dynamically bound to the **Material You** accent variable.
15. **15 / Warnings & Emergency SOS** — Non-blocking `BT OFF` / `GPS OFF` / `PERMS NEEDED` hardware badges, offline-capable Disconnected Bike state, and regional quick-dial (**Police SOS 119/112**, **Ambulance 1990**, **Bajaj RSA 1033**, **Share Live GPS**).

---

## Planned Android Project Structure (`d:\Projects\NS200-MOD`)

- `core/protocol` — OTC Engineering BLE packet builder, safety rules, `<100m` proximity blink & keepalive state machine
- `core/ble` — `BajajBleManager`, `BikeBleForegroundService`, ignition auto-connect receiver
- `core/notifications` — `NotificationListenerService` for Google Maps, Waze, WhatsApp/Cellular Calls (`PendingIntent` answer/decline), SMS & WhatsApp message alerts
- `core/data` — Offline local storage, Currency/Settings DataStore (`USD` / `LKR` / `INR`), Fuel & Maintenance repositories, AES-256-GCM Document Vault & `.pnav` backup
- `ui/theme` — Warm Minimalist & OLED Dark Compose themes (`360 × 800 dp` responsive tokens)
- `ui/screens` — All 12 Jetpack Compose screens matching the Figma specifications

---

## Attribution & License

Built upon clean-room reverse-engineering work from [nikhilmaity00/pulsarnav](https://github.com/nikhilmaity00/pulsarnav) (MIT License).
