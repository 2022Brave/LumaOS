# Head-unit compatibility (2.3.0)

The user-provided Blaupunkt Palm Bay 1000 diagnostics report Android release 11 **and SDK 28** (the Android 9 API contract). The discrepancy is firmware-specific; the SDK level determines app compatibility and API availability. Observed: 8 CPU cores, 3814 MiB RAM, about 1255 MiB free at that moment, OpenGL ES 3.2, 1280x800 / 288 dpi / 60 Hz, GPS/network/passive providers, and no exposed sensors. No Android Automotive OS feature was reported.

- API 28 minimum; runtime gates on API 28, 30 and 35 for PRs and main. API 28 emulator uses a portrait base of 800x1280 at 288 dpi for landscape rotation and layout regression coverage.
- Use legacy display, home selection and foreground service APIs when needed. Navigation still requires valid location measurements; Android's absence of sensors does not establish vehicle heading or CAN data.
- If thermal status is not exposed, use a conservative motion/refresh budget and describe it as unavailable. Keep low-memory devices and Android-reported memory pressure within the same budget. Modern devices still use supported refresh, memory and thermal information.
- Preserve persistent APK signing, package identity, incremental version codes, release checksum and OTA verification. The signed build checks the minimum SDK in APK metadata.
- The diagnostic report found vendor packages but no candidate vehicle events or retained changed samples. No RPM, steering, CAN, or vehicle data integration is inferred, and no vendor service is invoked.

Emulator and JVM test results are not physical-device certification. Verify a signed install/upgrade, launcher selection, both orientations, touchscreen and Settings, map/GPS, offline or network recovery, media, navigation foreground service and sustained rendering on the actual head unit, with additional checks on modern phones/tablets.
