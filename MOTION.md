# Precision motion and hardware policy

See docs/native-motion-resource-audit.md and docs/NATIVE_MOTION_DESIGN_REFERENCES.md for historical research. Runtime ownership: ui/MotionDesign.kt, ui/design/LumaTokens.kt, edition/performance policies and artwork shader guards. Use the existing framework, not another animation dependency.

- Base continuity curve: cubic-bezier(0.22, 1, 0.36, 1); press: (0.2, 0, 0, 1). Press 90 ms, release 180 ms where decorative motion is permitted. Theme base profiles: Retro linear ~100 ms; Expressive spring damping 0.82, stiffness 450; Glass controlled no-bounce spring damping 1.0, stiffness 230. Preserve semantic timing and tune against rendered interaction, not a web demo.
- Motion communicates a state change, progress, location in hierarchy or manipulation. Keep feedback interruptible and frame-clock driven. Digits use tabular alignment/rolling only for non-critical display; don't animate a stale or uncertain speed as if measured. Actual speed, next-turn and media state never wait for decoration.
- Lite, reduced motion/accessibility settings, motion disabled, thermal/power pressure and active driving: snap or conservative timing. No per-frame map readback, repeated shader compilation, moving hit targets, or animated layout editing on motion. Ultra respects actual device display capabilities; 120/144 Hz not guaranteed by requesting a refresh mode.
- Use one authoritative geometry during an animation. When drag is supported, reserve the original bounds/placeholder, preview neighbors, then settle the committed layout; cancel on motion/GPS uncertainty or lifecycle interruption. Avoid accidental edits and preserve semantic focus.
- NumberFlow, Motion, Torph, Bezier Easing, dnd-kit and LottieFiles are concept references for numerical continuity, bounded spring and layout interpolation, controlled shape paths, easing and manipulation respectively; no JS runtime or copied web component code. GSAP and Embla only if a concrete native feature benefits. Keep map pan and camera moves SDK-controlled.

Before calling motion finished, record on actual HU and supported phones, test 60/120/144 Hz where available, resize and rotate, interrupt each interaction, verify reduced-motion behavior, track missed frames and thermal/memory status. Emulator compilation or target refresh setting alone is not acceptance.

## 4.4.21 interaction refinement
Separate cheap semantic interaction feedback from optical/decorative eligibility. VFD: linear 70ms press/100ms release; Expressive: 90ms press and 0.84 damping/500 stiffness release when the tier allows, 180ms tween otherwise; Water Drop: 110ms press/240ms controlled release. Dock transition is 100/180/240ms respectively on supported non-driving devices; snap on Lite, moving/active guidance, reduced motion and accessibility touch exploration. Playback progress interpolates paint only; actual media clock/seek semantics remain authoritative, elapsed digit animation only at the verified parked high tier. Actual speed and manoeuvres never wait. Layout edit cancellation uses detected motion or guidance; absence of GPS doesn't establish that a car is parked. No web animation package bundled.

## Moving optical focus
Water Drop dock has one paint-only lens, 240ms continuity easing; tab geometry/semantic selection does not animate. No animated lens in Map/Drive or restricted motion. Switch/slider lens contact uses the existing 110ms press/240ms release, clamps progress and preserves native target bounds; stationary fallback on Lite/reduced-motion. Avoid moving the entire button or the control's actual gesture region.

## Parked Drive editor
During direct manipulation the ghost follows the pointer without interpolation; existing hit targets and saved geometry stay unchanged. Drop is transactional and rejects incompatible overlaps. Optional high-tier, paint-only outline settles toward the accepted snapped position; no geometry/semantic motion and no effect when Lite, reduced-motion or conservative tier is active. Actual driver surfaces never use the editor's settling effect. Cancel on detected movement, active guidance, verified GPS loss or background; unknown GPS requires explicit parked confirmation.

## F1: Native Spaces snapping
Safe instrument surfaces may follow the native horizontal pager drag and use themed snapping. Dedicated selector remains universal; map transitions snap, driving/reduced-motion paths retain immediate state changes, and interactive media/map surfaces keep their gestures. Split layout measurement preserves the primary composition; no new renderer is created for a companion.

## F2: Direct parked Spaces manipulation
Keep source slot during a dedicated handle drag, paint the ghost at raw pointer offset and mark the nearest visible target. Native lazy placement settles other rows after draft drop; the dropped row snaps to the accepted target, no effect on live navigation. Cancellation leaves the draft order unchanged. Native slider follows direct input and updates only schematic geometry; actual layout is applied once on Save. Lite/reduced-motion use existing snap policy. No gesture auto-scroll or additional animation engine.

## F5: Space position feedback
One bounded paint-only position rail follows the dedicated selector drag (normalized dp), then follows the actual native pager position. Clamp to enabled endpoints and at most one adjacent page during a direct selector drag. Mirror for RTL. Do not move the actual selector title, map, media controls, touch targets or committed selection. Lite/reduced-motion/driving paths use committed index only. No additional frame loop or animation dependency.
