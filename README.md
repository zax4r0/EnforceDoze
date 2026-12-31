# EnforceDoze

A modernized **Material 3 Expressive** fork of [Akylas/EnforceDoze](https://github.com/Akylas/EnforceDoze) (originally forked from [ForceDoze](https://github.com/theblixguy/ForceDoze)) built with **Jetpack Compose**, **direct Porter SDK** support (no legacy Shizuku), **device-aware safe defaults** (protecting Pixel screen-off fingerprint unlock), **Android 15–18 Private Space detection**, and **Android 17/18 compatibility**.

EnforceDoze puts your phone into Deep Doze shortly after screen-off so apps can't drain battery in your pocket, while still allowing periodic maintenance windows for messages and syncs.

---

## Screenshots

*Captured on Google Pixel 10 Pro XL (Android 17 Beta · Material 3 Expressive dark theme with Material You dynamic colors)*

| Home · Overview | Home · Access | Home · Tools |
| :---: | :---: | :---: |
| ![Home Overview](docs/screenshots/01-home-overview.png) | ![Home Access](docs/screenshots/02-home-access.png) | ![Home Tools](docs/screenshots/03-home-tools.png) |

| Settings · Core | Settings · Radios | Battery Stats | Doze Tunables |
| :---: | :---: | :---: | :---: |
| ![Settings Core](docs/screenshots/04-settings-core.png) | ![Settings Radios](docs/screenshots/05-settings-radios.png) | ![Battery Stats](docs/screenshots/06-battery-stats.png) | ![Doze Tunables](docs/screenshots/07-doze-tunables.png) |

---

## Download

Get the latest APK from the **[Releases page](https://github.com/zax4r0/EnforceDoze/releases/latest)**.

> **Setup tip:** For full non-root Quick Doze, radio toggles, and Private Space filtering, install [Porter](https://porter.darken.eu/) (works with official and custom Porter builds — EnforceDoze detects Porter by its declared `*.porter.permission.API` permission rather than a hardcoded package name).

---

## What's New in v2.0.0

- **Material 3 Expressive UI/UX (`my-designs`)**
  - Single-activity Jetpack Compose app using `MaterialExpressiveTheme`, `MotionScheme.expressive()`, downloadable **Roboto Flex** / **Roboto Mono**, Material You dynamic colors, AMOLED pure black dark mode, and live `ANIMATOR_DURATION_SCALE` reduced-motion support.
  - Illustrated hero cards with overlapping **floating tab capsules**, **connected preference surfaces** (`24dp` outer / `6dp` inner / `3dp` gaps), single-target switch rows with morphing `42dp` icon wells, adaptive `NavigationRail` on wide screens (`>= 720dp`), and a new **12-petal scalloped adaptive launcher icon** with a disjoint `evenOdd` monochrome layer.
- **Direct Porter SDK Integration (No Legacy Shizuku)**
  - Removed all `dev.rikka.shizuku` dependencies, `libsuperuser`, `jcenter()`, `material-dialogs`, and `nanotasks`.
  - Connects directly via `com.github.d4rken-org.porter-api:sdk-extras:0.9.1` and detects any compatible Porter build by permission.
- **Device-Aware Safe Defaults & Pixel Screen-Off Fingerprint Fix**
  - Automatically enables **Quick Doze** (`useQuickDoze = true`) on Android 15+ so movement doesn't break Doze *without* calling `dumpsys sensorservice restrict`.
  - Applies a **30s settle delay** on Pixel (15s on other fingerprint devices), keeps `disableMotionSensors`, `turnOffAllSensorsInDoze`, `turnOffBiometricsInDoze`, `turnOnBatterySaverInDoze`, and `waitForUnlock` **OFF** by default, and always restores sensors/biometrics on `ACTION_SCREEN_ON`.
  - Auto-selects and auto-grants core permissions (`DUMP`, `WRITE_SECURE_SETTINGS`, `READ_PHONE_STATE`, `POST_NOTIFICATIONS`, Doze whitelist) when Porter or Root connects.
- **Material Green / Yellow / Red Safety Indicators**
  - Every toggle, action, delay preset, and Doze tunable is labeled with plain-English explanations and fixed semantic colors: **Green (Safe)**, **Yellow (Caution)**, and **Red (High Risk)**.
- **Android 15–18 Private Space Detection & Filtering**
  - Detects `android.os.usertype.profile.PRIVATE` (and restricted Work Profiles) via `dumpsys user`, excludes Private Space apps from Doze lists by default, and exposes a **Private Space filter chip** inside Whitelist and Blocklists when unlocked and shell-accessible.
- **Android 17 & Android 18 Readiness**
  - Targets `compileSdk = 37` / `targetSdk = 37` (`minSdk = 24`), lean single-handler `ForceDozeService` with `PROPERTY_SPECIAL_USE_FGS_SUBTYPE`, modern `cmd sensor_privacy` and `cmd power set-mode`, `device_config put device_idle` namespace fix, `FileProvider` + explicit URI grants for log sharing, and predictive back support.
- **Critical Upstream Fixes**
  - Fixed stuck Battery Saver/radios when stopped with screen off (#30), Quick Settings tile desync (#37), lockscreen-glance state overwrite under Wait for Unlock (#39), OPPO/Xiaomi ADB grant tip (#50), stuck motion sensors breaking tap-to-wake and auto-brightness (#120), ColorOS 17 `cmd deviceidle whitelist` parsing (#121), plus resolved legacy Shizuku/crash/scaling/log-export issues (#6, #19, #20, #69, #72, #100).

---

## Feature Matrix

| Feature | ADB Only | Porter (Non-Root) | Root (SU) |
| --- | :---: | :---: | :---: |
| **Quick Doze (Android 15+, Fingerprint Safe)** | ❌ | ✅ | ✅ |
| **Custom Doze Tunables (`device_config`)** | ✅ | ✅ | ✅ |
| **Doze Whitelist Management** | Manual ADB | ✅ | ✅ |
| **Disable Wi-Fi / Mobile Data / BT / GPS** | ❌ | ✅ | ✅ |
| **Disable Airplane Mode / Battery Saver** | ❌ | ✅ | ✅ |
| **App Suspension & Notification Blocklists** | ❌ | ✅ | ✅ |
| **Private Space Detection & Filter** | ❌ | ✅ (when unlocked) | ✅ |
| **Hotspot / Music / Charging Smart Exceptions** | ✅ | ✅ | ✅ |
| **Tasker & Automation Broadcasts** | ✅ | ✅ | ✅ |

---

## Permissions

- `DUMP` & `WRITE_SECURE_SETTINGS` — Read Doze/user state, enable Quick Doze, and write `device_config device_idle` tunables (auto-granted via Porter/Root or one-time ADB).
- `READ_PHONE_STATE` — Pause Doze radio toggles during active voice calls.
- `POST_NOTIFICATIONS` — Optional persistent Doze stats and paused-state notifications.
- `REQUEST_IGNORE_BATTERY_OPTIMIZATIONS` — Keep EnforceDoze reliable across wakeups.
- `QUERY_ALL_PACKAGES` — Populate Whitelist and Blocklist app pickers.
- `WRITE_SETTINGS` *(optional)* — Only needed for the legacy auto-rotate/brightness workaround.
- `PACKAGE_USAGE_STATS` *(optional)* — Only needed for foreground-app protection when non-privileged.
- Notification Listener *(optional)* — Only needed for music playback detection.

---

## Building from Source

### Requirements
- JDK 17
- Android SDK Platform 37 (`compileSdk = 37`, `targetSdk = 37`, `minSdk = 24`)

### Commands
```bash
./gradlew testDebugUnitTest assembleDebug
```

Release builds support external signing via `-PuseExternalSigning` with `RELEASE_KEYSTORE`, `RELEASE_KEYSTORE_PASSWORD`, `RELEASE_KEYSTORE_ALIAS`, and `RELEASE_KEY_PASSWORD`.

---

## License & Credits

Licensed under **GPL v3**.

- Upstream: [Akylas/EnforceDoze](https://github.com/Akylas/EnforceDoze) · Original: [theblixguy/ForceDoze](https://github.com/theblixguy/ForceDoze)
- Direct Porter API SDK: [d4rken-org/porter-api](https://github.com/d4rken-org/porter-api)
- Design System: [zax4r0/my-designs](https://github.com/zax4r0/my-designs)
