# LumaOS 5 — design and Google navigation migration

## First milestone
* Central immutable semantic tokens supply the existing MaterialTheme compatibility adapter.
* VFD, expressive, and optical surface materials, playback controls and motion share that token source.
* Driver transport uses real session actions and a reserved region in Drive, including when the dock is hidden.
* Android map diagnostics report key presence in the installed manifest and Google Play services independently. They never display the credential.
* Existing version identity, signed release behavior, layout keys, navigation, OBD, media and finance contracts remain intact.

## Next milestones
1. Migrate all screens, status bar, dock, editors and dialogs onto the primitives; distinct screen layouts and typography. Make Drive media placement/size editable with collision-safe migration.
2. Replace Maps SDK dependency with a pinned compatible Google Navigation SDK (do not put both SDKs in one APK). Use its supported navigation/map views and navigation listener lifecycle; maintain Google attribution. Integrate Places SDK (New) with autocomplete billing session tokens and a confirmed destination. Preserve saved locations and explicit phone share intents.
3. Use Navigation SDK as authoritative source of guidance, route progress and rerouting. Validate permissions, Google Play services, TOS consent and head unit renderer; account for GPS loss, connection failures and parallel roads. Respect Google content policies. Do not charge for speculative route requests; initiate on explicit destination confirmation.
4. Test signed APK with Google-restricted key, Navigation SDK and Places API (New) enabled and billing configured. Validate real route/search on Blaupunkt and phone; no assumption that API key presence establishes authorization. A debug build has a different application ID and signing certificate.
5. Once the Google end-to-end path is verified, retire Photon, MapLibre/OpenFreeMap, offline graph, Valhalla/OSRM and legacy navigation-specific content. When Google is unavailable, show an honest retry/error state while preserving basic launcher, telemetry and playback; no automatic cross-provider switching.
6. Implement bounded backdrop-only AGSL API 33+ renderer; API 28–32 or constrained hardware retains cached gradient/rim material. Avoid map framebuffer capture. Test Lite and Ultra with real hardware.
7. Test every design × edition × form factor; only then publish signed OTA. The migration branch is not a new stable OTA release.

References: https://developers.google.com/maps/documentation/navigation/android-sdk/setup-overview ; https://developers.google.com/maps/documentation/places/android-sdk/place-autocomplete ; https://developers.google.com/maps/documentation/navigation/android-sdk/pricing .
