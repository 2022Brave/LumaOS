# LumaOS — Persistent Development Handover

Last updated: **22 December 2026**

Always treat the repository (`origin/main`) as the source of truth.

## Current State

| Field | Value |
|---|---|
| Repository | `https://github.com/2022Brave/LumaOS` (`origin`) |
| Upstream reference | `lordnordic-debug/StradaOS` (`upstream` — never push here) |
| Production branch | `main` (`da2a039b` — Batch 2 code merged; `v2.8.0` tag conflicted with inherited StradaOS tag!) |
| Active development branch | `feature/v3.0.0-milestone` |
| Target release version | **`3.0.0`** (`versionCode: 39` — escapes inherited StradaOS tags `v2.8.0`–`v2.51.0`) |
| Latest published signed OTA | **`v2.7.0`** (`LumaOS-2.7.0.apk`, `versionCode: 36`, SHA-256 verified, published `2026-12-22T16:23:24Z`) |
| Package ID | `com.lumaos.launcher` (`.debug` suffix for dev builds) |
| SDK range | `minSdk 28` / `targetSdk 35` / `compileSdk 36` |
| Primary target hardware | Blaupunkt Palm Bay 1000 (Android 11 marketing version, **SDK 28**, 8 cores, 3814 MiB RAM, OpenGL ES 3.2, 1280×800 @ 288 dpi ≈ `711×444 dp` landscape, 60 Hz, no exposed sensors, no verified CANbus) |

## Crucial Versioning Note (22 December 2026)
- `origin/refs/tags/` contains inherited upstream StradaOS tags **`v2.8.0` through `v2.51.0`** (with zero matching LumaOS GitHub Releases).
- `signed-release` failed safely on `main` run `51109677621` with `Tag exists without a matching completed release` for `v2.8.0` (never overwriting tags).
- **Resolution**: Do NOT delete or rewrite inherited tags. LumaOS permanently jumps its release line to **`v3.0.0`** (`versionCode: 39`, strictly `> 36` from published `v2.7.0`), verified free across `origin/refs/tags/` (`v3.0.0`, `v3.1.0`, `v3.2.0`, ...). Both `UpdatePolicy.newer()` and `scripts/release-policy.sh` / `scripts/check-upgrade-apks.sh` enforce monotonic `versionCode` and semver progression cleanly.

## Included in `v3.0.0` Milestone (`versionCode: 39` — Batches 2, 3, 4 & 5)
- **Batch 2 (already merged on `main` `da2a039b`, PR `#64` green CI `51108106904`)**:
  - Fresh-install Škoda Signature default (`make = 1`, `palette = 0` only when unset).
  - `RecentDestinations` (max 10, dedup, `Clear`), `Home`/`Work` shortcuts, `QUICK_POIS` (`Fuel`, `Parking`, `Coffee`, `Food`, `Hospital`, `EV Charge`).
  - `LauncherCatalog` recent apps (max 6) & preferred music player; `Wi‑Fi`/`BT` status polling; RHD/LHD ergonomics toggle; `SportDial` daylight contrast; redacted `DiagnosticsSummary` copy card; `enableEdgeToEdge()`.
- **Batch 3 (PR `#65` green CI `51109827467` with Node 24 actions)**:
  - Unified `CockpitStatusStrip` (with tinted `Wi‑Fi`/`BT` pills) across all visual families (`ATLAS`, `APEX`, `MONOLITH`, `CONTINUUM`, `MERIDIAN`, `HORIZON`, `CRIMSON`, `ORBITAL`, `TRACKLINE`, `AQUA`).
  - `Home`/`Work` shortcuts on `HORIZON` & `AQUA`.
  - Night-glare basemap dimming (`Off`/`15%`/`30%`/`45%`) in `LiveMap`, `ControlCentre`, and `Settings › Cockpit`.
  - Route-ahead `QUICK_POIS` bias via `PitSearch.anchor`; non-blocking `Vehicle & setup overview` card in `Settings` root & live access summary in `Settings › Permissions`.
  - Removed deprecated `MapLibreMapOptions()` and `LocalClipboardManager`; upgraded CI workflow actions to Node 24 (`checkout@v5`, `setup-java@v6`, `upload-artifact@v7`, `download-artifact@v8`).
- **Batch 4 (`3673351f`)**:
  - Redacted bounded 50-event local diagnostic ring buffer (`EventLog.kt`) across `EXT_NAV`, `MEDIA`, `GPS`, `OTA`, and `ROUTE` with `Refresh` / `Copy events` / `Clear` in `Settings › Advanced`.
  - Waze / Mappls / MapmyIndia / Navigation generic title bugfix in `GuidanceListener.kt` via `isGenericNavTitle()`.
  - Interactive active media session switcher (`MediaBridge.selectSession` + `MusicPanel` player chips).
  - Truthful route-corridor distance badges (`"<X> ahead · <Y> off route"`) on `QUICK_POIS` results during active navigation.
- **Batch 5 polish (`feature/v3.0.0-milestone`)**:
  - 48 dp clear (`×`) buttons on `Apps`, `Search`, and `Saved` input fields; primary accent borders on pinned apps in `AppDrawer`.
  - Installed `versionCode` display & clearer `DownloadManager` resume messaging in `UpdatePanel`.
  - External ETA appended on compact `PersistentGuidanceCapsule` displays when missing from notification detail text.

## Previously Released: `v2.7.0` (`99136d2f`, PR `#63`)
- P0 recomposition isolation (`ImmersiveIdleObserver`), edge-to-edge zero-inset `Scaffold`, flush dock rail + smooth overlay motion, OTA `StatFs` storage guard / sanitized notes / `COLUMN_REASON` mapping / safe verified-APK reuse; P1 upgraded `GuidanceListener`, `com.mapmyindia.maps` alias, `activeProviders` switch pill, dual-facet chevron vehicle arrow, bounded `speedAwareZoom()`; P2 palette-derived Light mode, `SignatureSurface` optical rims, `CockpitStatusStrip`, `AnimatedContent` speed digits.

## Architectural Decisions (Preserved)
- No USB-drive music/video playback (explicitly excluded).
- Only 2 music player styles: `IMMERSIVE` and `LUMA_GLASS`.
- Single `movableContentOf` `MapLibre` `MapView` shared across `Cockpit` and `Map` (OpenGL path kept for SDK 28 head units).
- Zero fabricated telemetry, lane guidance, traffic, speed limits, or external route geometry.
- Zero parked/GPS lockouts on appearance settings or OTA.
- Free/open-source resources only (MapLibre, OpenFreeMap, OSM, Photon, Valhalla, OSRM).

## Pending Priorities (`v3.1.0+`)
- Optional open-source bundled automotive display font (verify OFL/Apache license).
- Advanced AGSL/Liquid Glass polish gated strictly behind API 33+ and `PerformancePolicy` thermal/RAM checks.
- Triage stale Dec 14–16 PRs `#5`–`#41` (only close with owner confirmation).

## Physical-Device Verification Required (Do Not Infer From CI)
- **Blaupunkt Palm Bay 1000** (SDK 28, 1280×800 @ 288 dpi, 4 GB RAM): signed OTA upgrade (`v2.7.0 → v3.0.0`) without uninstalling, zero flickering during touch/immersive/theme changes, live Google Maps / Waze / Mappls notifications (review `Recent diagnostic events` in `Settings › Advanced`), directional chevron arrow & flyover/parallel-road driving, `CockpitStatusStrip` readability across all families, night map dimmer comfort, multi-player switching & Bluetooth reconnect, 30–60 min frame pacing/memory check.
- **Samsung Galaxy S24+** (Exynos, high refresh rate, cutout): edge-to-edge cutouts, 90–120 Hz, rotation continuity.
- **OPPO Find X10** & **2027 120 Hz tablet**: adaptive scaling & thermal recovery.

## Test Results
- `v2.7.0` `main` signed OTA release CI (`51106296587`): **PASS** (`v2.7.0` published).
- `v2.8.0` PR `#64` CI (`51108106904`): **PASS** (`verify` + API 28, 30, 35); `main` `signed-release` (`51109677621`) stopped on pre-existing StradaOS `v2.8.0` tag.
- `v2.9.0` PR `#65` CI (`51109827467`): **PASS** (`verify` + API 28, 30, 35; Node 24 actions verified zero deprecation warnings).
- `v3.0.0` local JVM unit tests & APK compilation: **PASS** (49 suites, 211 tests, 0 failures, 0 errors, 0 skipped; `:app:assembleDebug` and `:app:assembleDebugAndroidTest` succeeded in 1m 12s with zero compiler warnings).
- Physical-device verification: **PENDING**.
