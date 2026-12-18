# LumaOS 2.2.1 — Music

Immersive is the default. Luma Glass adds a translucent control panel over a real album backdrop and adapts to landscape, portrait and cockpit dimensions. It uses the same session-scoped previous, play/pause, next and seeking controls. Old style preference IDs migrate to Immersive, including saved personal configurations when loaded. Cockpit presets preserve the user's music selection.

The Android 11 and constrained-device path uses static gradients and no runtime shader or continuous visual loop. On compatible hardware, the artwork-only lens is bounded by the existing optical allocation limit and motion budget. The premium dedicated player interpolates progress while playing; ordinary and compact playback continue using the lightweight clock. The seek track skips curve subdivisions when elastic displacement is zero.

Release checks: confirm all previous music styles have disappeared, old saved choices load Immersive, Luma Glass persists across relaunch, commands work with multiple media apps, landscape controls are visible and readable, and rotation/fullscreen do not interrupt playback. Confirm frame pacing and heat during a longer drive on Android 11 and premium phones. True optical effects sample artwork only; there is no map framebuffer capture.
Album textures remain capped at 512 pixels for Android 11/low-RAM devices and can reach 1024–1280 pixels on eligible modern hardware. Larger source art is not fabricated or upscaled.
