#!/usr/bin/env bash
# Parked hardware validation only. This script never drives app actions or uploads data.
set -euo pipefail
action="${1:-}"
pkg="${2:-com.lumaos.launcher}"
case "$pkg" in
    com.lumaos.launcher|com.lumaos.launcher.debug) ;;
    *) echo "Use com.lumaos.launcher or com.lumaos.launcher.debug" >&2; exit 2 ;;
esac
if [[ "$action" != start && "$action" != finish ]]; then
    echo "Usage: $0 start|finish [package] [output-file]" >&2; exit 2
fi
adb get-state >/dev/null
if [[ -z "$(adb shell pidof "$pkg" | tr -d '\r')" ]]; then
    echo "Open LumaOS while parked before collecting the benchmark." >&2; exit 1
fi
if [[ "$action" == start ]]; then
    adb shell dumpsys gfxinfo "$pkg" reset >/dev/null
    echo "HWUI counters reset. Use the selected edition normally; collect after parking."
else
    output="${3:-luma-field-benchmark.txt}"
    if [[ -e "$output" ]]; then echo "Output exists; choose a new filename." >&2; exit 2; fi
    {
        printf 'LumaOS parked field benchmark\nPackage: %s\n' "$pkg"
        printf '\nAndroid SDK / model:\n'
        adb shell getprop ro.build.version.sdk
        adb shell getprop ro.product.model
        printf '\nDisplay size / density:\n'
        adb shell wm size
        adb shell wm density
        printf '\nHWUI frame data (not complete native-map GPU timings):\n'
        adb shell dumpsys gfxinfo "$pkg" framestats
        printf '\nApp memory:\n'
        adb shell dumpsys meminfo "$pkg"
    } > "$output"
    printf 'Report saved locally: %s\n' "$output"
fi
