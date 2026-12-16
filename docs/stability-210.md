# 2.1.0 development batch
Start from verified signed 2.0.9. Keep conservative map rendering and optical shader pause until physical-device evidence supports enabling them.
- GPS: per-provider fresh measurement arbitration, platform fused provider when exposed, strict 50m/10s bounds, no fake or extrapolated data; fallback after provider loss. No Google Play Services dependency.
- Media: prefer current playing session, prevent stale callbacks switching UI, refresh selected session before commands, scoped media-key fallback only for sessions explicitly advertising media-button handling but no actions. No global broadcast or claim of actual playback acknowledgement. Cached application label.
- Typography: native system sans, tabular numerals, consistent weight/spacing inspired by shared font references; no external font binaries or license claims.
- Cockpit: consistent seams and width-aware camera reframing, no new optical effects.
- Regression tests for GPS and media capability policy. Real devices and actual media apps still need testing. No change to version until compile checks pass and release candidate is prepared.
- Follow-up: reject media actions across a session handover, recognize explicit distance-prefixed external manoeuvre text with conflicting directions suppressed, correct Aqua end inset and Trackline redundant inner inset. No third-party route geometry is inferred.
