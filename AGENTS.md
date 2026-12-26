# Motoveyn development handoff

Motoveyn is a Kotlin and Jetpack Compose companion for the Bajaj Pulsar NS200 BS6 segmented LCD. The Android package is `com.motoveyn.app`. Preserve existing ride, fuel, service, parking, settings and vault data across updates.

## Start on a new PC

1. Clone `https://github.com/thananjan-dev/motoveyn.git` and open the repository root in Android Studio. For an existing checkout, check `git status -sb` before pulling. Preserve uncommitted work.
2. Install JDK 17, Android SDK Platform 37, Build Tools 36.0.0 and Android Platform Tools. Let Android Studio create `local.properties` for the local SDK or set `ANDROID_HOME`. Use the checked-in Gradle wrapper.
3. Allow network access on the first build. Gradle downloads dependencies and the DPMC manual. The manual task verifies its SHA-256 before packaging. Keep that check intact.
4. Run `.\gradlew.bat testDebugUnitTest assembleDebug` in PowerShell or `./gradlew testDebugUnitTest assembleDebug` on macOS or Linux. Use an emulator or separate test phone for debug installs.
5. Install GitHub CLI and run `gh auth login` if you need to inspect Actions or download release assets. Sign in to Git on this PC. No signing key is needed on a developer machine.

Read [README.md](README.md), [CHANGELOG.md](CHANGELOG.md) and the latest commits before starting. Check `app/build.gradle.kts` for the current version and `gh release view` for the published version. They can differ during development.

## Where to work

Under `app/src/main/java/com/motoveyn/app/`:

- `MainActivity.kt` wires the app shell and navigation. The dock and shared outline icons live in `ui/components/NavigationDock.kt` and `RideIcons.kt`.
- `ui/screens/` contains Home, navigation, Fuel, Garage, Settings and related screens. Use the shared colours in `ui/theme/MotoveynTheme.kt` so dynamic colour covers actions, tabs, surfaces and controls.
- `viewmodel/`, `data/` and `model/` manage user state. Keep older saved records readable. Test changes to backup and restore with disposable data.
- `service/` handles navigation, notifications and calls. Check `protocol/` for cluster packets and `ble/` for delivery, retries and connection state. Add regression coverage under `app/src/test/`.

For UI changes, follow [.agents/rules/impeccable-design.md](.agents/rules/impeccable-design.md). Set up Impeccable and Antislop on the new PC. The preferred workflow is Impeccable Distill and polish with an Antislop audit during implementation. Check light and OLED modes with dynamic colour both on and off. Preserve the soft lighting behind the bike, outline icons, centre navigation action, dock swipe and long-press shortcuts. Use synthetic data for public screenshots.

## Publish through GitHub Actions only

1. When a release is requested, bump both version fields in `app/build.gradle.kts`. Add a matching `## [X.Y.Z] - YYYY-MM-DD` section to `CHANGELOG.md` and update the README download links. Check tests and `git diff --check`.
2. Push the version change to `main` when authorised. Leave the tag and release creation to [release-apk.yml](.github/workflows/release-apk.yml). Creating the tag first causes the workflow to skip publication. Do not upload locally signed APKs.
3. Use `gh run list --workflow release-apk.yml --limit 3` and `gh run watch RUN_ID --exit-status`. Verify the release notes, both APKs and their checksums. Check that GitHub Actions uploaded the assets. For a failed run, inspect `gh run view RUN_ID --log-failed` before retrying.
4. GitHub secrets hold the permanent signing credentials. Keep the tracked public signing lineage intact. Never commit keystores, passwords, local SDK paths, ride exports or personal logs. Do not regenerate the signing key for a new workstation.

## Update a rider's phone

Only install when requested. Verify the intended device with `adb devices -l`. Check the existing package, version and ride totals first. Use the verified GitHub release APK for Android 9+ or the separate `-android8.apk` for Android 8. Confirm its SHA-256 against the published checksum.

Run `adb -s SERIAL install -r APK_PATH` with the selected serial and file. If Android rejects the signature or version, stop and diagnose it. Never uninstall, clear storage or force a downgrade to make an update work. Verify the installed version, launch the app and compare Garage and Ride history with the previous totals.

## Handoff at v1.3.0

On 2026-12-26, the rider’s Android 13 phone was updated in place via `adb install -r` from the local build to [Motoveyn v1.3.0](https://github.com/thananjan-dev/motoveyn/releases/tag/v1.3.0) (version code 10), built and signed by [GitHub Actions](https://github.com/thananjan-dev/motoveyn/actions/runs/51070538790). No reinstall is needed when switching development PCs.

Both builds use the same version code. The installed APK matched the published Android 9+ APK SHA-256 `73644ff87a8177cfcc0667791169c9b47f09db5eb77c5dd36719c6c394631cae`. After launch, the ride count, recorded distance, riding time, odometer, service record count and vault file count all matched the pre-update values. Read fresh totals from the phone before the next update.

The 26 unit tests passed. UI and ride retention were checked on an Android 13 phone. Live bike checks remain open for battery indication, turn geometry, false arrivals, reconnects, WhatsApp messages, ended calls and missed calls. Verify Home and Work with saved addresses on the intended Maps account. Keep these separate from unit-test results.
