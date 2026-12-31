# 4.4.15 candidate — release and field acceptance

## Google
- User configured the shared Maps key for the two application/signing-certificate pairs and enabled Maps SDK, Places API (New), and Navigation SDK. Do not change or expose the key in CI. Confirm billing in the Cloud console; Google Navigation eligibility remains separate.
- Signed LumaOS, parked: choose Google preferred, turn off explicit offline mode, open Map and wait for actual tiles. Inspect the Navigation settings provider status. A timeout is not proof of invalid key. Restore free/offline backup if Google unavailable.
- In Navigation settings check Google Places. Select a destination in the official widget, verify the minimal Place Details response, cancel a second test, and retry on a lost connection. Confirm no Google destination appears in recent/saved places or free route. Verify usage terms and privacy links once published. Test separately on head unit and phone.
- Navigation SDK remains compile-only until eligibility and legal notices are confirmed. Never remove the gate to make a green CI build.

## Physical
- While parked, use real steering-wheel and touch controls with the selected remote music session; test long-press, omitted release, quick next/previous, late release, reconnect, and local/vendor AVRCP. Check one deliberate accepted press produces one action. Fake or keyless test results are not physical evidence.
- Compare scanner-supported PIDs against the scanner's own readings, reconnect and check stale telemetry; verify LumaFIN receives the replies and correctly acknowledges fuel payments. Follow V4414_FIELD_TEST.md.
- Compare sustained performance of Lite and Ultra on actual hardware; do not equate requested refresh mode to measured rendering FPS.

## Release integration
Candidate branches 4.4.2–4.4.14 are stacked and the current main includes a separate LumaFIN paired receiver commit. The candidate's fuel store uses a different encrypted file/alias than main's per-phone store. Do not overwrite or silently drop either format when consolidating. Preserve per-phone isolation and verify upgrade/clear behavior with a migration or explicit peer re-sync before a single cumulative release PR. Keep signed OTA package/signing identity intact and publish only after the production workflow passes.
