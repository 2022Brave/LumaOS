#!/usr/bin/env bash
# Check packaging without printing the manifest (which may contain restricted keys).
set -euo pipefail
[[ $# == 3 ]]
aapt=$1 edition=$2 apk=$3
[[ "$edition" == lite || "$edition" == ultra ]]
[[ -f "$apk" ]]
badging=$("$aapt" dump badging "$apk")
version=$(sed -n "s/^package: .*versionName='\([^']*\)'.*/\1/p" <<<"$badging")
code=$(sed -n "s/^package: .*versionCode='\([^']*\)'.*/\1/p" <<<"$badging")
[[ "$version" =~ ^[0-9]+\.[0-9]+\.[0-9]+$ && "$code" =~ ^[1-9][0-9]*$ ]]
grep -q "^package: name='com.lumaos.launcher'" <<<"$badging"
[[ "$(basename "$apk")" == "LumaOS-$version-$edition.apk" ]]
"$aapt" dump xmltree "$apk" AndroidManifest.xml | awk -v edition="$edition" '
  /E: meta-data/ { found=0 }
  /A: android:name.*="com.lumaos.launcher.EDITION"/ { found=1; next }
  found && /A: android:value/ {
    if(index($0, "=\"" edition "\"")>0) matched=1
    found=0
  }
  END { exit !matched }
'
echo "Release identity and edition metadata verified: $edition $version (code $code)."
