# LumaOS 2.2.2 navigation recovery

- Confirmed departures are eligible for auto-reroute immediately. Preview requests no longer impose a 45-second delay on wrong-turn recovery. Repeated requests are limited with completion-based backoff.
- A reroute result starts from the measured request fix internally. The existing bounded route-gap recovery confirms the current location before displaying new guidance after a long response.
- Expired or displaced route-choice previews clear automatically so they cannot block rerouting indefinitely.
- The map uses an arrow in both flat and perspective views. A ringed, screen-aligned arrow represents unknown course, distinct from a measured course. Position still disappears when the fix is stale.
- The remaining route projection wraps longitude consistently at the antimeridian.

Regression tests cover rate limiting, stale GPS, slow reroute recovery, acquisition, expired previews and route projection. Physical road tests remain necessary for flyovers, parallel roads, GPS recovery and Android 11 head-unit frame pacing.