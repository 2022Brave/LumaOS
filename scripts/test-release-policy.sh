#!/usr/bin/env bash
set -euo pipefail
release='{"tag_name":"v1.0.0","draft":false,"prerelease":false,"body":"LumaOS versionCode: 1\n","assets":[{"name":"LumaOS-1.0.0.apk","size":1},{"name":"LumaOS-1.0.0.apk.sha256","size":1}]}'
check() { local expected=$1; shift; [[ "$(printf '%s\n' "$release" | bash scripts/release-policy.sh "$@")" == "$expected" ]]; }
reject() { if printf '%s\n' "$release" | bash scripts/release-policy.sh "$@" 2>/dev/null; then echo "Unexpected publish" >&2; exit 1; fi; }
check skip auto 1.0.0 1
check publish auto 1.0.1 2
check publish publish 1.0.1 2
reject publish 1.0.0 1
reject auto 1.0.0 2
reject auto 1.0.1 1
reject auto 0.9.9 2
release=$(jq -c '.draft=true' <<<"$release")
reject auto 1.0.0 1
release=$(jq -c '.draft=false | .assets=[]' <<<"$release")
reject auto 1.0.0 1
[[ "$(bash scripts/release-policy.sh auto 1.0.0 1 </dev/null)" == publish ]]
echo "Automatic release policy tests passed"
