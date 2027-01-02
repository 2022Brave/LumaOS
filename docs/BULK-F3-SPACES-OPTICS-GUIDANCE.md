# Candidate 4.4.22 — Spaces, optical materials, motion and Google guidance

Base: 4.4.21, merge 3c65db0724e8c6373a16cdbaedd06824c648242d. This candidate is not an OTA release.

- Spaces: reversible primary/companion placement (horizontal or vertical), existing size limits and parked editing retained; clock companion uses local device time and updates at minute boundaries only while started. Existing layout strings remain readable.
- Continuity: rapid selector requests cancel the previous scroll and use its intended target, not a transient page. Crossing any native map page snaps; motion-disabled devices snap as well. Map panning remains separate.
- Water Drop: reduced tinted haze, restrained optical highlights and contrast-protected modal surfaces. No Google imagery readback or additional GPU allocation. Owned artwork/scene optics remain capability-gated. This is a material refinement, not a claim of system-wide refraction.
- Google: supplemental route estimates are suppressed when the road-snapped SDK fix is over 10 seconds old, future or unavailable. Monotonic age, active route generation and foreground lifecycle guard the feed; detach on pause/cancel. Native navigator remains authoritative. This is not a raw GPS accuracy or road-match validator.

Regression coverage: preference round trips, map-transition policy, bounded optical opacity, SDK fix-age policy and visual audit reversed split persistence and layout.

Validation still required: CI compile/tests for both editions and authorized Navigation SDK source set; API 28 landscape visual audit, portrait narrow fallback, physical road test with real Google authorization, GPS loss and resume, reroutes, and thermal/frame timing on the Blaupunkt, S24+ and Find X10. Freeform multi-widget canvas, deeper theme-specific composition and genuine refraction validation remain future work. No OTA until validation.
