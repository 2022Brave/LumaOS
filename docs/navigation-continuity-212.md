# Navigation continuity follow-up

- Fix the UI clock race: compare fixes against actual monotonic time when new callbacks arrive; UI ticks still invalidate old fixes. No relaxation of 10-second/50-m validity.
- Provider arbitration uses a small age penalty and continuity bias. Diagnostics in Navigation settings show actual enabled state, precise permission, selected provider, accuracy, age, registered listeners and last observation reason. In-memory only; no coordinates or telemetry exported.
- Same-provider measured course fallback requires precise real positions, moving speed, meaningful displacement above uncertainty and plausible travel. No extrapolation.
- A single map source holds one marker. Symmetric dot for uncertain course, directional sprite for measured course, empty feature collection on GPS loss. Map camera may retain last viewport but no live marker is retained.
- Long outage recovery beyond the old 500 m window needs two distinct precise direction-consistent fixes; bounded to 1.4 km. Weak fixes may pause guidance but cannot trigger reroute. Existing route, arrival and direction tests retained.
- Confirm real-world GPS acquisition, route matching on parallel roads/flyovers, marker rendering and battery/thermal before claiming reliability. Grade separation cannot be established by 2D GPS alone.
- Map label work and shared map regression are already in the preceding 2.1.1 release. Further renderer tuning awaits physical validation; existing conservative renderer stays in place.
