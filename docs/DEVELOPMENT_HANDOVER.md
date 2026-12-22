# LumaOS — Persistent Development Handover

Last updated: **22 December 2026**

Always treat the repository (`origin/main`) as the source of truth.

## Current State

| Field | Value |
|---|---|
| Repository | `https://github.com/2022Brave/LumaOS` (`origin`) |
| Upstream reference | `lordnordic-debug/StradaOS` (`upstream` — never push here) |
| Production branch | `main` (`99136d2f` — LumaOS **`2.7.0`**, `versionCode: 36`, **PUBLISHED**) |
| Pending PR | `PR #64` — `feature/v2.8.0-shortcuts-rhd-diagnostics` (`2.8.0`, `versionCode: 37`, CI run `51108106904`) |
| Active development branch | `feature/v2.9.0-families-nightdim-routepoi` |
| Target release version | **`2.9.0`** (`versionCode: 38`) |
| Latest published signed OTA | **`v2.7.0`** (`LumaOS-2.7.0.apk`, SHA-256 verified, published `2026-12-22T16:23:24Z`) |
| Package ID | `com.lumaos.launcher` (`.debug` suffix for dev builds) |
| SDK range | `minSdk 28` / `targetSdk 35` / `compileSdk 36` |
| Primary target hardware | Blaupunkt Palm Bay 1000 (Android 11 marketing version, **SDK 28**, 8 cores, 3814 MiB RAM, OpenGL ES 3.2, 1280×800 @ 288 dpi ≈ `711×444 dp` landscape, 60 Hz, no exposed sensors, no verified CANbus) |

## Completed in `v2.9.0` Batch (`feature/v2.9.0-families-nightdim-routepoi`)
- **Unified `CockpitStatusStrip` across all visual families** (`JoinedCockpit.kt`, `FamilyCockpit.kt`, `Cockpit.kt`): clock, date, weather, `Wi‑Fi`/`BT` pill badges, GPS accuracy dot, and Control Centre shortcut now render cleanly inside safe panel areas across `ATLAS`, `APEX`, `MONOLITH`, `CONTINUUM`, `MERIDIAN`, `HORIZON`, `CRIMSON`, `ORBITAL`, `TRACKLINE`, and `AQUA` (gated at `height >= 360.dp` to keep short split screens roomy).
- **Quick `Home`/`Work` shortcuts in `HORIZON` & `AQUA`**: idle wide consoles (`height >= 380.dp`) surface 1-tap `Home`/`Work` destinations matching `SIGNATURE`.
- **Night-glare basemap dimming** (`DashboardPolicy.kt`, `LiveMap.kt`, `ControlCentre.kt`, `MainActivity.kt`): configurable `Off` / `15%` / `30%` / `45%` non-interactive black scrim over dark-mode OpenFreeMap/offline tiles so arrows, routes, and controls stay crisp on dark highways (`mapNightDimAlpha` returns `0f` in Light mode; zero MapLibre recreation or touch interception; SDK 28 friendly).
- **Route-ahead `QUICK_POIS` bias** (`LumaViewModel.kt`, `MainActivity.kt`): when active route match is confirmed, `searchPoi` biases Photon OSM queries ahead along the route via `PitSearch.anchor(route, progress.alongM)` and surfaces `"Biased ahead along active route"` in `Search`.
- **Non-blocking vehicle & setup overview** (`Settings` root bottom card + `Settings › Permissions` live access summary): shows active vehicle make, palette/mode, RHD/LHD side, location permission, and notification listener state with 1-tap actions — placed below `SettingsSection.entries` so existing layout order and tests remain intact.
- **Warning & CI hygiene**: replaced deprecated `MapLibreMapOptions()` with `MapLibreMapOptions.createFromAttributes(context)` and `LocalClipboardManager` with Android `ClipboardManager`; upgraded GitHub Actions workflow (`lumaos-build.yml`) from deprecated Node 20 actions (`checkout@v4`, `setup-java@v4`, `upload-artifact@v4`, `download-artifact@v4`) to Node 24 majors (`checkout@v5`, `setup-java@v6`, `upload-artifact@v7`, `download-artifact@v8`).
- **Tests**: added `MapNightDimAndStatusTest.kt`.

## Completed in `v2.8.0` Batch (PR `#64` · `8215db02`)
- Fresh-install Škoda Signature default (`make = 1`, `palette = 0` only when unset); `RecentDestinations` (max 10, dedup, `Clear`); `Home`/`Work` shortcuts & `QUICK_POIS` (`Fuel`, `Parking`, `Coffee`, `Food`, `Hospital`, `EV Charge`); `LauncherCatalog` recent apps (max 6) & preferred music player; truthful `Wi‑Fi`/`BT` status polling; RHD/LHD ergonomics toggle; `SportDial` daylight contrast polish; redacted `DiagnosticsSummary` copy card; `enableEdgeToEdge()`.

## Completed in `v2.7.0` Batch (Merged PR `#63` · `99136d2f` · Released `v2.7.0`)
- P0 recomposition isolation (`ImmersiveIdleObserver`), edge-to-edge zero-inset `Scaffold`, flush dock rail + smooth overlay motion, OTA `StatFs` storage guard / sanitized notes / `COLUMN_REASON` mapping / safe verified-APK reuse; P1 upgraded `GuidanceListener` (`RemoteViews` fallback, `EXTRA_*` keys, `when` timestamp, 4 s active polling), `com.mapmyindia.maps` alias, `activeProviders` switch pill, dual-facet chevron vehicle arrow, bounded `speedAwareZoom()`; P2 palette-derived Light mode, `SignatureSurface` optical rims, `CockpitStatusStrip`, `AnimatedContent` speed digits.

## Architectural Decisions (Preserved)
- No USB-drive music/video playback (explicitly excluded).
- Only 2 music player styles: `IMMERSIVE` and `LUMA_GLASS`.
- Single `movableContentOf` `MapLibre` `MapView` shared across `Cockpit` and `Map` (OpenGL path kept for SDK 28 head units).
- Zero fabricated telemetry, lane guidance, traffic, speed limits, or external route geometry.
- Zero parked/GPS lockouts on appearance settings or OTA.
- Free/open-source resources only (MapLibre, OpenFreeMap, OSM, Photon, Valhalla, OSRM).

## Pending Priorities (Next Batches)
- **P3/P4**:
  - Optional open-source bundled automotive display font (verify OFL/Apache license before embedding).
  - Route-aware corridor ranking badge / quick ETA preview on `QUICK_POIS` results when navigating.
  - Persistent in-app diagnostics log ring buffer (opt-in local, redacted, zero uploads) for debugging Blaupunkt GPS/external-nav issues without `adb`.
  - Advanced AGSL/Liquid Glass polish gated strictly behind API 33+ and `PerformancePolicy` thermal/RAM checks.
  - Triage stale Dec 14–16 PRs `#5`–`#41` (only close with owner confirmation).

## Physical-Device Verification Required (Do Not Infer From CI)
- **Blaupunkt Palm Bay 1000** (SDK 28, 1280×800 @ 288 dpi, 4 GB RAM): signed OTA upgrade (`v2.6.0 → v2.7.0+`) without uninstalling, zero flickering during touch/immersive/theme changes, live Google Maps / Waze / Mappls notifications (incl. `RemoteViews`), directional chevron arrow & flyover/parallel-road driving, `CockpitStatusStrip` readability across cockpit families, night map dimmer comfort, landscape music playback & Bluetooth reconnect, 30–60 min frame pacing/memory check.
- **Samsung Galaxy S24+** (Exynos, high refresh rate, cutout): edge-to-edge cutouts, 90–120 Hz, rotation continuity.
- **OPPO Find X10** & **2027 120 Hz tablet**: adaptive scaling & thermal recovery.

## Test Results
- `v2.7.0` `main` signed OTA release CI (`51106296587`): **PASS** (`verify` + API 28, 30, 35 + `signed-release` published `v2.7.0`).
- `v2.8.0` PR `#64` local JVM unit tests: **PASS** (47 suites, 205 tests, 0 failures, 0 errors, 0 skipped); CI run `51108106904` running.
- `v2.9.0` local JVM unit tests & APK compilation: **PASS** (48 suites, 209 tests, 0 failures, 0 errors, 0 skipped; `:app:assembleDebug` and `:app:assembleDebugAndroidTest` succeeded in 1m 33s; zero warnings in modified files).
- Physical-device verification: **PENDING**.
