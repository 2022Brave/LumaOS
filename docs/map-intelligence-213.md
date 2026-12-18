# Map intelligence and rendering batch

Integrates the published 2.1.2 renderer recovery and verified v2.1.3 map-intelligence development batch. Release candidate requires new API 30 and API 35 runtime verification.

- Render the entire planned route in muted gray and highlight only the remaining planned geometry in the active theme. Quantize display-only route cuts upward by at most 5 m (exact near arrival) so the bright section begins no earlier than the confirmed route progress; the tracker itself is unchanged. On GPS loss retain last confirmed planned route extent, not a fabricated fix. JSON serialization is moved off the main thread; full geometry is written only on route/style changes. No additional continuous animation loop.
- Route layers are inserted below existing label/shield layers where the provider exposes a recognized anchor. Preserve provider road labels and geometry; offline text still requires bundled glyphs.
- Expose actual road name/reference supplied by routing responses or imported graph only, with a conservative matched-position gate and no stale metadata. A reference chip is text, not an official shield asset. Valhalla manoeuvre street names and OSRM step names may describe only the named step, not every intervening road. Online speed limits are not inferred.
- Detect competing close-scoring projections at distinct along-route positions. Pause guidance until subsequent fixes resolve ambiguity instead of advancing or rerouting on an ambiguous projection. This detects loops/overlaps on the planned route, not all parallel roads or grade-separated flyovers.
- Tests cover remaining geometry, quantization, road metadata and ambiguous projections. No physical performance measurements yet.

- Pause music position refresh when the activity is not resumed. Observe playback state changes from non-selected active sessions and attach session revisions to visible media commands, rejecting outdated commands after handover. This is Android MediaSession integration; real music app compatibility remains to be tested.
- Coalesce sub-1.25 m / sub-1.5 degree camera changes against the last native target while preserving forced resize/initial updates. No frame rate claim.

- Atlas and Apex are original adaptive layout families that retain one map and one media panel. Each uses measured viewport sizes, weighted remaining space and in-panel cutout treatment. Schematic previews, lazy settings selection and persistence are tested. Full-device screenshot and driving validation remain pending.
- Joined panel finish is a cached theme-aware gradient/seam, not true refraction or a native-map snapshot. The stable OpenGL SDK and in-place basemap switching from the published 2.1.2 remain in the release candidate.
