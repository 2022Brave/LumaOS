# LumaOS 4.4.18 integration candidate

Parents: latest 4.4.17 development branch and main's CarLink restoration. This is a cumulative release candidate, not a merge to production.

## Reconciliation
- Candidate retains all stacked navigation, theme, motion, edition, media and Vehicle UI changes.
- Main and candidate version-1 CarLink wire protocol, transport and reconnect policy are identical. Manifest contains main's service plus the newer candidate activities/metadata.
- Main's peer-bound Android Keystore format and filename are retained. Candidate's anonymous snapshot is preserved separately until explicitly assigned/cleared, not auto-attributed or re-encrypted blindly.
- Session-selected peer owns saved snapshots; the screen clears the old selection result when changing peer. No overlapping payment ledgers are merged.
- Main's OBD snapshot tests are restored alongside candidate freshness/physical-bound checks. Disconnected relay is not reported as live. PIN validation is constant-time and gated by the remaining authorization window. Existing failed-handshake stop and bounded Bluetooth recovery remain.
- Existing release package, key handling, edition channel restrictions, Maps/Navigation SDK authorization and signed OTA policy are unchanged.

## Build gate before merge
- Cumulative PR must show passing JVM, Universal, Lite, Ultra, keyless Google preview and runtime API 28/30/35 instrumentation jobs (including storage compatibility tests). Verify all comparison changes, not simply a green previous branch.
- Do not auto-merge or publish: merging main may trigger signed OTA publication. Verify release signing and hardware acceptance first.

## Parked physical acceptance
1. Pair S24+ and Find X10 separately. With the real scanner, authenticate and receive fresh direct/relay readings. Enable fuel sync on just one phone, then both sequentially. Verify per-phone snapshots are distinct, selecting another phone never flashes old records, repeated payment does not append duplicates, corrupt data remains unavailable, and clear affects only the selected copy.
2. If an older candidate snapshot exists, only assign it when its owner is known. Test with a different destination snapshot: it must stay unchanged. Check migration after receiving an identical snapshot, or resync from original phone. Review manual refuels and LumaFIN ledger: unchanged until an explicit link.
3. Bluetooth audio with steering-wheel buttons/transport and scanner at the same time. Check radio toggles, recovery, revoked permissions, loss of scanner and stopping. Do not claim unsupported PIDs.
4. Verify actual Google Maps tile rendering and independent Places live check on signed key-bearing hardware. Authorized Google Navigation SDK remains gated; verify eligibility and official notices before using a live route. Use passenger observation for navigation test around parallel roads, flyovers and junctions; do not interact while driving.
5. Lite: sustained function on Blaupunkt Palm Bay 1000. Ultra: real S24+ 120 Hz and Find X10 144 Hz frame timing (not just requested display mode), thermal, memory and rendering. Review all independent themes, custom Drive widgets and dock, visual glass optic behavior. Existing AGSL field optics are not true native map framebuffer refraction.

No physical device or live Google API access was assumed in implementation.
