# LumaOS 4.4.19 — field-validation candidate

Builds 366 and 367 of 4.4.18 passed, including emulator APIs 28, 30 and 35, both edition APK assembly jobs and the Google Navigation preview assembly job. This candidate adds the following software changes. These are not claims of physical-device acceptance.

## Changes
- Free-map Water Drop optics: crop the most recent settled native-map snapshot using map and panel root coordinates, including resolution scaling. Apply AGSL to the backdrop only, leaving text, hit targets, and map interaction unwarped. Invalidate on camera, map style, marker, layout, lifecycle or renderer change. No Google imagery capture or mutation. No capture during guidance, review, motion, or Lite/constrained operation. The existing static material remains available. The snapshot is transient; it is not a live app-wide backdrop.
- Native fallback route tracker: reject strong contrary course across the upcoming mapped turn without the old 45 m cap. A physically implausible short-interval forward jump across a mapped manoeuvre requires a second distinct, spatially consistent GPS fix. Hold uncertain guidance without asserting a departure. Ordinary progress remains unchanged. Coincident parallel roads, vertical separation and missing road identity cannot be solved by GPS geometry alone.
- Regression coverage: root-coordinate scaling, out-of-bounds fallback, renderer/epoch invalidation, duplicate GPS fixes, and unexpected forward turn leaps.

## Acceptance checklist (not yet passed)
- **Blaupunkt Palm Bay 1000 / Lite:** check cold launch, Home/default launcher, Bluetooth reconnection, media and physical steering-wheel buttons, maps and navigation at 1280×800, motion-disabled functionality, thermal stability and no flicker. Verify sustained frame pacing on the actual head unit, not emulator.
- **Galaxy S24+ / Ultra:** verify reported 120 Hz display mode, frame pacing while scrolling/rotation, map interaction, and idle Water Drop optics. Pan, change theme, switch map provider, resize and drive: stale image must disappear; text and controls must stay unchanged.
- **OPPO Find X10 / Ultra:** repeat at actual supported high-refresh mode (target 144 Hz), including high-resolution map capture budget and thermal/memory behavior.
- **Google Navigation + Places:** validate API key restrictions and project billing/authorization, SDK initialization, destination search, route acquisition, voice, recalculation, arrival and GPS recovery on the release package and signed certificate. Preview assembly success is not evidence of field authorization.
- **Parallel roads/flyovers:** as passenger or using safe recorded replay, compare intended route with actual road level and service road transitions; log unexpected guidance holds, missed turns, false reroutes and stale ETA. No interaction while driving.
- **OBD-II and LumaFIN:** pair the physical supported adapter, verify actual PID response/units, reconnect repeatably, check trip distance/cost synchronization and duplicate handling. Only stationary testing for configuration.
- **Release gate:** prior signed release/OTA stays unchanged. Run candidate CI, perform device tests, review signing/upgrade compatibility, then approve merge and signed OTA. Emulator results alone do not satisfy this gate. Never add API keys or identifiable trip/location logs to Git.

