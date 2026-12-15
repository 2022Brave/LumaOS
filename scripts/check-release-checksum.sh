#!/usr/bin/env bash
# Verify the downloaded APK bytes against a single checksum record.
# Historical 1.x releases used the Gradle output path; current releases use basename.
set -euo pipefail
apk=${1:?APK path required}
sidecar=${2:?Checksum path required}
name=$(basename -- "$apk")
[[ "$name" =~ ^LumaOS-[0-9]+\.[0-9]+\.[0-9]+\.apk$ ]] || { echo "Invalid APK filename" >&2; exit 1; }
[[ -s "$apk" && -s "$sidecar" ]] || { echo "Missing APK or checksum" >&2; exit 1; }
[[ $(wc -c < "$sidecar") -le 512 ]] || { echo "Oversized checksum file" >&2; exit 1; }
# Never use a path supplied in the sidecar for filesystem access.
expected=$(awk -v name="$name" '
  { sub(/\r$/, "") }
  NF {
    count++
    file=$2
    sub(/^\*/, "", file)
    if (NF != 2 || length($1) != 64 || $1 !~ /^[0-9a-fA-F]+$/ ||
        (file != name && file != "app/build/outputs/apk/release/" name)) bad=1
    hash=tolower($1)
  }
  END { if (count != 1 || bad) exit 1; print hash }
' "$sidecar") || { echo "Invalid checksum record for $name" >&2; exit 1; }
actual=$(sha256sum -- "$apk" | cut -d' ' -f1)
[[ "$actual" == "$expected" ]] || { echo "APK SHA-256 mismatch for $name" >&2; exit 1; }
printf 'PASS: SHA-256 verified for %s\n' "$name"
