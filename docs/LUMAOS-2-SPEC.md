# LumaOS 2.0 — clean rebuild and release gates

This is a native Kotlin/Compose Material 3 Expressive rebuild, not a StradaOS decluttering patch. Existing release 1.0.1 remains on main until acceptance. No Liquid Glass. Application ID com.lumaos.launcher, Android 11+, versionCode 3, persistent signer and OTA workflow preserved. Development APK uses .debug; no premature stable release.

## Approved scope
- No car image. Full-height map, remaining time/distance/arrival, speed, GPS health, clock, weather and supported battery voltage/outside temperature; optional GPS calibration, overspeed and idle mode.
- Adaptive cockpit: split/map/music/instruments, panel swap/resize/reorder while parked, right/left/bottom dock, touch targets, shortcuts, drawer, icon packs, presets, controls, navigation island, quick brightness/volume where allowed.
- Material 3 Expressive; ten palettes, manufacturer selection, readable typography, dark/light/system, startup animation without voice, native spring/shape/slider motion, reduced motion while moving, adaptive refresh/thermal/RAM/power. User's creative engineering vault: D3 Motion, ScreenBench, Jitter, Motion, GSAP, Anime.js, Ola, Shifty, Motion Canvas, Remotion, Lottie, Blender, Three.js; verify individual licenses and adapt native; no web runtime.
- Six music styles: Expressive, Immersive, Vinyl, Modular Bento, AMOLED Minimal, Pulse. Shared MediaSession state/control, artwork, seek, Bluetooth/FM/USB where hardware exposes, no preferred app requirement, no false audio-reactivity. Android Auto launcher integration distinct from projection.
- Native map: MapLibre/OSM with provider attribution, Photon search, Valhalla primary and OSRM fallback, alternative routes, avoid tolls/motorways, heading and zoom, road limits and lanes only if data exposed, cached/offline map and separate routing engine/data. Fair-use and no paid APIs; public demo endpoints have no SLA.
- Navigation: one session owner/state reducer, distinct native/external providers, explicit arbitration, GPS filtering, route matching, progression, sustained off-route detection, reroute, ETA, arrival, recovery, TTS only native, pit-stop insertion/resume, no fake route or external metrics. Google Maps/Waze/Mappls provider launch and notification capture, no accessibility scraping.
- Saved Places: unlimited Room records with exact coordinates, unique ID, label/address/category/icon/pin; create from search/GPS/map pin/manual coords/share/recent/active destination; rename/change location/delete undo; category/search/sort; provider-independent launch; versioned migrations and backup/import/export; import legacy launcher JSON nav_favs/nav_home/nav_work without erasing old prefs. No destructive migrations.
- Reliability: permissions denied/revoked, GPS stale/recovery, offline/no server, background navigation and foreground service lifecycle, process death, ignition, rotation, wake, screen-on, safe factory launcher recovery, no app-killing workaround. Debug diagnostics with redaction. Manual backups; accessibility/reduced motion, localization, right-hand-drive support.
- OTA: automatic signed release from main after tests and real-device acceptance; keep same signer, package and increasing versions; implement background DownloadManager/WorkManager, checksum/package/cert/version checks, explicit Android install confirmation, preserve DB and settings; no secrets in app.
- Exclude OBD, maintenance, odometer background tracking, car photos, CarPlay-specific integration, screen mirroring, video player, premium licensing/trials, spoken greeting, arbitrary boot app launch, automatic backup, traffic API keys, camera alerts, legacy USB conflicts. Retain narrow supported sensor adapters only as needed.

## Batch 1 — in source, pending CI
Kotlin/Compose foundation, fresh manifest, ten dark palettes and manufacturer setting, adaptive rail/bottom nav, spring content sizing, foreground GPS freshness/accuracy, explicit Photon searches, Room persistence and initial legacy migration, save/edit/pin/delete, exact-coordinate launch, external notification snapshot/reducer, no invented data, unit tests and device database test. Mappls geo intent is provisional; verify on device. Notification filters are conservative; real provider notification fixtures needed. Foreground GPS only in this batch.

## Gaps to close before stable 2.0 release
- MapLibre actual map, routing provider clients, route matching/voice/rerouting/offline and route recovery. Build deterministic simulation/replay fixtures (no mock live GPS).
- Saved-place search/categories/location editing/manual coordinate/pin/share import, duplicate UX, export/restore with schema/version checks, database migration tests and import warning reporting.
- Real media session engine and all six styles; full cockpit gestures/presets; safe parked-only edits; hardware profiles/sensors; real app drawer and shortcuts.
- Notification test recordings in multiple languages, correct provider preference and conflict handling; external metrics only when exposed; no claim of external polyline. Screen/background service lifecycle.
- Secure OTA client is a release blocker (CI signing stays intact), old settings migration, recovery, Android permission changes, boot, font scale/contrast/RTL, layout restoration, battery/thermal/refresh benchmarking.
- Signed OTA upgrade from 1.0.1 retaining favourites and launcher recovery. Real device acceptance on Galaxy S24+, OPPO Find X10, Blaupunkt Palm Bay 1000 (1280x800 Android 11), future tablet form factor. Highway/city/hill, parallel roads/flyovers, missed turns, GPS/network loss, rotation, process death, arrival, multiple active providers. Passing compilation is not navigation validation. Do not merge this draft until acceptance.

## References
https://developer.android.com/develop/ui/compose/designsystems/material3
https://developer.android.com/develop/ui/compose/designsystems/custom
https://m3.material.io/styles/motion/overview/how-it-works
https://github.com/komoot/photon
https://github.com/valhalla/valhalla
https://github.com/maplibre/maplibre-native
https://screenbench.dev/studio/#motion
https://jitter.video/templates/ui-elements/
Original upstream: https://github.com/lordnordic-debug/StradaOS (GPL-3.0; prior code remains in Git history). Original palette inspirations by @uiuxaadi. 

Development safety: HOME intent filter exists only in release manifest; debug APK cannot register as the default HOME launcher. A later stable upgrade must verify existing HOME selection migration and offer explicit notification-access regrant if Android does not transfer the old component permission.

## Batch 2 — native navigation development branch
MapLibre 11.13.0 with OpenFreeMap Liberty map, GPS marker/follow and long-press pin save; Valhalla single-leg online route with OSRM fallback on service/network/parse failure (not rate-limit/4xx bypass). Bounded route projection, monotonic progress, estimated remaining time/distance/arrival, stale fix suppression, sustained off-route detection, 45-second minimum retry interval, repeated low-speed arrival evidence, native/external display separation. Saved place text/category filters. Route fixtures added. Public demo routing capacity/approval must be resolved before production; no offline routing, background GPS, heading-based road disambiguation, TTS, alternative routes, native route recovery, or full cockpit yet. No external route geometry fabricated. Real provider notification recordings and hardware testing still required. This branch stacks on the passing clean foundation; no main merge or OTA release.

## Batch 3 — navigation reliability
Reliable moving-bearing preference and heading-up toggle, native-only Android TTS with staged manoeuvre prompts, transient ducking focus, no repeated prompts at same stage, suppression when external guidance active or GPS lost. Explicit destination recovery on restart, recalculate using fresh GPS; no stale route restoration. Persisted voice toggle. Still foreground-only GPS and English voice instructions. Background service, full offline route persistence, road topology/flyover accuracy, real provider recordings, device testing and endpoint approval remain release blockers.

## Batch 4 — route choice, pit stops, backups and background navigation
Valhalla alternatives (up to two returned) and preference costing; OSRM alternatives only with default preferences. Route selection requires fresh nearby GPS; no fabricated alternatives. Route-aware tagged Photon search ahead, approximate cross-route distance (not driving detour), explicit pit-stop route choice and original-destination retention; on process death recover original rather than silently restoring a stale detour. Local JSON SAF export/import, validated version, bounded read, transaction merge without overwrites. External source selection, stricter turn+distance fallback, periodic active notification refresh; fixtures still required on all three apps. A location foreground service starts only from explicit route selection in visible UI; ongoing notification and stop action, shared process-owned navigation state, no boot auto-start, no background location permission, no silent restart. GPS reacquisition on 30-second cooldown. Field test Android 11/14/15+ and OEM background limits. Android instrumented backup tests added (not run by JVM CI). Alternatives displayed as selectable cards, not yet comparative polylines; detour estimate, waypoint itinerary, full offline navigation, external metrics and persistent pit-stop state remain future work. No production merge.
