# LumaOS product contract

LumaOS is an original, native Android automotive launcher. Its purpose is to make the essential driving tasks easy to see, reach and trust. It is independent from LumaNAV; do not share their screen compositions or package identity. Package: `com.lumaos.launcher`. Preserve the established release HOME alias and signed upgrade path.

## Users and hardware
- Lite: Blaupunkt Palm Bay 1000, reported API 28 runtime, 1280×800 landscape, approximately 4 GB RAM and 60 Hz. Prefer functionality, low memory, immediate stable feedback and large controls over effects. Verify the actual head unit; do not assume its vendor OS implements every Android API.
- Ultra: Galaxy S24+, OPPO Find X10 and future tablets. Use the actual supported display modes, GPU, RAM, thermal and power conditions; up to 120–144 Hz where supported, without forcing expensive rendering into Lite.
- Refuse to invent vehicle readings, speed limits, tyre pressures, AC data, fuel, connectivity or route progress.

## Product hierarchy
1. Navigation (Google Maps and Places, Navigation SDK only where authorized): edge-to-edge native map, readable turn/ETA/distance, deliberate GPS uncertainty, safe recovery and real-world junction verification. Never silently substitute MapLibre, Photon, Valhalla, OSRM or another provider. If Google cannot run, show a clear unavailable state and retry. Existing saved user places remain available; dormant legacy data/code is not a selectable or network fallback.
2. Default launcher: glanceable operation, floating bottom dock integrated with media, Home, Drive/Cockpit, Map, Music, Vehicle, Phone, Apps, Control Centre, Appearance, unrestricted Settings. Dock hides on appropriate idle screens around ten seconds; accessibility and interaction take precedence. No proprietary Android Auto takeover claims.
3. Three genuinely different visual languages (DESIGN.md). No decorative car render in the primary driving area. Landscape and portrait parity.
4. Native media sessions and steering-wheel keys; local/Bluetooth transport and reconnection, no USB playback expansion, Metrolist as an external player, no bundled unlicensed implementation.
5. Read-only OBD with supported PID discovery, explicit units and quality, authenticated versioned CarLink to LumaFIN, peer isolation, idempotent fuel synchronization and no fabricated estimates. No write/actuator control without separate explicit approval.

## Acceptance and publication
A feature is implemented, CI-verified, published or field-verified; report these as distinct states. Lite/Ultra APKs must be built separately and physically tested before separate signed OTA release. Signed identity and version monotonicity are non-negotiable. Do not auto-merge an unvalidated navigation candidate. Do not re-enable scheduled automation without owner approval. Keep old stable OTA available until the replacement meets functional and design acceptance. Urgent unrelated functional/security fixes can ship separately.
