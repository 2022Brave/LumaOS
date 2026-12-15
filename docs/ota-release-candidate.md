# LumaOS 2.0 OTA release candidate

The candidate contains all accepted development commits through build 60. Stable 1.0.1 uses GitHub releases/latest and exact LumaOS-version.apk assets; 2.0.0 retains com.lumaos.launcher, versionCode 3, and the persistent pinned certificate. The production HOME alias retains the old component name. Android may still require reselecting HOME and notification access.

Release gate: JVM CI, emulator instrumentation on Android 11 and 15, previous stable APK checksum and signer/package/version compatibility, existing signed publication gate. Emulator tests are not physical vehicle tests. No feature branch accesses signing secrets. Do not install debug APK as production.

Before release, review outstanding device-specific limitations, the original stable-release acceptance requirements and demo routing provider usage. The user intends to test through OTA, so a first-device rollout must be clearly identified as a validation release, not a road-tested stable product. Preserve the existing signer, do not overwrite release tags, and never bypass Android installation confirmation.
