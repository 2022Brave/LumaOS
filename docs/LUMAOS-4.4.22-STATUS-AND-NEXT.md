# 4.4.22 candidate — cockpit profiles and field acceptance

## Verified baseline

- Branch `feature/spaces-waterdrop-motion-navigation`, draft PR #100, parent `9c67923e067b54f442ee9f7f9ef0b703089c6496`.
- Actions #455 and #456 completed successfully (Lite, Ultra, keyless Google preview, unit verification, API 28/30/35 emulators). The signed field/release jobs were skipped.
- Main remains at the verified 4.4.21 baseline; production signing, package ID and stable OTA workflow are unchanged. This batch stays on the draft branch with candidate version 4.4.22/code 71. A successful CI run is not a signed release or a physical-device pass.

## Scope reconciliation

The historical 2.0 spec records an earlier design reset, including "No Liquid Glass" and Android 11+. The later approved requirements supersede those statements: retain Material 3 Expressive, Retro VFD and Water Drop (native optics where supported, lightweight API 28 fallback); support actual API 28; retain Lite/Ultra. Current music choices are Immersive and its glass presentation; the older six player styles are not all implemented in this branch. Do not claim universal player-style coverage or undo the approved Immersive simplification. The configured open-navigation candidate and Google SDK preview are intentionally separate. Never manufacture an external route or put Google secrets in code/logs.

| Area | Present / candidate work | Acceptance needed |
| --- | --- | --- |
| Drive | Edge-to-edge map-first shell, overlay status, contextual guidance/media, configurable Drive canvas | Signed HU/phone screenshots with actual maps/insets; RHD placement and touch; dock side placement in modern shell remains unfinished |
| Spaces | Six large spaces, dedicated selector, split ratio/placement, grid canvas, transactional order drag and accessible arrows. New seven presets and three named saved slots per orientation, including grid geometry | New unit and runtime profile tests still need CI at this commit; repeated HU touches, reopen/rotation, save/cancel, persistence, visual review |
| Navigation | Google SDK build variants and keyless preview; explicit MapLibre field candidate using Ferrostar/Valhalla, Photon search and supported external intents/notification paths | Real authorized Google destination, live guidance, voice/reroute, arrival and location loss; field validation of open routing/provider rate limits, route alternatives, pit stops, process-death recovery, real notification fixtures; OSRM fallback not assumed |
| Offline | Current candidate does not establish licensed local PMTiles ingestion or offline route graph support | Explicit map/routing coverage and graph validation; no silent online fallback for an eventual offline-only mode |
| Themes and motion | Native theme surfaces, typography, shell shapes, glass capability fallback, pager and gesture motion | Further full-screen distinct composition/material tuning; screenshot audit, real 60/120/144 Hz frame timing and sustained thermal testing; no claimed full-map optical refraction |
| Media / connectivity | Existing shared MediaSession and compact Drive/player controls; phone connection/notification integration | Actual Bluetooth audio versus metadata, reconnect, steering wheel controls and Metrolist; no forced autoplay |
| Vehicle | Read-only data paths and unavailable-data states | Actual adapter/supported PIDs; no verified HiWorld CAN readings |
| Release | Draft branch and existing guarded signed workflow; no signing secret access | Owner-dispatched signed test APKs, OTA update/signer verification on installed package; do not merge/publish without field acceptance |

## Cockpit workspace transaction

Presets: Map first, Map + music, Highway, City, Hill, Instruments, Parked music. Each maintains access to Navigation. Three personal slots per orientation store page order, companion sizes/placement, custom non-map grid geometry (including disabled pages), and the selected Space. A preset is a draft until Save. Store/Replace/Remove likewise update only the draft bank; Cancel or detected movement discards it. Selecting a preset intentionally replaces the *draft* custom canvases: store the current layout before doing this. The explicit new empty v2 grid map is distinct from an absent preference, preventing old canvases from reappearing after reset. Legacy v1 grid data is retained and read only if no valid v2 record exists. Preferences are committed in one SharedPreferences transaction along with page selection; route/session data is not part of a cockpit preset. Complex Spaces and Drive/Map canvas editing always requires explicit parked confirmation; a speed reading is not evidence of parking. Normal settings remain accessible.

## Design/resource decisions

- DriveBeam (MIT declaration with third-party notices, Android 12+ projection architecture) is an interaction reference: split proportions, swapping and compact controls. Do not import its projection/Shizuku/privileged capture or artwork; no external code reused.
- Glide Pro and AutoZEN: large swipeable experiences and progressive disclosure, not proprietary layouts/assets. The current Spaces canvas is extended, not replaced.
- Motion, Lottie Android, liquid-glass and GLSL studies inform interpolation/optics; use native Compose and runtime capability guards. Web libraries (React, GSAP, WebGL) are not native Android dependencies; do not add them to the launcher. Incomplete/unknown licenses are not permission to reuse. The system-motion repo and social reference could not be independently retrieved during this audit.
- Impeccable, Unslop and Taste: review real images at target display size, measure hierarchy, retain one primary readout, avoid gratuitous glow, repetitive cards or fake telemetry. No copied assets/code or new dependencies.
- mobile-agent-testers: optional MIT exploratory QA, model credentials/cost and screenshot exposure require separate consideration. First use synthetic-data keyless debug emulator personas for large font and RTL; corroborate findings in deterministic existing Android tests. Never send signing secrets, private location, or production data to an exploratory agent; keep it non-blocking.

## Field verification gates (stationary first)

1. Install the appropriately signed field candidate over the current signed package, confirm original signing identity, version and settings/favourites/database retention, set HOME and reboot. On API 28 Blaupunkt verify recovery after screen sleep and ignition, and that the launcher remains usable offline.
2. Park safely. Open Spaces > Edit > confirm > Profiles. Store a personal layout with a custom cockpit canvas; try Highway/City/Instruments, confirm preview, Cancel and verify original layout; Save and restart. Load the saved personal cockpit and verify dimensions, split direction, selection. Repeat drag twice, reopen, drag again; test arrows, resize and reset. On phones rotate and test distinct orientation slots, large font and RTL. Ensure confirmed motion or active guidance blocks edits.
3. Authorized Google build: verify SDK status and use a real route, then wrong-turn reroute, GPS/network loss/recovery, manoeuvres, voice focus, arrival and explicit stop. For open field candidate verify actual route provider, attribution, errors and recovery without artificial route data. Do not treat preview as active guidance. Drive tests require a passenger to handle the display or review recordings afterward.
4. Pair phone and media, verify real audio, track metadata, steering next/previous, seek, reconnect, pause and navigation prompt audio focus. Validate OBD read-only using real adapter; do not infer absent data.
5. Record actual screen at 1280x800, verify map edges and overlays, readability with all themes. On Ultra devices measure sustained 120/144 Hz frame pacing separately from requested refresh rate; compare Lite 60 Hz, reduced motion, RAM and thermal behavior. Do not confuse UI emulation/screenshot success with physical rendering acceptance.
6. Owner may dispatch the existing workflow on this branch for signed open-navigation field artifacts (field edition both, open navigation field test on, stable publish off, Google navigation field test off). Google authorized field testing requires its separate verified authorization/signing setup. No stable release until signed upgrade and field acceptance.

Next logical batches: modern side dock placements with safe pane minima/insets; field navigation authorization and deterministic stale/missed-turn/recovery cases; further differentiated native themes and sustained performance; provider-compliant routing alternatives/pit stops/offline coverage; connectivity and OTA field validation.
