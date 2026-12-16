# Map intelligence and rendering batch

Based on the 2.1.2 release candidate. Keep this branch separate until the production release is validated.

- Render the entire planned route in muted gray and highlight only the remaining planned geometry in the active theme. Quantize accepted route progress to 25 m behind the current match. On GPS loss retain last confirmed planned route extent, not a fabricated fix. JSON serialization is moved off the main thread; full geometry is written only on route/style changes. No additional continuous animation loop.
- Route layers are inserted below existing label/shield layers where the provider exposes a recognized anchor. Preserve provider road labels and geometry; offline text still requires bundled glyphs.
- Expose actual road name/reference supplied by routing responses or imported graph only, with a conservative matched-position gate and no stale metadata. A reference chip is text, not an official shield asset. Valhalla manoeuvre street names and OSRM step names may describe only the named step, not every intervening road. Online speed limits are not inferred.
- Detect competing close-scoring projections at distinct along-route positions. Pause guidance until subsequent fixes resolve ambiguity instead of advancing or rerouting on an ambiguous projection. This detects loops/overlaps on the planned route, not all parallel roads or grade-separated flyovers.
- Tests cover remaining geometry, quantization, road metadata and ambiguous projections. No physical performance measurements yet.

- Pause music position refresh when the activity is not resumed. Observe playback state changes from non-selected active sessions and attach session revisions to visible media commands, rejecting outdated commands after handover. This is Android MediaSession integration; real music app compatibility remains to be tested.
- Coalesce sub-1.25 m / sub-1.5 degree camera changes against the last native target while preserving forced resize/initial updates. No frame rate claim.
