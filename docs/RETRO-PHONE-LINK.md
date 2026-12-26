# LumaOS 3.4 — Retro / Material 3 Expressive

The new default Home contains large Navigation, Music, Phone, Cockpit, Saved places and All apps controls. Home always uses a bottom dock. Existing navigation/cockpit screens and saved preferences are retained. Appearance offers Retro instruments and Material 3 Expressive, plus Retro Amber / Phosphor Green palettes; the Škoda palette remains the default. Retro shell surfaces use matte outlines and monospace instrument labels. No animated scanlines or continuous shader effects are added.

## Phone connection

Install this build on both phone and HU. Pair the devices using Android Bluetooth settings. On the HU choose Phone > Head unit and select the phone; on the phone choose Phone > Phone and select the HU. Connect on both (the HU waits briefly). Grant Nearby devices on API 31+, and notification listener access on the phone for Google Maps guidance and supported media sessions. Connections are explicit and stop from either app or the ongoing notification.

The app uses bonded-device secure RFCOMM, accepting only the selected peer. A versioned handshake verifies opposite roles. Messages have bounded lengths and an allowlisted schema. A heartbeat closes stale connections; disconnect clears phone instructions and controls. No identifiers, locations, track titles or notification content are written to diagnostic logs. No cloud server, hidden A2DP APIs, root, accessibility screen scraping or foreground-stealing loop is used.

- **Guidance:** Start Google Maps navigation on the phone. The phone listener forwards reported turn text/ETA, displayed over the HU map using the existing external-navigation presentation. This is not access to Google's route geometry. Stopping Maps guidance clears the instruction.
- **Destination search:** Share a Google Maps place to LumaOS on the phone, review the destination name and Send destination. Confirm Search on LumaOS on the head unit. Short links without a name need manual text entry. This searches afresh; it does not reproduce the phone's calculated route or silently replace active guidance.
- **Media:** The phone sends active-session track/artist/player metadata and supported previous/play-pause/next controls. Commands carry session revisions so a stale button cannot control a different player. This does not transfer music files, decode audio, browse playlists or expose seek controls. Play the playlist on the phone; select Blaupunkt as its Bluetooth media output. Audio stays on the factory A2DP receiver. Artwork is not forwarded in this version.
- **Android Auto:** A default HOME launcher cannot change the projection app's private autostart preference or stop another app launching itself. Use the Phone page to open Bluetooth settings/default Home and assign the factory Bluetooth player. Disable automatic/wireless projection in the HU projection app while retaining Bluetooth audio/calls. No app-disable command is issued. The exact setting requires the installed projection app's name.
- **Firmware:** Some aftermarket HUs use a private Bluetooth MCU and do not expose paired devices/RFCOMM to Android. The link reports failure; it cannot promise functionality on that firmware before physical testing. Audio may still work via the factory app. Reconnect is explicit; no background boot auto-start.

## Validation

JVM tests cover peer selection, freshness, frame bounds, command allowlisting and Maps-share extraction. Instrumentation covers Home navigation/orientation and phone guidance surviving local-listener refresh then clearing on disconnect. Existing cockpit tests now navigate to Cockpit explicitly because the launch destination is Home. API 28/30/35 CI and physical head-unit/phone acceptance are required. No field success is claimed by these tests.

Google API key/SDK integration is a separate pending task. This change does not consume the saved MAPS_API_KEY or call paid Google endpoints.
