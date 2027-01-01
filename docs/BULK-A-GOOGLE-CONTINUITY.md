# Bulk A — Google guidance continuity and field gate (4.4.21 candidate)

Baseline: PR #99 at 09ace60f; builds #391/#392 passed. PR #392 (run 53059022763) verified JVM, Lite/Ultra packaging, keyless Navigation SDK Lite/Ultra, API 28/30/35 runtime. Signed release skipped; release list shows v4.4.20 APK + SHA-256 sidecar. Artifact list includes visual-audit archives at 28/30/35, but their screenshots and signed release bytes were not reviewed in this batch.

## Implemented in this follow-up
- Launcher uses one Activity Result launch latch for destination and Settings preview; rapid taps cannot open concurrent SDK Activities.
- Single-flight Navigator acquisition across Cancel/Retry (terms dialog cannot be duplicated by repeated starts); canceled/duplicate callbacks cannot start an old route.
- Activity-state-only destination recovery, including explicit cleared state. Restored targets require conscious fresh route calculation. Neither Google Places coordinates nor route geometry are written to a new database. Explicit user map pins can be retained in Android Activity state. Android process/foreground service recovery beyond saved Activity state remains unverified.
- Honor the already persisted route preferences for toll/highway avoidance and voice preference using Google SDK. Bound location acquisition and route request; SDK owns audio routing. Resume refreshes SDK estimates and rejects revoked precise location. No new provider or route simulation.
- Actual arrival and explicit End clear the target. Route failure, timeout and cancel do not imply active guidance. Cleanup calls are independent and failures do not block the other cleanup call.
- Tests cover acquisition cancellation/retry/stale callback and valid/invalid restored target. Existing candidate version/code is retained because this is an unpublished draft.

## Exact dependency and authorization boundary
Normal APK links Maps 19.2 + Places 4.4.1, not Navigation SDK. Preview links Navigation 7.4 instead of Maps. Keyless preview passes compilation only. Signed navigation field artifact requires the owner to confirm Navigation SDK entitlement, Cloud project billing, Android restriction for com.lumaos.launcher and the actual release signing SHA-1, and supply official SDK NOTICE.txt/LICENSES.txt (see existing workflow). Confirm LumaNAV independently; never reveal keys or signing secrets. Do not weaken the gate or automatically publish.
Official references:
- https://developers.google.com/maps/documentation/navigation/android-sdk/setup-overview
- https://developers.google.com/maps/documentation/navigation/android-sdk/reference/com/google/android/libraries/navigation/RoutingOptions
- https://developers.google.com/maps/documentation/navigation/android-sdk/reference/com/google/android/libraries/navigation/Navigator

## Field verification once authorized
Parked: exercise Places, selected map pin, precise permission denial/re-grant, route preference, cancel while Navigator initializes / retry / terms declined, no duplicate init, explicit End, arrival and Activity recreation with retained vs cleared target. Check actual route status, guidance, distance, ETA, voice and map attribution; test process loss and Android Auto return separately. Moving: passenger/tester records GPS, reroute at wrong turn, flyover/parallel road/junction/roundabout and actual Bluetooth media/steering wheel behavior. Do not modify route or layout while driving. No production-ready claim before evidence.

## Remaining consolidated bulk scope (not implemented by this commit)
A: authorized Google guidance and launcher physical validation, dock/viewport/control corrections where actual evidence shows gaps.
B: native theme composition across Control Centre, Vehicle and Settings; Retro Silk/phosphor and brushed metal, Expressive Acid/Cream/Clay accents, Water Drop Liquid Chrome/Ceramic Glaze/Glass. Keep approved three themes. Other optical effects only when purposeful and stationary, no map readback. Select ThinkUI/Inspora and Landdding as visual references; Impeccable/Taste as anti-template critique, Emil/Animatix as origin-aware motion references, no web dependencies. Native optical reference review (AndroidLiquidGlass, LiquidDroid, Paper shaders, Liquid DOM, Glisse, Flutter/React references) and license check before code reuse. Capture rendered screenshots and reconcile design audit.
C: Glide Pro-inspired local trip detection/history and route replay from own GPS trace, sensor calibration/confidence and suspected road bumps, smoothness with uncertainty, moving/crawling/stopped time. Use existing Vehicle Ledger and LumaFIN authenticated protocol; GPS/OBD sources tagged, no fabricated measurements, duplicate prevention. Bluetooth reconnection/media/steering and read-only OBD discovery/polling physically verified separately. No USB media/video or third-party map provider.
D: Lite API 28 compatibility and sustained 60Hz, Ultra adaptive supported refresh 120–144Hz, thermal/memory/frame timings, both editions, data recovery and signed OTA verification. No scheduled automation or release changes without approval.
