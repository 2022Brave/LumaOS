#!/usr/bin/env bash
# Run on your own trusted computer or Termux, not in CI or ChatGPT.
set +x
set -euo pipefail
umask 077
REPO=2022Brave/LumaOS
for bin in gh keytool openssl base64; do
  command -v "$bin" >/dev/null || { echo "Missing required command: $bin" >&2; exit 1; }
done
gh auth status --hostname github.com
[[ "$(gh api user --jq .login)" == "2022Brave" ]] || { echo "Sign into 2022Brave first." >&2; exit 1; }
[[ "$(gh repo view "$REPO" --json viewerPermission --jq .viewerPermission)" == ADMIN ]] || { echo "Repository admin access required." >&2; exit 1; }
existing=$(gh secret list --repo "$REPO")
variables=$(gh variable list --repo "$REPO")
if grep -q '^LUMAOS_KEY' <<< "$existing" || grep -q '^LUMAOS_SIGNER_SHA256' <<< "$variables"; then
  echo "Signing configuration already exists or is partial. Refusing to replace it. Restore the original key, never generate a new one." >&2
  exit 1
fi
DIR="$HOME/.lumaos-signing"
if [[ -e "$DIR" ]]; then
  echo "Signing directory already exists: $DIR. Refusing to overwrite." >&2
  exit 1
fi
mkdir -m 700 "$DIR"
openssl rand -hex 32 > "$DIR/password.txt"
export LUMAOS_LOCAL_PASSWORD
LUMAOS_LOCAL_PASSWORD=$(cat "$DIR/password.txt")
keytool -genkeypair -keystore "$DIR/lumaos-release.p12" -storetype PKCS12 -alias lumaos-release \
  -keyalg RSA -keysize 3072 -sigalg SHA256withRSA -validity 36525 \
  -dname "CN=LumaOS Release, O=LumaOS" -storepass:env LUMAOS_LOCAL_PASSWORD -keypass:env LUMAOS_LOCAL_PASSWORD
keytool -exportcert -keystore "$DIR/lumaos-release.p12" -storetype PKCS12 -alias lumaos-release \
  -storepass:env LUMAOS_LOCAL_PASSWORD -file "$DIR/lumaos-release.cer"
PIN=$(openssl dgst -sha256 -r "$DIR/lumaos-release.cer" | awk '{print $1}')
printf '%s\n' "$PIN" > "$DIR/certificate-sha256.txt"
echo "Key generated locally in $DIR. Back up the key and password in secure offline storage now."
read -r -p "Type BACKED-UP to configure GitHub encrypted secrets: " ok
[[ "$ok" == BACKED-UP ]] || { echo "Stopped; key remains on your device. Do not rerun generation."; exit 1; }
base64 < "$DIR/lumaos-release.p12" | tr -d '\n' | gh secret set LUMAOS_KEYSTORE_BASE64 --repo "$REPO"
printf '%s' "$LUMAOS_LOCAL_PASSWORD" | gh secret set LUMAOS_KEYSTORE_PASSWORD --repo "$REPO"
printf '%s' 'lumaos-release' | gh secret set LUMAOS_KEY_ALIAS --repo "$REPO"
printf '%s' "$LUMAOS_LOCAL_PASSWORD" | gh secret set LUMAOS_KEY_PASSWORD --repo "$REPO"
unset LUMAOS_LOCAL_PASSWORD
gh variable set LUMAOS_SIGNER_SHA256 --repo "$REPO" --body "$PIN"
echo "Signing configured. Public certificate SHA-256: $PIN"
echo "Keep the original key and password permanently. Do not upload them as files or send them in chat."
