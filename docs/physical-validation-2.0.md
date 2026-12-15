# LumaOS 2.0 physical validation gate

CI success checks compilation and JVM tests; it does not certify driving behavior or a signed upgrade.

## Device matrix
- Android 11 head unit, 1280 × 800, 4 GB RAM (Blaupunkt Palm Bay 1000).
- Modern Android phone in portrait and landscape, including Samsung and OPPO.
- Android tablet at native refresh rates and split-screen sizes.

## Parked checks
- Rotate repeatedly in Cockpit, Map, Music, Settings and search; preserve selected page, route, camera zoom and follow preference. Resize split screen and verify a readable map and unobstructed controls.
- Check all six visual families and music styles, system reduced motion, 60 Hz fallback and supported higher refresh modes.
- Play/pause/seek/next/previous with multiple media providers, revoke notification access and restore it.
- Verify launcher role can be selected and another launcher restored.
- Import offline data only from a known source; compare mapped speed limits with road signs; absent or uncertain limits must not display.

## Real road validation
Passenger or safely parked operator only. Check GPS loss/recovery, off-route rerouting, pit stop/resume, turn prompts and arrival. Never operate controls while driving. Compare measured battery/thermal behavior over a sustained session. Record device, build, ambient conditions and frame benchmark results.

## Signed release
Verify certificate pin, package, monotonic version code, checksum, install permission, upgrade from installed production APK, retained preferences/saved places, rollback plan and latest stable release metadata. Do not publish solely because a feature-branch build passed.
