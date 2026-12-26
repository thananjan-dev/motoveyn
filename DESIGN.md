---
name: Motoveyn
description: Offline-first Android companion for the Bajaj Pulsar NS200 BS6 segmented LCD
colors:
  canvas-dark: "#000000"
  canvas-light: "#FFFFFF"
  bento-dark: "#1E2023"
  bento-light: "#F4F3EF"
  sheet-dark: "#101113"
  sheet-light: "#FFFFFF"
  accent-dark: "#FF995F"
  accent-light: "#A4400C"
  control-stroke-dark: "#767E8A"
  control-stroke-light: "#687382"
  lcd-glass-dark: "#080B10"
  lcd-glass-light: "#DDE7F3"
  lcd-lit-dark: "#CFE6FF"
  lcd-lit-light: "#0F2D4A"
  lcd-ghost-dark: "#1A2431"
  lcd-ghost-light: "#C5D4E6"
  lcd-rail-dark: "#6E95BF"
  lcd-rail-light: "#3D638A"
  lcd-alert-dark: "#FF8A80"
  lcd-alert-light: "#B3261E"
  ok-container-dark: "#183629"
  ok-ink-dark: "#7EE0AD"
  ok-container-light: "#D7F2E3"
  ok-ink-light: "#0D5232"
  error-container-dark: "#3B1214"
  error-ink-dark: "#FFB4AB"
  error-container-light: "#FCE8E6"
  error-ink-light: "#7A1C16"
typography:
  title-root:
    fontFamily: "Roboto, sans-serif"
    fontSize: "27sp"
    fontWeight: 700
    letterSpacing: "-0.6sp"
  title-sub:
    fontFamily: "Roboto, sans-serif"
    fontSize: "22sp"
    fontWeight: 700
    letterSpacing: "-0.6sp"
  section:
    fontFamily: "Roboto, sans-serif"
    fontSize: "17sp"
    fontWeight: 600
  metric:
    fontFamily: "Roboto, sans-serif"
    fontSize: "20sp"
    fontWeight: 600
  body:
    fontFamily: "Roboto, sans-serif"
    fontSize: "14sp"
    fontWeight: 400
  label:
    fontFamily: "Roboto, sans-serif"
    fontSize: "12sp"
    fontWeight: 600
  lcd-readout:
    fontFamily: "Roboto Mono, monospace"
    fontSize: "34sp"
    fontWeight: 700
rounded:
  lcd-well: "12dp"
  control: "14dp"
  bento: "20dp"
  sheet: "24dp"
  dock: "38dp"
  pill: "999dp"
spacing:
  tight: "8dp"
  card-pad: "14dp"
  gutter: "19dp"
  section-gap: "20dp"
components:
  button-primary:
    backgroundColor: "{colors.accent-light}"
    textColor: "{colors.canvas-light}"
    rounded: "{rounded.control}"
    padding: "12dp 16dp"
  button-secondary:
    backgroundColor: "transparent"
    textColor: "{colors.lcd-lit-light}"
    rounded: "{rounded.control}"
    padding: "12dp 16dp"
  lcd-card-dark:
    backgroundColor: "{colors.bento-dark}"
    textColor: "{colors.lcd-lit-dark}"
    rounded: "{rounded.bento}"
    padding: "14dp"
  lcd-card-light:
    backgroundColor: "{colors.bento-light}"
    textColor: "{colors.lcd-lit-light}"
    rounded: "{rounded.bento}"
    padding: "14dp"
  status-pill-synced:
    backgroundColor: "{colors.ok-container-light}"
    textColor: "{colors.ok-ink-light}"
    rounded: "{rounded.pill}"
    padding: "4dp 10dp"
---

# Design System: Motoveyn

## Overview

**Creative North Star: "Pocket Instrument Cluster"**

Motoveyn treats the Android companion as a calm, hardware-faithful extension of the Bajaj Pulsar NS200 BS6 cockpit. In OLED Dark Mode, pure black surfaces disappear behind soft ambient bike lighting and a negative backlit LCD inset. In Light Mode, clean daylight surfaces pair with a positive reflective silver-ice LCD inspired by real motorcycle glass in sunlight.

Material You dynamic color (Android 12+) themes actions, active navigation pills, switches, and progress tracks automatically from the rider's wallpaper, while toggling Dynamic Color off restores the unified static Motoveyn orange accent.

**Key Characteristics:**
- Native Material 3 structure with floating pill dock (compact) and navigation rail (medium/expanded `>= 600 dp`).
- True polarity inversion between OLED negative LCD and Light reflective silver-ice LCD.
- Borderless bento cards with concentric inner LCD wells (`20 dp` outer -> `12 dp` inner).
- Unified 24-unit outline icon family (`RideIcons`).
- High-contrast `controlStroke` boundaries (`>= 3.0:1`) for gloved outdoor usability.

## Colors

Colors resolve through `LocalMotoveynColors` so dynamic Material You and static fallback share identical semantic roles with instant theme switching (no animated color smearing).

### Primary
- **Ignition Orange (Dark)** (`#FF995F`): Static dark primary accent and CTA fill when Dynamic Color is off.
- **Burnt Orange (Light)** (`#A4400C`): Static light primary accent and CTA fill when Dynamic Color is off.

### Neutral
- **OLED Canvas** (`#000000`) / **Daylight Canvas** (`#FFFFFF`): Root screen backgrounds.
- **Tonal Bento Surface** (`#1E2023` dark / `#F4F3EF` light): Borderless grouped cards; replaced by Material You `surfaceContainer` when Dynamic Color is active.
- **Control Stroke** (`#767E8A` dark / `#687382` light): Outlined buttons, steppers, unselected chips, inputs, and sheet close circles (`>= 3.98:1` against cards and sheets).

### LCD Hardware Palette
- **LCD Glass** (`#080B10` dark / `#DDE7F3` light): Inner segmented display well.
- **Lit Segment** (`#CFE6FF` dark / `#0F2D4A` light): Active 8-bar fuel segments and primary readouts (`15.40:1` dark, `11.24:1` light).
- **Ghost Segment** (`#1A2431` dark / `#C5D4E6` light): Inactive LCD track silhouette.
- **Spine Rail** (`#6E95BF` dark / `#3D638A` light): Iconic `/` -> `|` -> `\` hardware rail (`>= 5.0:1`).
- **Reserve Alert** (`#FF8A80` dark / `#B3261E` light): Lit Bar 1, pump glyph, and DTE readout at `<= 1 bar`.

### Status Containers
- **Synced / OK** (`#183629` / `#7EE0AD` dark; `#D7F2E3` / `#0D5232` light)
- **Reserve / Error** (`#3B1214` / `#FFB4AB` dark; `#FCE8E6` / `#7A1C16` light)

**The Polarity Rule.** Light Mode never embeds a dark-mode LCD box; it always renders the positive reflective silver-ice LCD (`#DDE7F3` glass with `#0F2D4A` dark segments).

**The Single Accent Rule.** Both Dynamic Color and Static Fallback bind `action`/`onAction` directly to `colorScheme.primary`/`colorScheme.onPrimary` so primary buttons, active dock pills, and switches speak one color.

## Typography

**Body / UI Font:** Android system sans (`Roboto`).
**Measurement Font:** System monospace (`Roboto Mono`) reserved strictly for tabular numeric fuel/bar readouts and BLE device identifiers.

### Hierarchy
- **Root Screen Title** (`700`, `27 sp`, `-0.6 sp` tracking): Top toolbar titles (`Pulsar NS200`, `Fuel`, `Garage`, `Settings`).
- **Subscreen Title** (`700`, `22 sp`, `-0.6 sp` tracking): Detail screens with Back arrow.
- **Section Title** (`600`, `17 sp`): Content group headers above hairline-divided list rows.
- **Metric Value** (`600`, `20 sp`): Odometer, range, average mileage, and cost per km.
- **Body & List Title** (`400–600`, `14–15 sp`): Controls, settings rows, helper copy.
- **Readable Label Floor** (`600`, `12 sp`): Status pills, metadata captions, and secondary labels.

## Layout

- **Compact width (`< 600 dp`):** Floating pill `MotoveynBottomBar` with 4 destinations + raised center `Navigate` action, horizontal swipe, and long-press shortcuts.
- **Medium/Expanded width (`>= 600 dp`):** Start-edge `MotoveynNavigationRail` (`88 dp` wide) with top `Navigate` FAB; content column centered at `maxWidth = 720 dp`.
- **Insets:** Edge-to-edge with `statusBarsPadding()`, `navigationBarsPadding()`, `displayCutoutPadding()`, and `imePadding()`.
- **Rhythm:** `19 dp` screen horizontal gutter, `8 dp` tight row gaps, `14 dp` card padding, `20 dp` bottom scroll clearance.

## Elevation & Depth

Tonal layering carries hierarchy inside screens (canvas -> bento card -> inset LCD well) without arbitrary drop shadows. Floating navigation (`MotoveynBottomBar`, `2–4 dp`) and transient Snackbars (`4 dp`) are the only elevated chrome.

## Shapes

- **Concentric LCD Card:** `20 dp` outer bento radius enclosing a `12 dp` inner LCD well.
- **Controls & Inputs:** `14 dp` buttons, chips, and outlined text fields.
- **Modal Sheets:** `24 dp` top corners with `40 × 4 dp` drag handle.
- **Navigation Dock:** `38 dp` capsule with `30 dp` inner active tab indicator.
- **Status Pills & Snackbars:** `999 dp` full capsules.

## Components

- **NS200 8-Bar Fuel Gauge (`FuelClusterGauge.kt`):** Authentic DPMC silhouette (1 wide top-flared F bar, 5 rectangular middle bars, 2 angled lower E parallelograms, `/` -> `|` -> `\` rail, pump glyph). Supports empty, synced, estimated, and `<= 1 bar` reserve states (with reduced-motion-gated `1200 ms` pulse).
- **Match Fuel Bars Sheet:** Material 3 `ModalBottomSheet` combining a tappable live LCD preview, `selectableGroup()` 2-row `0–8` chip grid (`>= 48 dp` tall), underlined exact-litres mode switch, and bordered `48 dp` Close button.
- **Adaptive Navigation (`NavigationDock.kt`):** `MotoveynBottomBar` (compact) and `MotoveynNavigationRail` (`>= 600 dp`) sharing identical destinations, outline icons, haptics, and long-press shortcuts (`Fuel` -> Log refuel, `Garage` -> Log service).
- **Snackbars (`MainActivity.kt`):** Transient feedback positioned above the bottom dock (`98 dp` offset) or bottom edge (`24 dp` in rail mode) so headers are never obscured.
- **List Rows & Toggles (`MotoveynComponents.kt`):** Hairline-divided `>= 48–49 dp` rows with unified outline icons and Material 3 switches.

## Do's and Don'ts

### Do:
- **Do** keep all touch targets at least `48 × 48 dp` with `>= 8 dp` separation for gloved use.
- **Do** use `controlStroke` (`#767E8A` dark / `#687382` light) on outlined controls, inputs, and unselected chips.
- **Do** pair `pressScale(0.96f)` with `LocalIndication.current` so touch ripples and keyboard focus stay intact.
- **Do** honor `rememberReducedMotion()` (`ANIMATOR_DURATION_SCALE == 0f`) across pulses, pill swaps, dock motion, and snackbars.
- **Do** format distances with thousands separators (`12,289 km`) and use Unicode arrows (`→`).

### Don't:
- **Don't** render a dark LCD box inside Light Mode.
- **Don't** place feedback banners over top app bar titles.
- **Don't** nest bordered cards inside bordered cards; use tonal fill + hairline dividers.
- **Don't** animate theme switches across colors.
- **Don't** duplicate fuel sorting inside `LogRefuelScreen`; keep sort controls inline on `FuelScreen`.
