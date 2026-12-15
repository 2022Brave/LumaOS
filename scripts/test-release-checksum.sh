#!/usr/bin/env bash
set -euo pipefail
cd "$(dirname "$0")/.."
tmp=$(mktemp -d)
trap 'rm -rf "$tmp"' EXIT
name=LumaOS-1.0.1.apk
apk="$tmp/$name"
sidecar="$apk.sha256"
printf 'fixture APK bytes' > "$apk"
hash=$(sha256sum "$apk" | cut -d' ' -f1)
verify(){ bash scripts/check-release-checksum.sh "$apk" "$sidecar"; }
reject(){ if verify >/dev/null 2>&1; then echo "Unexpected checksum acceptance" >&2; exit 1; fi; }
printf '%s  %s\n' "$hash" "$name" > "$sidecar"; verify
printf '%s  app/build/outputs/apk/release/%s\n' "$hash" "$name" > "$sidecar"; verify
printf '%s *%s\r\n' "$hash" "$name" > "$sidecar"; verify
printf '%064d  %s\n' 0 "$name" > "$sidecar"; reject
printf '%s  ../../%s\n' "$hash" "$name" > "$sidecar"; reject
printf '%s  LumaOS-9.9.9.apk\n' "$hash" > "$sidecar"; reject
printf '%s  %s\n%s  %s\n' "$hash" "$name" "$hash" "$name" > "$sidecar"; reject
printf '%s  %s\n' "$hash" "$name" > "$sidecar"
printf 'tampered bytes' >> "$apk"; reject
echo "PASS: OTA checksum regression suite"
