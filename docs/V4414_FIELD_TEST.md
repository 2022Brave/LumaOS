# LumaOS 4.4.14 field verification
This checklist is for parked setup and passenger-observed road testing. It does not assert physical verification.

## Vehicle / LumaFIN (Blaupunkt and phone)
- Park, switch ignition on, grant Nearby Devices, and select the known ELM Classic or supported serial-GATT BLE adapter. Verify the source says Direct scanner and the engine PID list shows actual advertised support.
- Compare fresh RPM, speed and coolant against a trusted scanner/vehicle display; no artificial data. Unplug the adapter and verify values clear/expire, not freeze. Reconnect the selected scanner.
- Test a phone-owned scanner through Phone Link, not simultaneous scanner ownership; verify Phone scanner relay and disconnection. Direct scanner has priority.
- Start LumaFIN sync on the selected paired phone, authenticate using the shown code. Verify OBD replies sent and fuel snapshots saved on LumaOS; independently verify the corresponding current readings in LumaFIN.
- Link a matching refuelling record once (actual litres and odometer required); reconnect/replay the same fuel payment and ensure no duplicate refuel. Verify refund handling.
- Test Bluetooth media playback, play/pause and previous/next while parked (both touch and steering-wheel controls). Confirm exactly one action per deliberate press, metadata changes, and no stale controls after disconnect. Confirm OEM Android Auto auto-start setting separately; a non-privileged launcher cannot override every OEM firmware policy.

## Navigation
- Verify Google preview build against the intended signing certificate, application ID and enabled Google services. Never expose the API key. Google Navigation SDK/Places production authorization and billing/terms acceptance must be verified before using them for real guidance.
- With a passenger observing, compare the same journey on parallel service roads, flyovers and complex junctions. Log mismatches, late turns and reroutes; no claim that 2D GPS uniquely determines road level.
- Legacy/native fallback arrival requires three slow, sufficiently accurate fixes over at least 3s, proximity to the route end and a narrow cross-track corridor. Check that weak positioning or a nearby service road does not prematurely complete a trip.

## Themes / rendering
- Check Vehicle and Vehicle hub in all three themes, phone portrait/landscape and 1280x800 hardware; verify controls are reachable without clipped text.
- API 33+ Ultra: check Water Drop field refraction, color separation and edge highlights; no live map or sibling capture in this shader. Monitor sustained frame times and thermal behavior. Test low-tier and older Android static fallback.
- Lite: verify stable navigation and media with reduced effects, no visual stalls during ignition reconnect.

Build includes regression tests for arrival confidence, PID health, relay and API 33+ shader construction. Real GPS, head-unit firmware, scanner support, LumaFIN receipt, steering controls, contrast and GPU performance remain hardware acceptance checks.
