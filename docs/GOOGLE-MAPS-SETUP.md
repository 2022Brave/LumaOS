# Google Maps basemap (LumaOS 4.3)
LumaOS 4.2 and earlier always used MapLibre/OpenFreeMap; the API key could not change the renderer because they had no Maps SDK binding. This version adds Android Maps SDK 19.2.0 beside MapLibre.

## Signed release
1. In Google Cloud, enable billing and **Maps SDK for Android**. Restrict a dedicated Android application key to package `com.lumaos.launcher` and the **SHA-1 of the actual persistent release signing certificate** (not the debug SHA-1 or the SHA-256 used for OTA verification). Restrict allowed APIs to Maps SDK for Android.
2. On GitHub repository Settings → Secrets and variables → Actions → Repository secrets, add `MAPS_API_KEY` (also accepts existing `LUMAOS_MAPS_API_KEY` or `GOOGLE_MAPS_API_KEY`, in that priority order). Do not commit or paste it in issues/chat.
3. Build a signed release. The workflow summary indicates only whether a key was provided. A client API key is extractable from an APK, so Android application and API restrictions are essential.
4. In LumaOS → Settings → Navigation → Map provider choose **Google preferred**. Google loads only with a configured key and compatible Google Play services. If the renderer cannot start, or tiles do not finish loading within 18 foreground seconds, the existing free map loads with the same LumaOS route. Retry explicitly in settings. Free / offline can always be selected, and an enabled offline pack takes precedence.
5. If Google fails, check internet, billing, Maps SDK enablement, the exact package/SHA-1 restrictions, and whether Play services are available on the head unit. A load timeout cannot prove which of those conditions failed.

For local development put `MAPS_API_KEY=...` in ignored root `secrets.properties`, with a separately restricted debug Android key for `com.lumaos.launcher.debug` and the local debug certificate. Build without a key to exercise free fallback. CI intentionally does not inject the release key into PR/debug jobs.

## Boundaries
Google Maps here is **the native basemap**, not the Google Navigation SDK, Places API or Routes API. Existing LumaOS search, route calculation and turn guidance are retained. No Google map tiles or routes are copied into the free renderer. A user's phone can explicitly share a destination through Luma Link. The Google Maps application does not automatically export its searched routes to another launcher. Test outdoor GPS, real tiles and route guidance on the Blaupunkt and phone before relying on it.
