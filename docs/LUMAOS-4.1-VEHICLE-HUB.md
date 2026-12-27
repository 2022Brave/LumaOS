# LumaOS 4.1 vehicle hub and daily-drive improvements

Original implementation inspired by the feature ideas in Car Home (https://github.com/mrtanmaypandey/car-home), not a reproduction of its interface.

- Long-press any Home shortcut or use Settings → Cockpit → Customize Home layout. Separate portrait/landscape order and height preferences; critical shortcuts remain available.
- Media mute affects the Android music stream, subject to OEM volume routing; does not promise FM, Android Auto, call or external audio mute. Paused phone sessions no longer mask a playing local session; commands are guarded against source handover. Seek appears only for supported local media sessions.
- Vehicle → Vehicle hub: manual refuels in INR, full-to-full recorded efficiency and spending, cost/km, estimated range only with actual fresh OBD fuel level and user-entered tank capacity, parking timer, service/insurance/PUC dates. Reminders are in-app, not background notifications. No ECU writes.
- Optional dashboard weather now adds modeled visibility and US AQI where supported. Uses rounded location only while resumed; model data is not official Indian AQI. Data: Open-Meteo and CAMS.
- Gauge tick geometry is cached for stable layout size; glass gradient reused. No device FPS claim until hardware validation.

## Device checks
- OPPO: portrait/landscape Home; long-press, tile reorder, reopen, switch orientation; mute/unmute music; open different local players; seek when supported; use vehicle log without scanner, confirm unknown readings are unknown.
- Blaupunkt: repeat in Lite/Eco and Adaptive; test Bluetooth media, physical steering controls, scanner and connection loss while parked; paired Luma Link route sharing; OEM Android Auto launch behavior. Do not change layouts or enter data while driving.
- Still outstanding: live Google Maps SDK/Navigation SDK provider with restricted key and billing configuration, automatic phone Google Maps search/route capture beyond explicit share and notification guidance, OTA validation on physical devices, OEM projection policy, BLE and manufacturer-specific PIDs, encrypted Wi-Fi sync, Indian AQI feed, fully adjustable non-map layouts.

CI is the gate for production OTA. No production signing key or API key embedded.
