#!/usr/bin/env bash
# Read-only preflight. Does not install, publish, sign or change any device.
set -euo pipefail
cd "$(dirname "$0")/.."
old=$(realpath "${1:?Path to old signed APK}")
new=$(realpath "${2:?Path to new signed APK}")
sdk=${ANDROID_SDK_ROOT:-${ANDROID_HOME:-}}
[[ -n "$sdk" ]] || { echo "Set ANDROID_SDK_ROOT" >&2; exit 1; }
tools=$(dirname "$(find "$sdk/build-tools" -type f -name apksigner | sort -V | tail -1)")
pin=20c52c0288dc97d7fcadcdee86e37c2b53bf81ea33affd647edabab92f2dbd85
code(){
  local apk=$1 report header
  report=$("$tools/apksigner" verify --verbose --print-certs "$apk")
  printf '%s\n' "$report" | bash scripts/verify-signer.sh "$pin" >/dev/null
  header=$("$tools/aapt" dump badging "$apk" | sed -n '1p')
  [[ "$header" == *"name='com.lumaos.launcher'"* ]] || return 1
  printf '%s\n' "$header" | sed -n "s/.*versionCode='\([0-9][0-9]*\)'.*/\1/p"
}
old_code=$(code "$old")
new_code=$(code "$new")
[[ "$old_code" =~ ^[1-9][0-9]*$ && "$new_code" =~ ^[1-9][0-9]*$ ]]
(( new_code > old_code ))
printf 'PASS: both APKs match pinned signer and package; versionCode %s -> %s\n' "$old_code" "$new_code"
printf 'Preflight only. Perform signed upgrade on a dedicated test device and verify data retention.\n'
