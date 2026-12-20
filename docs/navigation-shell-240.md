# LumaOS 2.4.0 navigation-first shell

- Keeps a compact guidance capsule above Music, Apps, Saved, Control and Settings without resizing their content.
- Opens the full Map with one tap.
- Shows native manoeuvre distance, remaining distance/time and estimated arrival only while the route match is reliable.
- Suppresses ETA and distance during stale GPS, off-route and ambiguous parallel-branch states.
- External navigation displays only provider notification instructions; it never fabricates route geometry or ETA.
- Uses one lightweight Compose overlay and no additional map renderer, live blur or paid dependency.

The capsule is adaptive: it fits the 1280×800 head-unit canvas, keeps 48 dp-class controls, and adds a separate arrival column when a wider tablet viewport is available.
