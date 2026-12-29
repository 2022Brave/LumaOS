# Historial de cambios

## 4.4.15 (candidate)
- Parked, independent Google Places autocomplete and minimal Place Details live check in the standard Maps SDK build; no credentials, selected place, route, or raw service error are stored. Keyless and unavailable-services builds cannot run the check. Navigation authorization gate remains unchanged.
- Handle delayed steering-wheel key-up and duplicate previously accepted press timestamps without retransmitting remote media commands or releasing a newer accepted press.
- Add validation-state and hardware-key regression tests, usage terms and updated API-key setup instructions. No live Google/OBD/device verification or production publication from CI.

## 4.4.11 (candidate)
- Vehicle hub: adaptive six-month recorded-fuel spending bars and measured recent full-to-full intervals, with clear missing-data and linked-payment labels.
- Correct saved refuel measurements while preserving record identity and date; linked LumaFIN amount stays unchanged. Reject invalid numbers and chronological odometer rollback.
- Shared full-fill interval calculation keeps weighted economy and cost/km consistent with trend details. Added ledger regression tests; no simulated readings.

## 4.4.10 (candidate)
- Native theme-specific dock focus shapes and a short optional selection transition, without moving controls or delaying selected semantics.
- More layered artwork-derived ambient lighting on Music; smooth color change only on capable devices at a verified near-stop outside guidance. No animated wallpaper, copied assets, continuous shader or new web dependency.
- Lite and thermally limited devices use static visuals. Added tests for the decorative motion gate.

## 4.4.9 (candidate)
- Expressive Home icon wells, asymmetric surface geometry and sculpted media controls; preserve large hit targets and static Lite rendering.
- Edition-explicit release APK packaging and manifest identity, strict edition-aware OTA asset/checksum selection and archive verification. Universal production publishing remains unchanged; alternative production channels are not yet published.
- CI verifies both unsigned edition release packages alongside field-test debug APKs and JVM tests.

## 4.4.8 (candidate)
- Conservative precise-GPS lateral confidence and measured outgoing-course guard at mapped turns; hold uncertain progress instead of claiming flyover or service-road identity.
- Water Drop optics on real artwork and settled free-map control rail, with bounded hardware/temperature/position gates; distinct glass Home orb layout, retro telemetry typography and expressive hero tiles.
- Serial Bluetooth media commands with capability-negotiated explicit play/pause and rejection feedback; debounce foreground-delivered steering/media keys, retain OEM/system routing.
- LumaFIN reply/fuel sync diagnostics and redacted connection events; no simulated readings or claim of real-device acceptance.
- Separate Lite and Ultra development APKs in CI from the same codebase; Universal signed production OTA unchanged until field validation. Lite forces Eco motion; Ultra defaults to adaptive hardware-aware performance.

## 4.4.7 (candidate)
- Google Maps uses immutable route chunks with bounded partial-line updates instead of rebuilding the complete remaining route on every progress tick. Preserve original route coordinates, muted history, upcoming halo and free-provider fallback.
- Hold route progress and suppress turn/arrival on large GPS jumps during continuously measured stops; recover from real movement, loss or a genuine measurement gap.
- Add regression coverage for route geometry continuity, chunk boundaries, and stationary acquisition. No extra Google API calls or changes to the signing configuration.

## 4.4.6 (candidate)
- Independent Navigation and Drive widget geometry for each design and orientation; migrate existing shared custom layouts without losing settings. Physical width/height fit and compact fallback protect interactive controls.
- Full-screen editors with draft Save/Cancel, accurate parent-relative drag, directional adjustments and collision feedback. Home priority-row resizing fills available height without unnecessary scrolling; all six shortcuts retain minimum sizes.
- Reduce unused clearance below the floating dock on maps, preserve full-bleed map and attribution space.
- Show Android default Home role and known projection receiver, user-directed settings and optional manual launch. No background screen stealing, privileged app disabling or claims to veto OEM projection.

## 4.4.5 (candidate)
- Bounded authenticated LumaFIN recovery with a fresh fuel snapshot on reconnect; no new sharing without the active session's explicit consent.
- Reconnect the selected OBD scanner with backoff and clear stale readings when ECU data disappears.
- Confirm same-amount nearby manual refuel matches without adding a duplicate; preserve measured litres, odometer and historical cost, flag linked refunds for review.
- Break trip integration across gaps and direct/relayed source changes; preserve map, media, themes and signing.

## 4.4.4 (candidate)
- Validate automatic reroute and recovered journey against a fresh measured position before replacing navigation. Wait briefly for confirmed late route acquisition; retain original geometry and historical estimate if the result is obsolete.
- Improve bonded Phone Link reconnect behavior: distinguish switched-off Bluetooth from removed pairing/permissions, reset backoff after stable sessions, and stop on explicit disconnect.
- Relay a bounded Android MediaSession queue, with current track, exposed total, and guarded remote seek / queue selection. Negotiate support so older LumaOS peers continue to receive basic controls. Reject stale track/queue revisions and report phone-side command rejection.
- Eco mode now disables decorative transitions; Ultra retains the highest safe supported display rate on capable devices.
- Keep LumaFIN Car Link, read-only OBD, Google/free map fallback, signed OTA configuration and theme layouts intact.

## 4.4.3 (candidate)
- Two-way LumaFIN fuel expense and read-only OBD exchange; authenticated selected peer, encrypted fuel snapshot, explicitly linked refuelling entry and expanded standard OBD decoders.

## 4.4.2 (candidate)
- Preserve the last confirmed journey estimate across screen changes and GPS loss; label it as historical rather than live guidance.
- Inspect or save a destination on either map provider without GPS, while continuing to require a reliable fix for live navigation.
- Explain the basemap, routing and search providers separately, including free map fallback.
- Keep canvas edits as a draft until Save, with Cancel, persistent action buttons and runtime fit checks for widget heights and collisions.
- Refresh paired devices after returning from settings, handle permission denial and prevent connecting to an unavailable peer.

## 4.4.1
- Retry GPS acquisition after five seconds, then back off; preserve strict live-fix age and accuracy gates. Discard measurements from disabled or no-longer-permitted GPS providers.
- Collapse nearby identical destination names without merging distinct branches or entrances; make approximate-location and denied Bluetooth access explicit.
- Keep compact map journey and speed overlays outside the map control rail. Show speed inline on very short landscape navigation layouts.
- Retain the app catalogue while refreshing it and show an explicit initial loading state.
- Record the future Lite/head-unit and Ultra/high-end APK architecture; keep the existing package, signed OTA installation and Google/free map fallback unchanged.

## 4.4.0
- Introduce distinct retro instrument, Material expressive and Water Drop Glass Home and Music layouts, including a split artwork console on wide glass displays and a hero-cell expressive grid.
- Keep transport actions on-screen, with real media-clock progress and supported session controls; apply artwork refraction only to capable hardware.
- Give live navigation and engine instruments a theme-specific readout. Preserve the real GPS/OBD state and map provider fallback.
- Simplify Appearance to theme, display mode and ambient colours without OEM selectors. Existing saved colour/layout preferences stay compatible.

## 4.3.1
- Use the full Home display by hiding system bars with swipe-to-reveal and retaining only physical cutout protection and minimal spacing.
- Add reachable Bluetooth, Wi-Fi, GPS and opt-in weather shortcuts with actual connection state and safe system-settings fallback.
- Enlarge media play/pause, previous and next targets and glyphs; keep all three controls on compact displays.
- Retain map providers, media-session validation, configurable tile geometry and legacy compatibility.

## 4.3.0
- Add native Google Maps basemap and automatic free/offline fallback with secure signed-build key configuration and visible provider diagnostics. Existing routing, search and guidance are unchanged.
- Refit the launcher around distinct retro, expressive and translucent Home treatments, bundled OFL fonts, unclipped trip data, full-screen map-backed Drive and an artwork-accented media screen.
- Expose supported local media-session queues and direct launch of installed Metrolist; no bundled unofficial streaming implementation.
- Improve phone-link and engine readout readability. Retain configurable map widgets, Home layout order, signed OTA and legacy renderer.

Las notas detalladas de cada versión están en [`changelogs/`](changelogs) y en [Releases](../../releases).

## 2.9.4 — Lista para tiendas F-Droid
- Instalada desde F-Droid/IzzyOnDroid: se actualiza por la tienda; los avisos de GitHub son opcionales y explicados.

## 2.9.3 — El inicio vuelve a ser lo primero que ves
- «Audio Bluetooth» ya no se abre solo al arrancar.
- Cambio automático a Bluetooth: en prueba y apagado por defecto; ▶ en el inicio pasa el sonido a Bluetooth.
- Revisar qué app abre cada botón (asistente y Accesos y apps).

## 2.9.2 — Actualizaciones confiables y compatibilidad
- Consulta todas las fuentes de actualización y usa la más nueva; muestra el resultado de cada una.
- Audio Bluetooth automático también al venir de la radio.
- Tabla de compatibilidad por versión de Android y marca (Ajustes → Sistema).

## 2.9.1 — Arreglo del audio Bluetooth
- Play después de pausar funciona de nuevo con el audio automático.
- Si el sonido no es Bluetooth cuando el celular empieza a sonar, abre «Audio Bluetooth» un instante y vuelve a donde estabas.

## 2.9.0 — Audio Bluetooth sin abrir la app de fábrica
- La música del celular suena al darle play, sin abrir la app «Audio Bluetooth» (automático en Clinkway/Autochips).
- Otras marcas: opción para abrir la app de música Bluetooth un momento al conectar el celular.
- El botón ▶ del inicio activa el audio Bluetooth. Diagnóstico Bluetooth.

## 2.8.0 — Primera versión pública
- Proyecto abierto en GitHub (GPL-3.0).
- Avisos de actualización desde GitHub, con descarga directa o código QR.
- *Acerca de*: buscar actualizaciones, estrella en GitHub, donar y reportar problemas.

## 2.7
- Ajustes rediseñados con barra lateral y categorías.
- Modo oscuro / claro / automático.
- Clima (°C/°F) y brillo del mapa.

## 2.1 – 2.6 · StradaOS
- Nuevo nombre e ícono, y compatibilidad con Android moderno (permisos e instalación en Android 7+, música en Android 5+).
- Mapa en vivo con varias fuentes compatibles con Android 4.x, y diagnóstico.
- Botones de Android Auto y CarPlay, y elección del método de conexión del celular.
- Protección contra apps de espejo (EasyConnection) que bloquean el USB.

## 2.0
- Versión universal: asistente inicial, foto del vehículo con quitado de fondo y color de acento.

## 1.0 – 1.9 · Picanto Launcher (prototipo)
- Pantalla de inicio, reproductor con carátula, lectura de la pista por Bluetooth (Autochips) y Android Auto, y compatibilidad con Android 4.1.
