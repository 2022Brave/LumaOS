#!/usr/bin/env bash
# Input is one JSON object per line from GitHub Releases. No secret access.
set -euo pipefail
mode=$1
version=$2
code=$3
[[ "$mode" == auto || "$mode" == publish ]]
[[ "$version" =~ ^(0|[1-9][0-9]*)\.(0|[1-9][0-9]*)\.(0|[1-9][0-9]*)$ ]]
[[ "$code" =~ ^[1-9][0-9]*$ && "${#code}" -le 9 ]]
releases=$(jq -cs '.' )
matches=$(jq --arg tag "v$version" '[.[]|select(.tag_name==$tag)]' <<<"$releases")
count=$(jq 'length' <<<"$matches")
if [[ "$count" != 0 ]]; then
  if [[ "$mode" == auto && "$count" == 1 ]] && jq -e --arg code "$code" --arg apk "LumaOS-$version.apk" '
    .[0] | .draft==false and .prerelease==false and
    ((.body // "") | split("\n") | index("LumaOS versionCode: "+$code) != null) and
    any(.assets[]?; .name==$apk and .size>0) and any(.assets[]?; .name==($apk+".sha256") and .size>0)
  ' <<<"$matches" >/dev/null; then
    echo skip
    exit 0
  fi
  echo "Existing release or draft: refusing to overwrite" >&2
  exit 1
fi
# Require strictly increasing versionCode for every published stable LumaOS release.
while IFS= read -r line; do
  [[ -z "$line" ]] && continue
  tag=$(jq -r '.tag_name' <<<"$line")
  [[ "$tag" =~ ^v[0-9]+\.[0-9]+\.[0-9]+$ ]] || { echo "Unexpected stable release tag" >&2; exit 1; }
  previous=$(jq -r '(.body // "") | split("\n") | .[] | select(test("^LumaOS versionCode: [1-9][0-9]*$")) | sub("^LumaOS versionCode: ";"")' <<<"$line")
  [[ "$previous" =~ ^[1-9][0-9]*$ && "${#previous}" -le 9 ]] || { echo "Missing or ambiguous previous versionCode" >&2; exit 1; }
  [[ "$code" -gt "$previous" ]] || { echo "versionCode must increase" >&2; exit 1; }
  [[ "$(printf '%s\n' "${tag#v}" "$version" | sort -V | tail -1)" == "$version" ]] || { echo "versionName must increase" >&2; exit 1; }
done < <(jq -c '.[]|select(.draft==false and .prerelease==false)' <<<"$releases")
echo publish
