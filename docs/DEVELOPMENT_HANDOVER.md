# LumaOS — Persistent Development Handover

Last updated: **22 December 2026**

Always treat the repository (`origin/main`) as the source of truth.

## Current State

| Field | Value |
|---|---|
| Repository | `https://github.com/2022Brave/LumaOS` (`origin`) |
| Upstream reference | `lordnordic-debug/StradaOS` (`upstream` — never push here) |
| Production branch | `main` (`da2a039b` — LumaOS **`2.8.0`**, `versionCode: 37`, PR `#64` merged; signed OTA CI run `51109677621` running) |
| Pending PR | `PR #65` — `feature/v2.9.0-families-nightdim-routepoi` (`2.9.0`, `versionCode: 38`, CI run `51109827467` running) |
| Active development branch | `feature/v2.10.0-eventlog-mediaswitch-corridor` |
| Target release version | **`2.10.0`** (`versionCode: 39`) |
| Latest confirmed published signed OTA | **`v2.7.0`** (`LumaOS-2.7.0.apk`, SHA-256 verified, published `2026-12-22T16:23:24Z`) |
| Package ID | `com.lumaos.launcher` (`.debug` suffix for dev builds) |
| SDK range | `minSdk 28` / `targetSdk 35` / `compileSdk 36` |
| Primary target hardware | Blaupunkt Palm Bay 1000 (Android 11 marketing version, **SDK 28**, 8 cores, 3814 MiB RAM, OpenGL ES 3.2, 1280×800 @ 288 dpi ≈ `711×444 dp` landscape, 60 Hz, no exposed sensors, no verified CANbus) |

## Completed in `v2.10.0` Batch (`feature/v2.10.0-eventlog-mediaswitch-corridor`)
- **Redacted local diagnostic event ring buffer** (`EventLog.kt`, `Settings › Advanced`): thread-safe bounded 50-event in-memory log covering `EXT_NAV`, `MEDIA`, `GPS`, `OTA`, and `ROUTE` lifecycle transitions — zero uploads, zero GPS coordinates, zero destination names, zero track titles, zero notification bodies — with `Refresh`, `Copy events`, and `Clear` controls for debugging head units without `adb`.
- **Waze / Mappls generic title bugfix** (`Navigation.kt`, `GuidanceListener.kt`): extracted `isGenericNavTitle()` so custom `RemoteViews` text replaces placeholder `"Waze"`, `"Mappls"`, `"MapmyIndia"`, `"Navigation"`, and `"Turn-by-turn"` titles just like `"Maps"` / `"Google Maps"`.
- **Interactive active media session switcher** (`MediaBridge.kt`, `MusicPanel.kt`): exposes `MediaSnapshot.sessions` (`MediaSessionChoice`), adds `MediaBridge.selectSession(packageName)`, and shows sleek player-switching chips in `MusicPanel` whenever two or more players expose active sessions (hidden on tiny compact tiles).
- **Route-corridor distance badges on `QUICK_POIS`** (`LumaViewModel.kt`, `MainActivity.kt`): ranks ahead corridor results via `PitSearch.rank` during active navigation, places them first above non-corridor online results, and displays truthful `"<X> ahead · <Y> off route"` badges (zero fabricated ETA/detour estimates).
- **Tests**: added `EventLogAndGuidanceTitleTest.kt`.

## Completed in `v2.9.0` Batch (PR `#65` · `31a714ed`)
- Unified `CockpitStatusStrip` (with tinted `Wi‑Fi`/`BT` pills) across all visual families; `Home`/`Work` shortcuts on `HORIZON` & `AQUA`; night-glare basemap dimming (`Off`/`15%`/`30%`/`45%`); route-ahead `QUICK_POIS` bias; non-blocking `Vehicle & setup overview` card in `Settings` root & live access summary in `Settings › Permissions`; removed deprecated `MapLibreMapOptions()` and `LocalClipboardManager`; upgraded CI workflow actions to Node 24 (`checkout@v5`, `setup-java@v6`, `upload-artifact@v7`, `download-artifact@v8`).

## Completed in `v2.8.0` Batch (Merged PR `#64` · `da2a039b`)
- Fresh-install Škoda Signature default; `RecentDestinations` (max 10, dedup, `Clear`); `Home`/`Work` shortcuts & `QUICK_POIS` (`Fuel`, `Parking`, `Coffee`, `Food`, `Hospital`, `EV Charge`); `LauncherCatalog` recent apps (max 6) & preferred music player; truthful `Wi‑Fi`/`BT` polling; RHD/LHD ergonomics toggle; `SportDial` daylight contrast; redacted `DiagnosticsSummary` copy card; `enableEdgeToEdge()`.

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
- Optional open-source bundled automotive display font (OFL/Apache verified license).
- Advanced AGSL/Liquid Glass polish gated strictly behind API 33+ and `PerformancePolicy` thermal/RAM checks.
- Triage stale Dec 14–16 PRs `#5`–`#41` (only close with owner confirmation).

## Physical-Device Verification Required (Do Not Infer From CI)
- **Blaupunkt Palm Bay 1000** (SDK 28, 1280×800 @ 288 dpi, 4 GB RAM): signed OTA upgrade without uninstalling, zero flickering during touch/immersive/theme changes, live Google Maps / Waze / Mappls notifications (review `Recent diagnostic events` in `Settings › Advanced` if anything misses!), directional chevron arrow & flyover/parallel-road driving, `CockpitStatusStrip` readability across all families, night map dimmer comfort, multi-player switching & Bluetooth reconnect, 30–60 min frame pacing/memory check.
- **Samsung Galaxy S24+** (Exynos, high refresh rate, cutout): edge-to-edge cutouts, 90–120 Hz, rotation continuity.
- **OPPO Find X10** & **2027 120 Hz tablet**: adaptive scaling & thermal recovery.

## Test Results
- `v2.7.0` `main` signed OTA release CI (`51106296587`): **PASS** (`v2.7.0` published).
- `v2.8.0` PR `#64` CI (`51108106904`): **PASS** (`verify` + API 28, 30, 35); `main` signed OTA CI `51109677621` running.
- `v2.9.0` PR `#65` local JVM unit tests: **PASS** (48 suites, 209 tests, 0 failures, 0 errors, 0 skipped); CI run `51109827467` running.
- `v2.10.0` local JVM unit tests & APK compilation: **PASS** (49 suites, 211 tests, 0 failures, 0 errors, 0 skipped; `:app:assembleDebug` and `:app:assembleDebugAndroidTest` succeeded in 1m 49s).
- Physical-device verification: **PENDING**.
