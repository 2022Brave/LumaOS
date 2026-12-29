# LumaOS 4.4.14: SDK and physical acceptance

## Google SDK
Consult the current official [Navigation SDK requirements](https://developers.google.com/maps/documentation/navigation/android-sdk/setup-overview), [Navigation policies](https://developers.google.com/maps/documentation/navigation/android-sdk/policies), [Navigation key setup](https://developers.google.com/maps/documentation/navigation/android-sdk/get-api-key) and [Places SDK setup](https://developers.google.com/maps/documentation/places/android-sdk/get-api-key).

- Navigation SDK 7.x needs target API 36, minimum API 24, Google Play services, sufficient RAM (2 GB), OpenGL ES 2.0 and official notices; it replaces the standalone Maps SDK in its build variant.
- Navigation SDK is restricted to eligible commercial applications under Google's policies. Personal-only use must not be enabled by simply supplying an API key. Obtain written clarification/authorization if applicable; keep the compile-only gate otherwise.
- Build configuration is not service validation. Confirm intended project/billing, enabled Navigation SDK and Places API (New), and API/application restrictions for the exact package and signing SHA-1. The debug package has a different identity. Do not paste or log API keys.
- On an eligible authorized signed build, while parked: verify local hardware preflight, Places autocomplete and selected Place Details response; accept official SDK terms when prompted, request actual route, check whether route status is OK. End guidance and verify cancellation/back/permission-denied behavior. Re-test on the actual Blaupunkt. Do not mark either service verified from a successful compile.

## Vehicle hardware acceptance
Park for all pairing and interaction tests. A passenger may observe real guidance during a trip. Do not manipulate dashboards or development commands while driving.
- Direct Classic/BLE ELM scanner: compare advertised PIDs with a reference reader. Record engine idle RPM, actual coolant and speed as available. Unplug, reconnect; verify fresh/stale/unavailable states without fabricated values.
- Phone-owned scanner: verify relay source and priority, then disconnect phone. Check LumaFIN on the receiving phone for current OBD values and a saved fuel transaction; replay same payment to verify deduplication.
- Bluetooth audio: play, pause, previous, next using touch and physical steering controls. One action per deliberate press. Disconnect/reconnect; compare title and playback state. Check Android Auto OEM auto-start separately.
- Verify Retro, Expressive, Glass in portrait/landscape. Ensure navigation controls and attribution remain uncovered. Glass advanced optics only on capable, stationary devices.
- Lite Blaupunkt: confirm stable guidance and playback during a representative sustained session; Ultra S24+/Find X10: compare stock system display modes and actual measured frame pacing, heat and memory. A requested 120/144 Hz is not proof of sustained 120/144 FPS.

## Optional parked ADB benchmark
Use `bash scripts/luma-field-benchmark.sh start com.lumaos.launcher` before a session and `bash scripts/luma-field-benchmark.sh finish com.lumaos.launcher report.txt` afterward. For debug, use `com.lumaos.launcher.debug`. Select the connected device with ANDROID_SERIAL when multiple devices exist. Report is local; review before sharing. HWUI graphics counters are not complete native-map GPU timings; supplement with device observations and proper GPU profiling. Neither command performs any Bluetooth/OBD, location or payment operation.
