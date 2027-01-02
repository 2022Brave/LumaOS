# LumaOS visual system

Companion to PRODUCT.md. Source of runtime tokens: `ui/design/LumaTokens.kt`, `ui/Theme.kt`, `ui/design/LumaSurface.kt`, `ui/design/LumaControls.kt`, `ui/LumaV4Screens.kt`, `ui/V4Canvas.kt`. Prior implementation details are in docs/LUMAOS-5-DESIGN-MIGRATION.md. This document establishes the permanent design contract, not a claim that all surfaces already meet it.

## Design intent
An original premium instrument panel, not a generic SaaS dashboard: a coherent road-first landscape, calm negative space only where it improves readability, clearly bounded glanceable information. Use a single primary number or action as the anchor (speed in Drive, immediate manoeuvre in guidance, track controls in Music). Prefer full-bleed map/artwork, optical alignment and a clear content grid. No nested layers for their own sake.

## Theme identities
- **Retro VFD**: black/near-black field, authentic restrained amber or phosphor, monospaced tabular instrument values, wireframe icons, hard cuts, thin functional boundaries, low glow; physical instrument motion, not a cheap neon imitation.
- **Material 3 Expressive**: neutral graphite and selected OEM accent, layered tonal planes, distinctive asymmetric shapes, legible expressive sans and filled functional icons; selectively expressive movement. Avoid a ubiquitous blue-purple undertone. 
- **Water Drop**: true dark base (Emerald/Monochrome retain AMOLED black), neutral translucent optical planes, restrained edge highlights, curved geometry, intentional depth and quiet motion. Refraction only where the underlying content is owned/allowed and actually sampled. Do not capture or distort Google map imagery, its controls, branding or attribution. On API 28/Lite use stable static material. Media/image refraction is not proof of live app-wide refraction.
- Day mode must preserve contrast and each theme's geometry/material identity; not an inverted screenshot. Preserve manufacturer defaults (Škoda Emerald/silver/black). Use accent selectively for semantic state, not every surface.

## Shared hierarchy
- Use an 8dp major grid with 4dp optical adjustments. Prefer 16–24dp screen insets (adjust to safe cutouts), 8–16dp related controls. Avoid arbitrary gaps from nested padding. Every major area must have an actual purpose.
- Use the bundled LumaSans for primary text, digits with tabular metrics, LumaMono for VFD instrument values. Typography levels should be driven by task: primary display, section title, body, supporting label. On 1280×800, text must remain readable at actual dashboard distance; verify Android font scaling.
- At least 48dp hit targets, preferably 56–72dp for frequently used navigation and music actions. Never scale controls below usable size. Use icons only when recognizable, pair unfamiliar shapes with functional text/content descriptions. Never obscure Google attribution or navigation.
- Theme controls: VFD cut geometry, M3 filled/asymmetric, glass optical geometry with a static fallback. No universal pill treatment. One active/primary CTA per group; secondary actions calmer.
- Large Previous, Play/Pause, Next; speedometer, next manoeuvre, distance and ETA stay usable in portrait/landscape. Do not animate or arrange controls while the user is driving. Layout editing requires safe explicit parked state; saving/reset is deliberate.
- Home may use intentional framed groups for launcher shortcuts. Drive and Map route hierarchy dominate; dock/media may overlay only if map remains visible. Settings use grouped rows and collapsible sections, not nested card grids. Vehicle shows observed data or explicit unavailable state. Control Centre uses meaningful toggles with real permission outcomes.

## Review
For each significant change, audit existing symptoms and source, choose an original design direction and appropriate native reference, implement, capture actual rendered screenshots on representative sizes and themes, inspect hierarchy/spacing/typography/geometry, motion, accessibility, and performance. Correct defects; record actual evidence and missing validation in DESIGN_AUDIT.md. No invented screenshots, no declarations of visual completeness from CI. Prefer native Compose, Canvas, Path, AGSL, platform widgets rather than imported web components.

## Composition rule refinement (4.4.21)
Retro is a receiver console: shared instrument plane, functional divider keys and segmented media readout. Expressive is an asymmetric command surface: one priority action (first in user order), tonal secondary actions and artwork/transport side-by-side. Water Drop is an artwork-led stage: lens shortcuts, optical foreground transport with real owned artwork sampled only where quality/parked gates permit. Keep these compositional differences as features evolve; changing only shape, tint or font is not sufficient. Drive always paints the map to its configured viewport edge, with a compact readable status overlay and foreground safe insets; no hidden decorative map snapshots.

## Water Drop 4.4.21 optical-control contract
- A single moving selection lens communicates dock location; actual selection and hit bounds never wait. No copied Apple screen, icon set, colours or composition. Controls are Luma-specific, and navigation-critical input remains sharp and stable.
- Optical source priority: explicitly owned media bitmap in stage coordinates; otherwise the owned ambient field, or static material. Refraction bends the rounded boundary along its normal with restrained dispersion. Never snapshot Google Maps, other applications, or foreground text. Keep primary actions opaque.
- Switch glass magnifies its own track inside a clipped lens; the slider uses a shaded contact surface. Both retain native input, 56dp row targets, immediate semantic state, disabled styling and right-to-left track direction. Lite has no animated optics, GPU readback or new dependencies.

## Landscape controls and vehicle directory
- Physical receiver: shared instrument and slider bands, restrained separators, flat settings directory. Expressive: asymmetrical priority controls and engine readout, tonal actions. Water Drop: one shared material stage, restrained optical rim, sharp foreground content. The controls and directories are not separate decorative cards.
- In Vehicle, retain freshness-checked OBD values above installation/setup actions. No gauge if engine data is unavailable; the dash is an explicit missing reading.
- At wide widths, volume and brightness belong in the first Control Centre row. Preserve scrolling and native controls on narrower displays.
- Liquid Chrome, Silk Phosphor, Acid Cream and Clay are optional accent presets (existing indices preserved). Retro remains a phosphor/amber instrument language; only the new Silk Phosphor preset changes its phosphor hue. No decorative full-screen moving material while driving.

## Optical boundary refinement
For supported Ultra surfaces, derive the lens boundary from the actual uniform rounded Compose outline in physical pixels. Limit the optical edge band to the shorter side and 24dp, preserve center alignment and paint pressed feedback above the opaque optical material. Asymmetric or unsupported outlines use the static finish; never distort text, map content or attribution. No additional per-frame capture or decorative loop.

## Parked layout workspace
Keep preview visible beside the inspector on wide screens and above it on compact screens. Separate Layout, Widgets and Media into real semantic sections; controls remain in one scrollable inspector and switching sections never commits a draft. Native VFD instrument grid, Expressive solid selected geometry and Water Drop restrained optical planes are distinct. Always expose Save/Cancel and maintain the existing parked guard. Preview is a schematic, never a Google Maps capture.

## F1: Crystal Water Drop and adaptive Spaces
Water Drop uses neutral optical materials; palette is an accent, not a tinted sheet. Transmit only app-owned contrast-controlled content, use narrow directional highlights and static contrast protection over unknown/map content. Spaces add optional adaptive primary/companion arrangements with parked editing; collapse split if viewport or driving constraints require it. See docs/BULK-F1-SPACES-CRYSTAL-GUIDANCE.md.

## F2: Parked Spaces workspace
Provide a measured schematic preview, separate Order/Layout inspector and permanent Save/Cancel/Reset. Actual map and media content are never duplicated or rasterized into editor previews. Present requested size and effective split; compact fallback is explicit. A handle and accessible arrows arrange Spaces, with no committed state during manipulation. Compact split readouts favor real metrics over repeated decoration.

## F5: Space companion identity and optical scope
Use a continuous receiver instrument plane for Retro, asymmetric solid tonal panel for Expressive, and centered optical companion readouts for Water Drop. The latter may sample only the app-owned ambient field within its separate pane; no capture of the neighboring map or foreground content. Media controls retain actual source and playback actions. Readouts use tabular numerals and explicit unavailable data. The position rail replaces the previous numeric page counter, with accessible position semantics.

## F6: Compact landscape trip readouts
When a wide but short split leaves the lower observation band beyond the dock, Expressive and Water Drop use an asymmetric hero alongside one compact stacked readout column. Retro retains its divided inline instrument bands. Narrow/large-font layouts remain scrollable; never reduce a control below its touch-target minimum. A persistent open-navigation band may show provider remaining duration beside remaining distance only when its guidance fix is trusted.
