# LumaOS — initial development branch

LumaOS is an independent GPL-3.0 fork of [StradaOS](https://github.com/lordnordic-debug/StradaOS), based on v2.51.0-era source. Upstream authors retain credit; this is not an official StradaOS or vehicle manufacturer release.

## First batch
- Independent application ID and version; Android 11+ baseline. Retain upstream Java namespace for compatibility.
- Manufacturer onboarding and nine original palette presets plus Škoda Signature; manual override.
- Original non-premium dashboard uses a full-height landscape map, music and journey metrics. No vehicle photo in the default dashboard. Portrait layout retains a compact journey strip.
- Refresh-rate policy requests the highest compatible mode at the current resolution, with conservative memory/power/thermal caps and manual profiles. Not a GPU benchmark or guarantee of FPS.
- OTA uses only LumaOS GitHub HTTPS release API and matching APK name, rejects missing signatures, wrong package and non-increasing version code.
- Existing native map and media implementation retained. External navigation capture, advanced glass effects, automotive integration, inherited paid-theme/branding cleanup and hardware testing remain pending.

## Signing and OTA
Set repository Actions secrets `LUMAOS_KEYSTORE_BASE64`, `LUMAOS_KEYSTORE_PASSWORD`, `LUMAOS_KEY_ALIAS`, `LUMAOS_KEY_PASSWORD` using a dedicated persistent signing key. Never commit the keystore or passwords. Keep a secure offline backup. Release workflow must build and verify signing before publishing a GitHub release named v1.0.0 with asset LumaOS-1.0.0.apk. Each next release must increment versionCode and versionName. Install the first signed release once; later updates use Appearance > Check for LumaOS updates (and inherited automatic check). Android requires user approval for installation. Debug builds are not OTA-compatible.

Verify factory HOME recovery and reverse camera while parked before setting the launcher as default. No physical device results yet.

## Upstream
See LICENSE and original README history for attribution and original documentation. Upstream trial and store services are not LumaOS services; no paid theme gates have been bypassed. Do not publish until CI and signing pass.
