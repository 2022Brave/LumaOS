# LumaOS — Persistent Development Handover

Last updated: **22 December 2026**

This file tracks the authoritative repository state so development can resume cleanly across sessions without duplicating work. Always treat the repository (`origin/main`) as the source of truth.

## Current State

| Field | Value |
|---|---|
| Repository | `https://github.com/2022Brave/LumaOS` (`origin`) |
| Upstream reference | `lordnordic-debug/StradaOS` (`upstream` — never push here) |
| Production branch | `main` (`2d1071f9` — LumaOS `2.6.0`, `versionCode: 35`) |
| Active development branch | `feature/v2.7.0-cockpit-extnav-ota` |
| Target release version | **`2.7.0`** (`versionCode: 36`) |
| Latest published signed release | `v2.6.0` (`LumaOS-2.6.0.apk`, 66.6 MB, published `2026-12-21T06:34:35Z`) |
| Latest green `main` CI run | `50742503097` (`verify`, `android-runtime` API 28/30/35, `signed-release`) |
| Package ID | `com.lumaos.launcher` (`.debug` suffix for dev builds) |
| SDK range | `minSdk 28` / `targetSdk 35` / `compileSdk 36` |
| Primary target hardware | Blaupunkt Palm Bay 1000 (Android 11 marketing version, **SDK 28**, 8 cores, 3814 MiB RAM, OpenGL ES 3.2, 1280×800 @ 288 dpi ≈ `711×444 dp` landscape, 60 Hz, no exposed sensors, no verified CANbus) |

## Historical Context & Stale PRs
- Open/draft PRs `#5`–`#41` date from 14–16 Dec 2026 (prior to v2.1.3–v2.6.0) and are superseded by merged PRs `#43`–`#62`.
- GitHub Issues are disabled on this repository.
- LumaSENSE diagnostic text files were not found in Google Drive; hardware observations are recorded in [`HEAD-UNIT-COMPATIBILITY.md`](HEAD-UNIT-COMPATIBILITY.md).

## Completed in `v2.7.0` Batch (`feature/v2.7.0-cockpit-extnav-ota`)

### P0 — Flicker Isolation, Layout Gaps & OTA Hardening
- Extracted `ImmersiveIdleObserver` leaf composable in `MainActivity.kt` so `activity.touchEpoch` / `touchInProgress` no longer recompose root `LumaApp`, `Settings`, `Map`, or `Cockpit` on every touch.
- Deduplicated `DevicePerformance` snapshot writes to prevent redundant 3 s recompositions.
- Switched `Scaffold` to `WindowInsets(0, 0, 0, 0)` so `Cockpit`, `Map`, and `Music` render edge-to-edge vertically behind transparent system bars with zero top/bottom gaps and zero resize flicker during system-bar transitions; non-map task pages (`Search`, `Saved`, `Apps`, `Control`, `Settings`) keep steady vertical system-bar / IME insets.
- Eliminated the 6 dp left-dock gutter (`dockReserve` matched to exact `68.dp` vertical / `59.dp`/`53.dp` horizontal dock size) and enabled smooth `CubicBezierEasing(0.22f, 1f, 0.36f, 1f)` dock overlay motion (`200 ms` on `overlayMap` when motion level > 0, `0 ms` for reduced motion).
- Hardened `OtaUpdater.kt`, `OtaController.kt`, `UpdatePolicy.kt`, and `UpdatePanel.kt`:
  - `StatFs` storage headroom validation before download and staging verification.
  - Specific error messages preserved (storage full, HTTP error, size mismatch, SHA-256 mismatch, package/version/signer mismatch) instead of swallowing into a generic string.
  - GitHub release notes sanitized (internal `versionCode`/`Commit` stripped) and persisted/displayed in `UpdatePanel`.
  - Android `DownloadManager.COLUMN_REASON` codes mapped to human-readable status text.
  - Added one-tap `Retry check` on error; already-verified APK avoids unnecessary re-copy while still re-checking hash, package, version, and pinned cert before install.
  - Security checks (`UpdatePolicy.SIGNER`, HTTPS-only URL, package, `versionCode`, `BuildConfig.DEBUG` guard) remain strictly enforced.
- Cleaned up Kotlin 2.2 warnings in `OfflineGraph.kt`, `Cockpit.kt`, and deprecated `Locale` constructor in `MainActivity.kt`.

### P1 — External Navigation (Google Maps / Waze / Mappls), Arrow Marker & Map Polish
- Upgraded `GuidanceListener.kt`:
  - Extracts `EXTRA_TITLE_BIG`, `EXTRA_TEXT_LINES`, `EXTRA_INFO_TEXT`, `EXTRA_SUMMARY_TEXT`, plus checks `FLAG_FOREGROUND_SERVICE` alongside `FLAG_ONGOING_EVENT`.
  - Safe bounded `RemoteViews` text fallback (public `RemoteViews.apply()`, capped at 60 views / 8 strings) when Maps/Waze custom notifications omit standard text extras.
  - Uses `maxOf(sbn.postTime, validNotificationWhen)` so in-place ongoing notification updates compete accurately.
  - Added `GuidanceRefreshHealth` tolerance (matches `MediaRefreshHealth`) so transient `activeNotifications` nulls do not clear live guidance.
  - Adaptive polling: `4 s` while external guidance is active, `15 s` when idle; immediate refresh triggered when `MainActivity` resumes.
- Upgraded `core/Navigation.kt`:
  - Added legacy `com.mapmyindia.maps` alias for `Provider.MAPPLS` (and added to `AndroidManifest.xml` `<queries>`).
  - Tracked `activeProviders: Set<Provider>` on `ExternalNavigationSession` while strictly preserving explicit provider filter semantics (tested in `ExternalGuidanceRegressionTest` & `NavigationTest`).
  - Expanded turn/distance regexes for Google Maps / Waze / Mappls and Indian road wording (`head`, `stay`, `bear`, `flyover`, `underpass`, `service road`, `ramp`, `min`/`hr`/`ETA`).
  - Added truthful `parseExternalTelemetry()` extracting distance/duration/ETA only when explicitly present in notification text.
- Added live `Notification access: Connected / Not connected` status + one-tap `Enable` button in `Settings > Navigation` (`ExternalProviderControls`).
- Added one-tap `"Use <provider>"` switch pill in `NavigationIsland` and `PersistentGuidanceCapsule` when an unselected navigator is active behind a filter.
- Upgraded `navigationArrowSprite()` to a crisp dual-facet metallic silver + theme-accent automotive chevron with drop shadow and specular spine (cached bitmap, zero ongoing GPU cost; ringed neutral arrow preserved when course is unknown).
- Added bounded `speedAwareZoom()` helper in `MapTracking.kt` (yields immediately to manual zoom/pinch gestures until recenter), refined route casing/halo contrast, and smoothed map-control overlay fades.
- Expanded conservative `manoeuvreGlyph()` parsing for Indian/Maps phrasing (`sharp left/right`, `slight left/right`, `stay left/right`, `take the exit left/right`, `take a U-turn`, `exit the roundabout`, `take the flyover straight ahead`).

### P2 — Light/Day Mode, Surfaces, Dock & Live Cockpit Status
- Fixed `Theme.kt` Light mode: derived daylight ink and neutral container surfaces per palette instead of hardcoding dark-green ink (`#17211b`) across non-green OEM themes.
- Updated `SignatureSurface.kt` for dark/light optical clarity (removed chalky white inner rims in daylight mode, refined hairline borders).
- Redesigned `PremiumDock.kt` as a flush seamless edge-to-edge automotive rail with hairline divider and animated accent pill bar.
- Added isolated leaf composable `CockpitStatusStrip` in `EmeraldConsole.kt` displaying live clock, date, reliable weather (when enabled), GPS accuracy dot, and quick Control Centre pill without recomposing map/media on every second tick.
- Upgraded `SpeedWings` daylight contrast and added subtle `AnimatedContent` digit transitions in `SignatureSpeed` (instant at motion level 0).
- Enabled pinned favourite shortcut pill on `711×444 dp` Blaupunkt console when idle (`availableHeight >= 380.dp`).

## Architectural Decisions (Preserved)
- No USB-drive music/video playback (explicitly excluded).
- Only 2 music player styles: `IMMERSIVE` and `LUMA_GLASS`.
- Single `movableContentOf` `MapLibre` `MapView` shared across `Cockpit` and `Map` (OpenGL path kept for SDK 28 head units).
- Zero fabricated telemetry, lane guidance, traffic, speed limits, or external route geometry.
- Zero parked/GPS lockouts on appearance settings or OTA.
- Free/open-source resources only (MapLibre, OpenFreeMap, OSM, Photon, Valhalla, OSRM).

## Pending Priorities (Next Batches)
- **P2/P3**:
  - First-run non-blocking manufacturer/theme onboarding flow (without blocking launcher smoke tests or overwriting existing prefs).
  - Visual polish pass across the secondary cockpit families (`CRIMSON`, `HORIZON`, `ORBITAL`, `TRACKLINE`, `AQUA`, `MONOLITH`, `CONTINUUM`, `MERIDIAN`, `ATLAS`, `APEX`) for Light mode & `711×444 dp`.
  - App drawer recent apps & customizable quick actions strip; optional `Home` / `Work` shortcuts on `Map` & `Cockpit` search strip.
  - Cleanup/triage decision on stale open PRs `#5`–`#41` (requires owner confirmation before closing).
- **P4**:
  - Advanced AGSL/Liquid Glass polish gated strictly behind API 33+ and `PerformancePolicy` thermal/RAM checks.
  - Custom bundled automotive font (check open-source license, e.g., Plus Jakarta Sans / Inter / Space Grotesk).
  - Route-aware fuel/parking/food suggestions and search history (`recent destinations`).

## Physical-Device Verification Required (Do Not Infer From CI)
- **Blaupunkt Palm Bay 1000** (SDK 28, 1280×800 @ 288 dpi, 4 GB RAM):
  - Install/upgrade via signed OTA from `v2.6.0` -> `v2.7.0` without uninstalling; verify preferences & saved places preserved.
  - Verify zero flickering during touch, scrolling Settings, auto-immersive enter/exit, and dark/light theme switches.
  - Verify live **Google Maps**, **Waze**, and **Mappls** notifications appear immediately (including builds using custom `RemoteViews`), and verify quick-switch pill when a provider filter is set.
  - Verify directional chevron arrow rotation, route clarity, automatic rerouting, and flyover/parallel-road handling on Noida / Haridwar / Delhi–Dehradun Expressway drives.
  - Verify `CockpitStatusStrip` legibility, Music player in landscape (Spotify / YouTube Music / Bluetooth reconnect), and sustained 30–60 min frame pacing/memory stability.
- **Samsung Galaxy S24+** (Exynos, high refresh rate, cutout): verify edge-to-edge cutout safety, 90–120 Hz behavior, portrait ↔ landscape continuity motion.
- **OPPO Find X10** & **2027 120 Hz tablet**: verify adaptive scaling and thermal recovery.

## Test Results
- Automated shell checks (`test-verify-signer.sh`, `test-release-policy.sh`, `test-release-checksum.sh`): **PASS**
- Local JVM unit tests (`:app:testDebugUnitTest`): **PASS** (46 suites, 201 tests, 0 failures, 0 errors, 0 skipped)
- Local APK compilation (`:app:assembleDebug :app:assembleDebugAndroidTest`): **PASS**
- Emulator instrumentation tests (API 28, 30, 35): run on GitHub Actions PR.
- Physical-device verification: **PENDING** (never claim physical fixes solely from green CI).
