# EnforceDoze — Agent & Contributor Guide

## UI Design & Code Quality Contract

This project strictly follows the shared specification in `my-designs`:
- Design System: [`../my-designs/android.md`](../my-designs/android.md)
- Code Quality & Architecture: [`../my-designs/code-quality.md`](../my-designs/code-quality.md)

### Mandatory Rules (Do Not Violate)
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
- Preserve GPLv3 license headers wherever already present.
- Do not modify privileged execution semantics (Porter SDK, Root, ADB), permissions, or signing config during UI/refactor work.
