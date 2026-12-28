# LumaOS future editions

Approved direction: two separate APKs in the future, one optimized for Blaupunkt Palm Bay 1000 and one for modern high-end phones and tablets. Do not fork the repository or duplicate navigation, OBD, media, phone-link, persistence or signing logic. 4.4.8 adds separately compiled Lite and Ultra debug test APKs from one module. Production still uses Universal and its existing signing/OTA until field acceptance gates pass.

| | Head-unit edition (Lite) | High-end edition (Ultra) |
| --- | --- | --- |
| Target | Palm Bay 1000, 4 GB/64 GB, actual firmware and 1280×800 display | OPPO Find X10, Galaxy S24+, future tablets |
| Rendering | Conservative static surfaces, no optional animations by default, functional hardware-dependent controls | Rich GPU-gated glass, dynamic ambient art and display-supported refresh modes when thermal headroom permits |
| Layout | High-contrast landscape first, large reachable controls, RHD defaults | Independent responsive portrait/landscape layouts, scalable widgets, richer effects |
| Connectivity | Bluetooth media/OBD, vendor settings links, explicit Android Auto launch | Companion handoff, local media sessions, connectivity and richer diagnostics |
| Navigation | Same validated guidance engine, Google maps when configured, free backup | Same engine, Google maps when configured, free backup |

Provision future Gradle product flavors from one application module or shared :core modules. Share tests, preference migrations, route handoff schema, read-only OBD and user settings schema. Keep critical features in both; do not use edition-specific simulated data. GPU, memory and refresh rates must remain runtime-detected, not assumed from device name. No full-load CPU/GPU targets: sustained smoothness and thermal stability matter more than resource saturation.

## Release and migration gate
- Preserve the installed com.lumaos.launcher identity and existing signing key for head-unit upgrades, unless explicitly agreed otherwise. Decide whether Ultra should use a separate package (side-by-side install) or share the same application ID (mutually exclusive upgrades) before changing any identifiers.
- Set separate variant-aware artifacts, independent signed OTA channels and verification of expected package, variant, signer and increasing version code. Never allow an updater to cross-install another edition.
- A distinct app ID/signing SHA-1 combination needs the relevant Android Maps key restriction. Keep secrets in the existing CI secret path; do not commit or log them.
- Verify both APKs in CI and run device acceptance tests. Preserve backward-compatible preference migration and fallback maps.

## First field gates
1. Accurate GPS reacquisition, navigation progress and stale-state suppression, reliable search, truthful provider state.
2. No overlap or clipped controls at actual landscape resolution and phone portrait/landscape; driver-accessible media controls and independently customizable themes.
3. Bluetooth phone audio and media transport, explicit destination sharing, tested external navigation handoff; Android Auto auto-launch follows supported OEM/phone controls, not forced interception.
4. Supported read-only OBD PIDs and stable concurrent phone/OBD connections; unavailable readings remain unavailable.
5. Measure sustained frame pacing, CPU/GPU/thermal behavior and audio, then select edition defaults. Keep Lite usable when Google Play services or newer rendering APIs are absent.

4.4.8 candidate: Gradle property `lumaEdition=lite|ultra` selects the debug build only; CI builds separate named APK artifacts. No new production application ID, signing change, or alternate OTA channel. See V448_FIELD_TEST.md.

## 4.4.9 packaging candidate
- The same Gradle edition property now controls release artifact naming and installs an explicit edition marker in the application manifest. CI validates release packaging for both editions without signing or publishing; test APKs remain debug builds.
- The updater resolves only the matching edition artifact and checksum (Universal: `LumaOS-VERSION.apk`; Lite/Ultra: `LumaOS-VERSION-lite.apk` / `LumaOS-VERSION-ultra.apk`). Download metadata, archive manifest edition, package, version, hash and pinned signer must agree. Legacy unmarked artifacts are accepted only by Universal. No automatic fallback to another edition.
- Current stable Universal workflow stays unchanged. Publishing additional editions requires an approved release process, matching signed APKs/checksums and physical acceptance. Same package means mutually exclusive installs, not side-by-side. An intentional manual same-key edition transition may be possible; automatic OTA never crosses editions.
