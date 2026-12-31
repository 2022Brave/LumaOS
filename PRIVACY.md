# LumaOS privacy
Location permission is optional. Google Maps is the only launcher basemap; when its configured SDK operates, Google receives the data needed for map rendering. Search is an explicit Google Places autocomplete request; selected Place Details verifies identity and location. Selected Google place data is transient, not written to saved places, recent destinations, recovery logs, or another provider. User-entered/saved/shared locations may be stored locally. A user-started authorized Google Navigation SDK journey uses Google services for location, directions, voice, rerouting and navigation; Google applies its own terms and privacy policy. No Photon, Valhalla, OSRM or MapLibre fallback is used in the launcher. The optional separate Places verification requests only an ID then discards it. A request may be billed. No API keys or precise journeys are logged by the launcher.
User-initiated JSON export may contain precise user-saved locations and is not encrypted by LumaOS; choose a trusted destination. Imports merge validated records. Optional notification access reads current supported guidance and media state locally. See [Google Maps Platform terms](https://cloud.google.com/maps-platform/terms), [Google privacy policy](https://policies.google.com/privacy), and [LumaOS usage terms](TERMS.md).

Optional notification access also grants Android MediaSession access. LumaOS reads current media metadata, artwork, playback status and the limited current queue exposed by a local media session, and issues transport commands when controls are pressed. No media history is uploaded or stored.

The update client requests public stable release metadata and APK/checksum assets from GitHub. No personal information or signing secrets are sent. Android system download service may continue while the app is closed; installation requires explicit confirmation.

The launcher enumerates installed launchable apps and icon packs locally. Bluetooth permission is optional and used for adapter/profile status and paired-device count. USB and battery readings remain local. Frame timing samples stay in memory. LumaOS does not read device contents, vehicle bus data or upload installed-app lists.

Optional online weather is off by default. When enabled, rounded coordinates (0.05-degree grid) are sent to Open-Meteo no more frequently than every 15 minutes in a resumed activity. No weather location history is persisted. Speed warning and display calibration are local.

Older imported offline map/graph files are not used by the Google-only launcher. Existing user files are not silently deleted.

While visible, LumaOS observes system Bluetooth/USB change broadcasts and queries actual connection state. Factory app assignments remain local. Optional device ambient sensor and short diagnostic samples stay in memory. No Bluetooth addresses, raw CANbus data or vehicle commands are collected.
