# EnforceDoze — Agent & Contributor Guide

## UI Design & Code Quality Contract

This project strictly follows the shared specification in `my-designs`:
- Design System: [`../my-designs/android.md`](../my-designs/android.md)
- Code Quality & Architecture: [`../my-designs/code-quality.md`](../my-designs/code-quality.md)

### Mandatory Rules (Do Not Violate)
0. **Guidance, Not Rigid Mockups:** The HTML studies and Hero/FloatingTabs examples in `my-designs` are **directional guidance**, not final screens to copy verbatim. Always design around each screen's real task with cleaner hierarchy — use Hero/FloatingTabs *only* where they genuinely help.
1. **Material 3 Expressive Native:** Use `MaterialExpressiveTheme`, `MotionScheme.expressive()`, `MaterialShapes`, `Icons.Rounded.*` / `Icons.AutoMirrored.Rounded.*`, and downloadable `Roboto Flex` + `Roboto Mono`.
2. **Tonal Separation — Zero Boxy Borders:** Never add `1.dp` `outlineVariant` borders to `ConnectedGroup` rows, Hero cards, or normal status pills. Use `surfaceContainerLow` + `AppSpacing.ConnectedGap` (`3.dp`) + `24.dp` outer / `6.dp` inner corners. Reserve `1.dp` borders strictly for `OutlinedButton`, text fields, and standalone high-risk warning callouts.
3. **Exact Spacing Tokens:** Use `AppSpacing` (`16.dp` screen gutter, `24.dp` section gap, `20.dp` below hero/tabs, `16×14.dp` row padding, `40.dp` icon well, `48.dp` min touch target, `56.dp` primary action). No arbitrary odd dp literals.
4. **TopAppBar & Hero Discipline:** Max 1 borderless status pill in TopAppBar (never duplicate a polygon icon next to it). Hero detail pill must stay 1 short line (`maxLines = 1, overflow = Ellipsis`) with `48.dp` bottom reserve above floating tabs. Derive hero badge color from theme (`status.warningContainer` / `tertiaryContainer`), never hardcoded `#FFE096`. Floating tab capsule uses `surfaceContainerHigh` in dark mode (`surface` in light mode) with `shadowElevation = 4.dp` and `tonalElevation = 3.dp`.
5. **Restrained Status Badges:** Do not put green `SAFE` pills on every normal toggle row. Show compact badges only for `Caution`, `High Risk`, or non-default states.
6. **File-Size Limit:** Target `120–260` lines/file. Soft ceiling `350` lines. **Hard max `400` lines** — split screens into `ui/screens/<feature>/{Screen,Sections,Dialogs,State,ViewModel}.kt` and services into engine/receiver/notification helpers.
7. **Canonical `ui/theme/` & `ui/components/`:** Keep `Color.kt`, `Fonts.kt`, `Motion.kt`, `Shapes.kt`, `Spacing.kt`, `Type.kt`, `Theme.kt` separate and identical in structure across all apps.
8. **Compose & Comments:** Use `@Immutable` state, `collectAsStateWithLifecycle()`, `key` + `contentType` in lazy lists, `LocalReducedMotion`, and `WindowInsets.safeDrawing` once at root `Scaffold`. Add concise KDoc on public components/states/workarounds; inline comments explain *why*, never *what*.
9. **Adaptive Icons:** Always ship 3-layer `VectorDrawable` icons (`background`, `foreground`, API 33+ `evenOdd` `monochrome`) — never raster PNG mipmaps.
10. **Verify Before Done:** Run `./gradlew testDebugUnitTest assembleDebug` and visually check Light, Dark, AMOLED, `200%` font scale, RTL, and bottom-scroll clearance.

### Project-Specific Notes
- Preserve GPLv3 license headers wherever already present. **Never copy GPLv3+ code into MIT `zax4r0-suite`.**
- Do not modify privileged execution semantics (Porter SDK, Root, ADB), permissions, or signing config during UI/refactor work.

## `zax4r0-suite` & Hand-in-Hand Integration
- **Shared library:** `dev.zax4r0.suite:suite-ipc:1.0.0` (MIT repo [`zax4r0/zax4r0-suite`](https://github.com/zax4r0/zax4r0-suite), published to `mavenLocal()` and JitPack `v1.0.0`).
- **Security model:** All 5 suite apps share the same signing certificate globally for both debug & release builds (`~/.gradle/init.d/zax4r0-release-signing.gradle`) and communicate strictly via **explicit package-targeted broadcasts** gated by `dev.zax4r0.suite.permission.IPC` (`protectionLevel="signature"`). Always degrade gracefully when sibling apps are not installed.
- **This app's role (Consumer + Emitter):**
  - `SuiteDozeBridge.kt` + manifest-declared `SuiteHoldReceiver` handle `HOLD_ACQUIRE` / `HOLD_RELEASE` using a thread-safe, idempotent, monotonic `elapsedRealtime()` `HoldRegistry` with clamped TTL expiry (so crashed senders never leak holds).
  - `ForceDozeService.kt` gates `enterDoze` on `HoldFlags.DOZE` and gates `radioController.enterDozeHandleNetwork(...)` on `HoldFlags.RADIO_TOGGLES`. Re-triggers Doze when the last hold expires while screen is off.
  - Emits `DOZE_STATE_CHANGED` (`IDLE`, `LIGHT_IDLE`, `ACTIVE`) to `DroidMode` so `SmartNetwork` pauses HTTP 204 latency micro-probes during Deep Doze.
- **Privilege & toolchain:** Pure **Porter SDK (`0.9.1`)** (no legacy Shizuku). Baseline: Gradle `9.9.3`, AGP `9.4.1`, Kotlin `2.4.21` (built-in), `compileSdk 37`, `compose-bom 2026.09.00`, `material3 1.5.0`.
- **No-root ADB note:** Without root, at least one of USB Debugging (`adb_enabled`) or Wireless Debugging (`adb_wifi_enabled`) must stay ON so `adbd`'s cgroup keeps Porter alive.
- **Device install safety:** Always target `--user 0` when installing via `adb` (never Private Space `user 10`).
