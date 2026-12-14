# LumaOS release signing and OTA

This fork uses its own persistent Android signing certificate. No upstream key, shared app key or CI-generated disposable key is used.

## One-time setup (owner, on a trusted device)
Install GitHub CLI, JDK 17 and OpenSSL. On Termux, install their available packages (typically gh, openjdk-17 and openssl). Run gh auth login --hostname github.com and authenticate as 2022Brave. Review scripts/setup-signing.sh, then run it with bash on your device. It creates a new key only if no existing signing configuration or local signing directory exists. It will prompt you to back up the key and password before uploading encrypted Actions secrets through GitHub CLI. No secret is printed or committed.
The private directory is ~/.lumaos-signing. Back it up securely offline, including lumaos-release.p12 and password.txt; the certificate and its SHA-256 fingerprint are public. Losing the signing key prevents normal OTA updates. If setup stops partway through, use the existing key to complete missing secrets; do not generate a replacement. Never send secrets to chat, issues, public files or Actions logs.

Required repository secrets: LUMAOS_KEYSTORE_BASE64, LUMAOS_KEYSTORE_PASSWORD, LUMAOS_KEY_ALIAS, LUMAOS_KEY_PASSWORD. Required repository variable: LUMAOS_SIGNER_SHA256 (public digest of DER certificate).

## Manual release trigger
Once the PR is merged into main, open Actions > LumaOS Android build and signed OTA > Run workflow, select main. Leave publish unchecked to verify the signed APK and inspect its certificate/package/version without releasing. Then run again with publish checked to publish the matching APK and SHA-256 checksum. No push or pull request can publish. No tag or release is overwritten. The code and package are verified before publication. Each future release must increment versionName and versionCode; keep the same key and pinned certificate.

Install the first published signed APK once, while parked. Later use Appearance > Check for LumaOS updates. Android requires user confirmation. Test the first subsequent update without uninstalling before claiming OTA is proven. The debug artifact has a different package and is not the OTA channel.

Inherited StradaOS workflows have been moved to docs/upstream-workflows/ unchanged, for reference only. They include original release, Play, website, licensing, and old emulator scripts with incompatible assumptions. Port useful regression tests separately for API 30+ and com.lumaos.launcher; only the LumaOS workflow is active after merging.
