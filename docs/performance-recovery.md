# Rendering stability batch
- Thermal escalation takes effect at the next device snapshot; recovery requires 30 seconds of unchanged cooler readings. Lifecycle interruptions restart the recovery timer.
- Motion-only changes no longer trigger display-mode requests; equivalent supported display modes prefer the current request or active mode.
- UI clock polling stops outside RESUMED.
- Performance settings distinguish requested display refresh, current display refresh and thermal recovery from actual app FPS.
- Existing low-RAM and power-saving caps, motion accessibility settings and signed OTA remain intact.
- Acceptance: test mode changes, overheating/cooling, resume and orientation changes on Android 11 head unit and high-refresh phone. Measure app frame timing and power with device tools. Do not interpret display Hz as rendering FPS. Full-interface refraction and real-time mesh rendering are separate future work.
