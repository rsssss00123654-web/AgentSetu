#!/usr/bin/env bash
# Owner-run verification only. No secret handling, signing or publishing.
set -euo pipefail
[[ $# == 3 ]] || {
  echo "Usage: $0 SIGNED_APK EXPECTED_CERT_SHA256 SOURCE_COMMIT" >&2
  exit 2
}
apk="$1"
expected="${2,,}"
sha="$3"
[[ -f "$apk" && ! -L "$apk" && "$expected" =~ ^[0-9a-f]{64}$ && "$sha" =~ ^[0-9a-f]{40}$ ]]
pkg=io.github.rsssss00123654_web.agentsetu
aapt dump badging "$apk" | grep -F "package: name='$pkg'" >/dev/null
result="$(apksigner verify --verbose --print-certs "$apk")"
# Verify exactly one signer, and compare the certificate fingerprint supplied out-of-band.
mapfile -t certs < <(printf '%s\n' "$result" | sed -n 's/^Signer #[0-9]* certificate SHA-256 digest: //p')
[[ "${#certs[@]}" -eq 1 && "${certs[0],,}" == "$expected" ]]
printf 'Signature and expected certificate match.\nSource commit (owner supplied): %s\n' "$sha"
sha256sum "$apk"
echo "Not release authorization or source-provenance proof. Device acceptance and review still required."
