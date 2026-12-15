# LumaOS 2.0 — approved visual design lock

User approval, 15 December 2026. All concept variants shown in the design conversation are retained as selectable visual options. They are design references, not implemented or measured screenshots. This document is the textual design lock; original reference images remain in the design conversation/library, not embedded in this commit.

## Design architecture
Material 3 Expressive native Kotlin/Compose components, with optional lightweight glass-inspired surface treatments and metallic rim highlights. This supersedes the earlier pure-Material-only visual direction to the extent of the approved references; it does not require heavyweight live refraction on every device. No car illustration on the cockpit. No fictional vehicle data, map routes, speed limits, weather, track metadata, or unimplemented controls. Use actual state, show unavailable values honestly. Keep navigation, media, Saved Places, signing and OTA contracts intact. Avoid unauthorized vehicle API calls.

Separate layout, palette, surface treatment, music style and motion policy; independent selection with presets that reproduce the approved combinations. Preserve manufacturer default and override, user settings, and all earlier palette choices. Layouts adapt to available width AND height, not orientation alone. Proposed names below are working names, not user-specified product names.

## Locked concept family
1. Emerald Signature — initial wide green three-panel concept: compact top status, left guidance and speed, central map, right artwork/media, bottom dock. Portrait counterpart: compact status, paired speed/guidance, map, horizontal media panel, dock.
2. Crimson Sport — red wide and portrait counterparts, large numbered gauge, next maneuver card, route map, compact trip metrics, large playback controls. Keep red alert states distinguishable via icon/text/shape. Settings concept: grouped Appearance, Cockpit, Navigation, Music, Connectivity, Performance, Permissions, Software update, Advanced. Retain category structure, omit decorative vehicle artwork and adapt all accents.
3. Horizon — champagne/mint full-bleed map, floating turn prompt and speed island, bottom journey metrics, mini player and Home/Work shortcuts. Minimal chrome, avoid duplicated dock.
4. Orbital — indigo/glacier blue instrument-first layout, radial shortcuts around a dominant speed dial, map to right, turn banner, journey metrics, lower mini player. Stable stationary layout; never spin controls or animate decorative orbits while driving.
5. Trackline — cherry/red horizontal navigation and trip/media band, dominant lower map, quick shortcuts; simplify duplicate navigation bars in real implementation, ensure speed visible and safe touch targets.
6. Aqua Bento — portrait map-first arrangement, horizontal speed/journey card, compact album artwork and controls, Saved Places, dock. Omit personalized greeting per original scope.
All six music styles remain separately selectable. Retain every approved design variant; working names group matching portrait/landscape variants rather than discard a reference. Mockups show illustrative data, not data sources.

## Additional user-supplied palette references (@uiuxaadi)
Use exact original six-color ramp tokens; derive accessible semantic foregrounds and tonal states rather than blindly placing text on accent colors. Toxic Fallout and Chrome Storm already exist; do not duplicate them.
| Palette | Six reference colors, dark to light |
|---|---|
| Toxic Fallout | #0F1F17 #263D20 #4B681F #83A82D #C5E66B #F1FFD5 |
| Glacier Blue | #0A1F44 #0D3E7C #1579E6 #5BAFF9 #B9DEFF #EAF6FF |
| Indigo Night | #0B0F2B #1A1F5A #3A43D6 #8B8EFF #D6D9FF #F2F4FF |
| Mint Chocolate | #3B1F14 #6B3A24 #A67B5B #B3E6C7 #D9F7E8 #F4FFF8 |
| Tropical Aqua | #004D4D #007E7A #00B3A6 #34DCC7 #A6F4EA #E8FFFB |
| Cherry Cola | #2B010B #540012 #8F001A #D4193C #FF6B7A #FFE7EA |
| Teal Ocean | #062C30 #0B6B6E #0FA3A8 #2ED4C7 #82ECE4 #D9FAF6 |
| Champagne Gold | #2E1A05 #5C3311 #A66B2E #D1A450 #F2D7A4 #FFF5E1 |
| Chrome Storm | #101316 #282D32 #505961 #858F99 #C1CAD2 #F1F4F6 |

## Resource-led engineering
Inventory of shared resources (not a claim that each was inspected or integrated in this commit):
- Official Material 3, Compose custom design systems, themes, motion, typography, color, shape and elevation: https://developer.android.com/develop/ui/compose/designsystems/material3 ; https://developer.android.com/develop/ui/compose/designsystems/custom ; https://developer.android.com/design/ui/mobile/guides/styles/themes ; https://m3.material.io/styles/motion/overview/how-it-works
- D3 Motion Pro archive: inspect exact source and license before reuse; rubber dock, morph island, odometer, bento and elastic slider motion references. If license unclear, independently implement underlying interaction concepts, do not copy source/assets.
- ScreenBench https://screenbench.dev/studio/#motion ; https://github.com/xintu1314/screenbench ; Jitter https://jitter.video/templates/ui-elements/ ; Dribbble https://dribbble.com/tags/android-ui ; CollectUI, Inspora, Animate UI, React Bits, Motion Primitives, Recordmee, Scrolltide, CTA Gallery, shared UI references: study timing, proportion, hierarchy and transitions; no unlicensed asset copying.
- Shared animation/design vault including huashu-motion, Motion, GSAP, Anime.js, Ola, Shifty, TweenJS, Two.js, Konva, Lume, gifenc, Motion Canvas, Remotion, Manim, Lottie, Blender and Three.js: select suitable tools for offline asset creation or motion studies, then implement native Compose/Canvas/vector/appropriate shader paths; verify each specific license. Do not bundle every web framework or use WebView as the cockpit.
- Liquid Glass Lab and Liquid Glass UI references: study optical surface hierarchy and edge lighting; optional shader/refraction only when actual hardware and measured performance permit. No dependency on paid services.
- Screen recording of actual build 46 is the baseline for visual QA: landscape map/media collapse, inconsistent color roles, dense settings, GPS startup/recovery, inadequate compact music controls. Compare new actual screenshots, not generated approximations.
- Resource inventory remains expandable; exact archive and vault contents must be reviewed before claiming comprehensive use.

## Visual implementation and acceptance gates
Phase A: rebuild height-aware geometry and native design tokens; custom reusable dock, navigation island, speedometer, status bar, media panel, semantic color roles, grouped settings. Establish a high-quality Emerald baseline at actual device dimensions before scaling variants.
Phase B: implement independent selectable layouts and palette ramps with persistent settings, complete portrait/wide parity, large accessible touch targets, proper empty/loading/stale/permission states. Use original vector artwork and iconography, deliberate typography, restrained highlights and consistent spacing. Avoid excessive glow, gradients, generic card stacks, text clipping, redundant tabs and fake data.
Phase C: implement interruptible native springs, digit transitions, expressive playback controls and progress, contextual panel transitions and bounded effects. Respect Android reduced-motion settings and keep driving interactions stable. No continuous unnecessary effects. Eco/head-unit path: opaque/tonal surfaces, cached static rims, 60 Hz request where supported. Capable devices: richer effects only subject to actual rendering and thermal tests, 120 Hz or higher when supported. Never equate requested refresh to measured FPS.
Phase D: compare actual app screenshots/recordings against all locked references at 1280x800 head-unit and phone landscape/portrait dimensions, including short landscape height, display scaling and large fonts. Map must remain usable, music controls reachable, no overlap or clipped touch targets. Verify contrast and safety alerts, actual GPS navigation, media, provider handoff, settings retention, frame pacing/battery/thermal. User visual acceptance required in addition to CI. No production release until existing signed upgrade and physical-device gates pass.

No UI implementation or new build validation is claimed by this design lock.

## Locked orientation motion requirement (user approval)
Portrait to landscape and reverse must feel like one continuous cockpit, not an app relaunch. Preserve page, search/filter state, navigation, media session, map camera and user interaction where possible. During normal size/orientation configuration changes retain the activity, move the same page/map/media compositions instead of rendering duplicate maps, and respect system rotation animation. First implementation: bounded 140/260/420 ms chrome and media settle according to motion budget, instant reduced-motion path, no full-screen fade, no animated map snapshot or blocked guidance. Native map view resize behavior and actual frame pacing require physical device validation; this first pass is not a full shared-bounds morph. Final visual redesign should animate panel bounds and dock relocation with coordinated geometry, artwork and speed/guidance identity, preserving immediate legibility, without replaying startup. Test repeated rapid rotation, active native/external navigation, music seek/playback, search, dialogs, short landscape, Android 11 and modern Android. Do not lock orientation or force landscape; honor system setting. Verify no route reset, duplicate TTS, music restart, black map flash or clipped controls. All visual families must share the behavior.

## Signature redesign pass 1
Height-aware three-column large cockpit, compact landscape split and map-first portrait. Low-cost native tonal rim surfaces, prominent actual GPS speed, reduced chrome, compact journey metrics, map controls overlay, compact music transport layout, palette-bound route/marker and complete Material semantic color roles. Seven new palette entries append without changing existing saved indices; full six-stop reference ramps remain above. Pinned shortcuts remain in app drawer and portrait; wide shortcut placement and custom dock still need refinement. Visual QA on hardware remains pending; this is not a claim of matching all locked images or integrating all reference libraries.

## Signature redesign pass 2
Custom native side/bottom dock with selected tonal shape morph, bounded press scale and accessible tab semantics, compact scrollable side dock, palette swatches, nine categorized Settings sections with back navigation. Adaptive cached tonal gradients and rim contrast; no blur or actual optical refraction. Existing navigation, update and diagnostics controls retained. No full visual acceptance claimed. Other concept families, richer material and motion, indoor setup and physical verification remain pending.

## Visual families pass 3
Six persistent independent layout choices, with distinct native geometry for five additional families in wide and portrait. Horizon map overlay, Crimson sport gauge and split, Orbital radial gauge, Trackline upper information band, Aqua map-first bento. No fake controls or decorative vehicle imagery. First-pass variants are approximations, not pixel-identical approved artwork; panel drag sizing remains specific to Signature. All use retained map/media. Indoor visual-only setup via explicit parked confirmation if no active navigation, revokes on reliable moving fix or background; no relaxation of installation, diagnostics, factory actions or navigation permission checks. Further visual QA, miniature height testing, genuine optical refraction and coordinated bounds morphing remain pending.

## Navigation-first pass 4
Keep existing native tracking and voice active while requesting route alternatives or pit-stop previews. Preview age measured from request start, not response; bounded first match accounts for vehicle movement since request. Route tracker uses elapsed time since last accepted projection for bounded GPS-gap recovery (maximum recovery window 500 m, heading/cross-track checks retained). Suppress voice while route match is uncertain. Retry GPS registration even before route starts, retain explicit permission requirement. Smooth only decorative speed arcs; numerical speed and invalid-fix state remain immediate. Added JVM regressions for acquisition, gap recovery and distant destination rejection. Physical city/highway/flyover/parallel-road and background tests still required. No verified speed-limit or external geometry data added.

## Navigation-first pass 5
Gesture-driven free map mode with explicit recenter, first reliable camera fix without world-view fly-in, bounded stationary camera jitter suppression and shortest-angle bearing smoothing. Raw GPS marker remains truthful; heading arrow only on valid moving bearing, no predicted location. Stale position removes marker/arrow. Retain turn until five metres beyond matched manoeuvre instead of skipping before it. Conservative English direction glyphs accompany verified text only, unknown instructions remain text. Added JVM regressions. This is a directional marker, not a 3D vehicle model or live traffic/speed-limit integration. Physical map, route and device tests remain mandatory.
