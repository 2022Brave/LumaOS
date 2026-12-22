# LumaOS — Persistent Development Handover

Last updated: **22 December 2026**

Always treat the repository (`origin/main`) as the source of truth.

## Current State

| Field | Value |
|---|---|
| Repository | `https://github.com/2022Brave/LumaOS` (`origin`) |
| Upstream reference | `lordnordic-debug/StradaOS` (`upstream` — never push here) |
| Production branch | `main` (`99136d2f` — LumaOS `2.7.0`, `versionCode: 36`, PR `#63` merged) |
| Active development branch | `feature/v2.8.0-shortcuts-rhd-diagnostics` |
| Target release version | **`2.8.0`** (`versionCode: 37`) |
| `v2.7.0` signed release CI | Run `51106296587` watching on `main` (previous published: `v2.6.0`) |
| Latest green PR CI run | `51104562669` (`PR #63` — `verify`, API 28/30/35 all **PASS**) |
| Package ID | `com.lumaos.launcher` (`.debug` suffix for dev builds) |
| SDK range | `minSdk 28` / `targetSdk 35` / `compileSdk 36` |
| Primary target hardware | Blaupunkt Palm Bay 1000 (Android 11 marketing version, **SDK 28**, 8 cores, 3814 MiB RAM, OpenGL ES 3.2, 1280×800 @ 288 dpi ≈ `711×444 dp` landscape, 60 Hz, no exposed sensors, no verified CANbus) |

## Completed in `v2.8.0` Batch (`feature/v2.8.0-shortcuts-rhd-diagnostics`)
- **Fresh-install Škoda Signature default**: defaults to `make = 1` (Škoda) and `palette = 0` (Škoda Signature) only when neither `luma_ui` nor legacy prefs specify a value; preserves all existing users' saved preferences.
- **Recent destinations history** ([`RecentDestinations.kt`](../app/src/main/java/com/lumaos/launcher/core/RecentDestinations.kt), [`RecentDestinationsStore.kt`](../app/src/main/java/com/lumaos/launcher/data/RecentDestinationsStore.kt)): bounded to 10 real destinations, deduplicated by coordinates/name, recorded on native or external navigation launch, shown in `Search` with a `Clear` action.
- **`Home` / `Work` shortcuts & `QUICK_POIS`**: resolves real `Home` / `Work` saved places; renders quick buttons on `Cockpit`, `Map` idle overlay, and `Search`; adds 1-tap `Fuel`, `Parking`, `Coffee`, `Food`, `Hospital`, and `EV Charge` Photon OSM searches (`LumaViewModel.searchPoi`).
- **ZomaOS-inspired launcher & media upgrades**: tracks up to 6 recently launched apps in `LauncherCatalog` with a `Recent` strip in `AppDrawer`; adds preferred music player assignment (`Apps › Customize`) and `Open player` shortcut in `MusicPanel` empty state; adds truthful `Wi-Fi` / `BT` status indicators to `CockpitStatusStrip` (polled lazily every 15 s while resumed).
- **Right-Hand-Drive (RHD) ergonomics preset**: 1-tap `Right-hand drive (RHD)` / `Left-hand drive (LHD)` toggle in `Settings › Cockpit` controlling console side in Signature split.
- **Daylight contrast polish**: updated `SportDial` (Crimson & Orbital) rings, glow, ticks, and `km/h` label for crisp daylight legibility.
- **Redacted diagnostics summary** ([`DiagnosticsSummary.kt`](../app/src/main/java/com/lumaos/launcher/core/DiagnosticsSummary.kt)): read-only `Device & runtime summary` card with 1-tap `Copy summary` in `Settings › Advanced` (zero GPS coordinates, zero device IDs, zero uploads).
- **Deprecation cleanup**: switched `MainActivity.onCreate()` to `enableEdgeToEdge()` while retaining `LAYOUT_IN_DISPLAY_CUTOUT_MODE_SHORT_EDGES` for API 28–29.

## Completed in `v2.7.0` Batch (Merged PR `#63` · `99136d2f`)
- **P0**: `ImmersiveIdleObserver` leaf recomposition isolation; deduplicated `DevicePerformance` snapshots; edge-to-edge zero-inset `Scaffold` with steady task-page vertical insets; flush `68.dp`/`59.dp` dock rail with smooth overlay slide motion; OTA `StatFs` headroom check, sanitized GitHub release notes, `DownloadManager.COLUMN_REASON` mapping, specific error preservation, retry button, and safe verified-APK reuse; Kotlin 2.2 `OfflineGraph` and `Locale` cleanup.
- **P1**: Enhanced `GuidanceListener` (`EXTRA_TITLE_BIG`, `EXTRA_TEXT_LINES`, `EXTRA_INFO_TEXT`, `EXTRA_SUMMARY_TEXT`, `FLAG_FOREGROUND_SERVICE`, safe bounded `RemoteViews` text fallback, `when` timestamping, `GuidanceRefreshHealth`, 4 s active polling, resume refresh); `com.mapmyindia.maps` alias; `activeProviders` tracking & 1-tap switch pill; Notification Access status badge in Settings; truthful `parseExternalTelemetry()`; dual-facet metallic automotive chevron arrow; expanded conservative `manoeuvreGlyph()` hints; bounded `speedAwareZoom()`.
- **P2**: Palette-derived daylight colors in `Theme.kt`; dark/light `SignatureSurface` optical rims; flush `PremiumDock` active accent bar; isolated leaf `CockpitStatusStrip`; daylight-safe `SpeedWings`; animated `SignatureSpeed` digits; pinned shortcut on `711×444 dp` console.

## Architectural Decisions (Preserved)
- No USB-drive music/video playback (explicitly excluded).
- Only 2 music player styles: `IMMERSIVE` and `LUMA_GLASS`.
- Single `movableContentOf` `MapLibre` `MapView` shared across `Cockpit` and `Map` (OpenGL path kept for SDK 28 head units).
- Zero fabricated telemetry, lane guidance, traffic, speed limits, or external route geometry.
- Zero parked/GPS lockouts on appearance settings or OTA.
- Free/open-source resources only (MapLibre, OpenFreeMap, OSM, Photon, Valhalla, OSRM).

## Pending Priorities (Next Batches)
- **P2/P3**:
  - `CockpitStatusStrip` integration in secondary cockpit families (`ATLAS`, `MONOLITH`, `CONTINUUM`, `HORIZON`, `CRIMSON`, `ORBITAL`, `TRACKLINE`, `AQUA`, `APEX`).
  - Route-aware fuel/parking/food suggestions from active route preview and optional night-map dimming slider.
  - Upgrade GitHub Actions from deprecated `actions/checkout@v4`, `setup-java@v4`, `upload-artifact@v4`, `download-artifact@v4` to Node 24-ready versions (`@v5`).
  - Triage stale Dec 14–16 PRs `#5`–`#41` (only close with owner confirmation).
- **P4**:
  - Advanced AGSL/Liquid Glass polish gated strictly behind API 33+ and `PerformancePolicy` thermal/RAM checks.
  - Custom bundled automotive font (open-source licensed).

## Physical-Device Verification Required (Do Not Infer From CI)
- **Blaupunkt Palm Bay 1000** (SDK 28, 1280×800 @ 288 dpi, 4 GB RAM): signed OTA upgrade without uninstalling, zero flickering during touch/immersive/theme changes, live Google Maps / Waze / Mappls notifications (incl. `RemoteViews`), directional chevron arrow & flyover/parallel-road driving, `CockpitStatusStrip` readability, landscape music playback & Bluetooth reconnect, 30–60 min frame pacing/memory check.
- **Samsung Galaxy S24+** (Exynos, high refresh rate, cutout): edge-to-edge cutouts, 90–120 Hz, rotation continuity.
- **OPPO Find X10** & **2027 120 Hz tablet**: adaptive scaling & thermal recovery.

## Test Results
- `v2.7.0` PR `#63` CI (`51104562669`): **PASS** (`verify` + `android-runtime` API 28, 30, 35)
- `v2.8.0` local JVM unit tests & APK compilation: **PASS** (47 suites, 205 tests, 0 failures, 0 errors, 0 skipped; `:app:assembleDebug` and `:app:assembleDebugAndroidTest` succeeded in 1m 45s).
- Physical-device verification: **PENDING**.
