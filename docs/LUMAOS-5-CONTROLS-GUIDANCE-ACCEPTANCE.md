# LumaOS 4.4.13 — controls and Google guidance readiness

Build #351 verifies the baseline (Universal, Lite, Ultra, Google SDK preview and runtime API 28, 30 and 35). No signed OTA was published.

## Current changes

- Retro, Expressive and Glass now render distinct Control Centre arrangements on large screens, with stacked mobile layouts. Sliders retain native Android/Compose accessibility, state handling and drag mechanics. Retro uses segmented tracks, Expressive a heavy tonal track and Glass a specular track.
- Phone Link and Drive editor reuse the same selectable and toggle controls; scanner selection and vehicle metrics are more legible. Launcher app grids retain actual application icons, pinned shortcuts and editing.
- Google preview can be entered directly from the destination Search page. It uses launcher theme and saved media geometry, keeps Google's map and attribution unobstructed, consumes real remaining/arrival events, and preserves steering-wheel media command handoff. The preview is still keyless and service-disabled unless the prior authorization gates are met.
- Unknown RAM reports use a conservative rendering budget; nested Vehicle canvases and per-app-tile shader creation are avoided.

## Physical acceptance still required

On the Blaupunkt Palm Bay 1000, test parked with the Lite APK before driving: rotate each theme, set volume and brightness, open system Bluetooth/Wi-Fi/location settings, verify OBD scanner connection and expiry, verify Phone Link disconnect/retry, play/pause/skip local and phone audio using on-screen and steering buttons, and check the map and media at the actual HU density. Exercise LumaFIN fuel sync with the matching companion version. On the S24+ and Find X10, repeat at device-supported refresh rates, check thermal/battery and optical fallback, and verify theme-specific Drive width/placement.

For an eligible Google Navigation SDK installation, verify authorized Places searches and native Google route/arrival/rerouting around service roads, flyovers and junctions; do not claim successful live routing from keyless CI. Existing navigation remains intact pending field acceptance.
