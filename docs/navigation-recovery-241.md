# Navigation recovery 2.4.1

- The active foreground navigation service is sticky, so Android can recreate it after process pressure on a head unit.
- A recreated service reloads only the persisted destination and route preferences. It waits for a fresh, usable measured GPS fix and calculates new geometry; old geometry, progress, ETA and GPS are never restored.
- Failed rebuilds use bounded exponential backoff from 30 seconds to four minutes. Explicit stop, external-navigation takeover and session clearing cancel automatic recovery.
- This is CI/emulator-verified continuity logic. Process-death, screen-off and on-road recovery still require physical Blaupunkt, phone and tablet validation.
