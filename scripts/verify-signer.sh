#!/usr/bin/env bash
# Accept legacy and scheme-specific apksigner certificate output.
# Caller must first run apksigner verify successfully.
set -euo pipefail
export LC_ALL=C
pin=${1:?Expected certificate SHA-256 required}
[[ "$pin" =~ ^[a-f0-9]{64}$ ]] || exit 1
report=$(cat)
counts=$(printf '%s\n' "$report" | sed -nE 's/^Number of signers:[[:space:]]*([0-9]+)[[:space:]]*$/\1/p')
[[ "$counts" == 1 ]] || { echo "Expected exactly one APK signer" >&2; exit 1; }
digests=$(printf '%s\n' "$report" | sed -nE 's/^(Signer #1|V[0-9]+ Signer( #[0-9]+)?):?[[:space:]]+certificate SHA-256 digest:[[:space:]]*([[:xdigit:]]{64})[[:space:]]*$/\3/p' | tr '[:upper:]' '[:lower:]' | sort -u)
[[ "$digests" == "$pin" ]] || { echo "APK signer digest missing, conflicting or not pinned" >&2; exit 1; }
printf '%s\n' "$digests"
