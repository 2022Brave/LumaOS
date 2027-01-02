# Bulk E2 — Google map unavailable layout, Spaces and private trace measurements

## Verified baseline
- Draft PR #99, head a9add93f, workflows #409/#410 passed, including both edition builds, keyless Navigation SDK previews and runtime API 28/30/35. Signing job skipped; production remains v4.4.20.
- Reviewed actual API 28 and API 35 #410 visual artifacts: Spaces are functional, but narrow portrait selector clips long names, similar metric panel geometry remains in Expressive and Glass. Earlier API 28 keyless Drive screenshot showed retry obscured by an editable gauge.
- Neither keyless builds nor these screenshots prove authenticated navigation, physical GPS, OBD, LumaFIN, high-refresh or head-unit thermal behavior.

## Native changes
- In modern Drive, Maps and Navigation Space (outside destination review), Google-unavailable layout now owns the status and retry alongside speed and preserved active guidance in a reserved, scrollable instrument region, avoiding overlay competition. Shared native map lifecycle and Google-ready canvas preferences remain unchanged. There is no replacement map or fabricated guidance. Destination review retains its separate existing status flow.
- Narrow Spaces selector gives full two-line title and dedicates a separate actions row; 48dp controls, dedicated horizontal swipe affordance, current navigation and edit rules retained. Retro uses ruled instrument readings; Expressive uses an asymmetric tonal primary panel; Glass adopts a quieter open hero and supporting lens. No imported visual assets, expensive shader or web runtime.
- Parked historical relative trace replay adds observed-sample radius selection (50/100/250 m), connected sample path length, number of segments and observations. Measurements use bounded existing relative local GPS trace samples, not a road network or Google-generated content. No connection is invented across recorded gaps; absent distance remains unavailable. Selection is local and does not persist or upload new coordinates. Counts describe sampled observations, never pothole counts, safety, exact driven odometer distance or road coverage.

## Shared mapping resource disposition
Reviewed canonical repos/metadata; no external library or code imported.
| Resource | Decision |
| --- | --- |
| maplibre/maplibre-gl-js | Alternative browser map renderer; excluded by Google-only policy. |
| visgl/react-map-gl | React map wrapper; excludes native Android use. |
| visgl/deck.gl | Visual aggregation ideas for private historical traces, not its web runtime. |
| mapbox/supercluster | Point aggregation concepts for future larger recorded samples, not Google content. |
| JamesLMilner/terra-draw | Parked selection UX concept; native radius selection instead. |
| Turfjs/turf | Spatial math reference; simple native Kotlin measurements, no JS dependency. |
| anvaka/ngraph.path | Graph pathfinding; no local alternative navigation/routing. |
| uber/h3-js | Potential opt-in geospatial binning for future device-owned geographic observations, current traces are relative and unsuitable for geographic indexing. |
| protomaps/PMTiles | Alternative tile hosting pipeline; excluded. |
| OvertureMaps/data | Canonical data resource; not a runtime or navigation fallback; mixed upstream data license obligations. |

The mapping libraries are primarily JavaScript/TypeScript, not Android-native dependencies. License must be individually verified at a pinned revision before any future import; no license assumption or new build dependency here. Google service content is not exported, indexed, cached or used to manufacture independent map data. See https://developers.google.com/maps/terms and SDK-specific conditions. No provider, credentials, billing or signing changes.

## Gates
Unit tests cover gaps, finite/bounded radii, sample inclusion, and missing connected segments. Instrumented replay fixture tests radius count in three themes. Visual audit adds Navigation Space and keyless retry-vs-speed checks plus full Road title and existing theme screenshots. New candidate CI and screenshot inspection pending. Physical Google authentication/navigation, portrait/landscape, actual head-unit GPS/Bluetooth/OBD, trip link, 60/120/144 Hz validation remain open. Keep PR draft and production OTA unchanged.
