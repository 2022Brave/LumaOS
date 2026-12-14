#!/usr/bin/env bash
set -euo pipefail
pin=$(printf '%064d' 1)
other=$(printf '%064d' 2)
check() { printf '%s\n' "$1" | bash scripts/verify-signer.sh "$pin" >/dev/null; }
reject() { if check "$1" 2>/dev/null; then echo "Unexpected verifier acceptance" >&2; exit 1; fi; }
check "$(printf 'Number of signers: 1\nSigner #1 certificate SHA-256 digest: %s' "$pin")"
check "$(printf 'Number of signers: 1\nV2 Signer: certificate SHA-256 digest: %s' "$pin")"
check "$(printf 'Number of signers: 1\nV2 Signer: certificate SHA-256 digest: %s\nV3 Signer: certificate SHA-256 digest: %s' "$pin" "$pin")"
reject "$(printf 'Number of signers: 1\nV2 Signer: certificate SHA-256 digest: %s' "$other")"
reject "$(printf 'Number of signers: 1\nV2 Signer: certificate SHA-256 digest: %s\nV3 Signer: certificate SHA-256 digest: %s' "$pin" "$other")"
reject "$(printf 'Number of signers: 2\nSigner #1 certificate SHA-256 digest: %s' "$pin")"
reject "$(printf 'Number of signers: 1\nV2 Signer: public key SHA-256 digest: %s' "$pin")"
echo "Certificate verifier compatibility tests passed"
