# LumaOS 4.2 connectivity and navigation handoff

## Phone / Blaupunkt test plan (parked)
1. Install the same signed version on phone and head unit. Confirm Android-visible Bluetooth pairing; select each other in Phone Link and use Head unit / Phone roles. Keep Retry enabled only if you want the link to reconnect until explicitly disconnected.
2. Test Bluetooth audio through the factory player, not through an audio relay. Start a track on the phone: title, artist, supported controls, bounded artwork and progress may appear in LumaOS. Album art and clock require both devices on v4.2+ and player metadata support.
3. In Google Maps, share a place or direction link to LumaOS. Long URLs with explicit names / destinations are parsed. For short links press Resolve (HTTPS Google hosts only), review or edit the resulting place, then send. Exact coordinate shares open a location for review. No automatic interception of phone search history, no reconstruction of Google's route, no automatic navigation start.
4. Start phone Google Maps navigation after granting notification access. The existing link relays actual active notification instructions; ending navigation and disconnecting clear them.
5. Connect the scanner directly in Vehicle → Classic Bluetooth or BLE scanner. For BLE, scan while parked and select your adapter; compatible serial GATT profiles are FFF0, FFE0 and Nordic UART. Some adapters need pairing, vendor-specific protocols or may not expose these profiles. Only allowlisted ELM setup and Mode 01 commands are sent. No fault-code clearing, actuator commands or manufacturer-specific guesses.
6. If the head unit does not expose its scanner, connect the scanner in Vehicle on the phone and leave Luma Link connected. The head unit can display validated fresh readings relayed from the phone. Direct local scanner readings win. Disconnect the scanner on its originating device.
7. Set LumaOS as the default launcher on the head unit; configure factory projection app under Phone → Factory automotive apps if needed. Phone → Projection app settings opens the assigned app's settings. Disable its auto-start within its own settings if supported. Home action in the link notification is user-initiated; LumaOS does not forcibly stop projection or steal focus. Head unit firmware may still auto-launch Android Auto.

## Google-native navigation prerequisite
The saved Maps key alone does not prove Navigation SDK access. Native in-app Google turn-by-turn requires the separate Google Navigation SDK enabled in the Google Cloud project, billing/quota configuration, Android package/signing-certificate restrictions, Google Play services on the head unit, SDK licensing/attribution and user terms acceptance. Current SDK 7+/8+ requires target SDK 36; SDK 8+ requires AGP 9.0.1+, Gradle 9.1+ and Kotlin 2.3+. Production currently targets 35. Upgrading those dependencies and validating the head unit must be done separately from this connectivity release.
Official references:
- https://developers.google.com/maps/documentation/navigation/android-sdk/setup-overview
- https://developers.google.com/maps/documentation/navigation/android-sdk/pricing
- https://developers.google.com/maps/documentation/navigation/android-sdk/route
- https://developers.google.com/maps/documentation/navigation/android-sdk/quick-reference

No production Google API key is read, logged, or embedded in this change. Native LumaOS/MapLibre routes remain independent. Secure Wi-Fi fallback, full Google navigation integration, arbitrary phone search synchronization and unsupported adapter protocols remain open.
