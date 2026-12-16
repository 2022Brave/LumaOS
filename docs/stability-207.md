# 2.0.7 stability gate
User recording 2.0.6: stationary blue dot, landscape cutout gutter, GPS loss and settings interactions. No claim that screen recording proves physical panel flicker. Root suspects: repeated display mode changes, system-bar writes, motion tier changes and GPS gated controls.
- System-managed refresh; settings/search/saved motion off. No animation of native map content bounds. Auto immersive migrated off once and remains optional.
- Edge-to-edge window/cutout policy; protect controls using cutout insets. Map page uses horizontal canvas.
- Weather and personal dashboard controls no longer depend on live GPS. Sliders persist on gesture completion.
- Neutral arrow for valid position without reliable course, measured heading arrow in 2D with verified course; no fabricated heading or stale GPS marker. Perspective retains cached mesh, experimental live mesh/readback opt-in on capable devices only.
- Physical verification required on OPPO, Samsung and Android 11 4GB head unit. CI is not proof of flicker elimination or sustained FPS.
