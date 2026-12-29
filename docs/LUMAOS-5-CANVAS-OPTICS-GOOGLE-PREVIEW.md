# LumaOS 4.4.12 – immersive canvas / Google SDK preview

Based on PR 90 (1089753): normal builds preserve the previously passing navigation and signed OTA paths.

- All modern pages use immersive system-bar policy except search, touch exploration and startup; interactive cutouts remain guarded.
- Retro dock has hard VFD indicator geometry, Expressive uses a filled active tile, Glass uses luminous focus. Settings sections are borderless or use a thin seam/tonal grouping.
- Drive media placement and width are stored separately for each theme and portrait/landscape. Small screens move side layouts to bottom; navigation widgets keep a separate area.
- API 33+ procedural runtime shader samples the app-owned ambient field with edge bending, softened samples, direction-dependent rim and static dither. It never reads a map framebuffer. Existing artwork RenderEffect stays separate. Lite, lower API, constrained/active driving and unsupported hardware use static gradients.
- CI separately compiles Universal, Lite, Ultra and the keyless Google SDK preview, and runs the Android runtime job on API 28, 30 and 35 for this branch.

## Google SDK migration

Google Navigation SDK 7.4.0 replaces (not coexists with) Maps SDK in the preview. Places SDK 4.4.1 provides the native new autocomplete widget and place-details session completion. The preview is not the production map provider. No Google service calls are made in the keyless preview; the normal stable build continues existing provider selection.

Build: `./gradlew -PlumaGoogleNavigation=true :app:assembleDebug`.
This variant uses target SDK 36; stable remains 35. Android min SDK remains 28.

Before a live preview is enabled:
1. Confirm commercial application eligibility under Google's Navigation SDK policies, or obtain Google's explicit authorization. See https://developers.google.com/maps/documentation/navigation/android-sdk/policies .
2. Enable the Navigation SDK and Places API (New) in the eligible Google Cloud project. Confirm billing/quotas and Android package/SHA-1 restrictions for the actual signing certificate. The debug application ID is com.lumaos.launcher.debug.
3. Supply Google's official SDK NOTICE.txt and LICENSES.txt in app/src/googleNavigation/assets/google-nav/; use the authorized build flag only after all prerequisites. Do not commit API keys. 
4. Keep existing provider operational until the signed native Google experience is tested on actual head-unit hardware, precise location, junctions, flyovers, service roads, route deviations and recovery, with Google attribution visible.
5. Only then migrate Google route state into persistent Drive/Maps widgets and replace the free provider if user still wants Google-only.

The preview includes Google-managed guidance UI, explicit destination confirmation/start, location gating, no automatic billable route on launch, cleanup on leaving, and persistent media transport in the preview. It is not yet synchronized into the normal Drive dashboard.
