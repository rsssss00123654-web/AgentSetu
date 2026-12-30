#!/usr/bin/env bash
# Audit an already-built unsigned candidate before it can reach a signing job.
set -euo pipefail
root="$(cd "$(dirname "$0")/../.." && pwd)"
build="$(realpath "${1:?pass generated build directory}")"
mkdir -p "${2:?pass evidence directory}"
evidence="$(realpath "$2")"
variant="${3:?pass stable or core variant}"
[[ "$variant" == stable || "$variant" == core ]] || exit 2
gradle_home="${GRADLE_USER_HOME:-$HOME/.gradle}"
source_sha="$(git -C "$root" rev-parse --verify HEAD)"
cd "$build"
status=0
local_paths="$(mktemp)"
trap 'rm -f "$local_paths"' EXIT
./gradlew -I "$root/scripts/phase0/dependency_inventory.init.gradle" \
  -Dphase0.output="$evidence/resolved.tsv" :app:phase0DependencyInventory --console=plain || status=1
if [[ -s "$evidence/resolved.tsv" ]]; then
  python3 "$root/scripts/phase4/dependency_sbom.py" "$evidence/resolved.tsv" "$source_sha" \
    > "$evidence/app.cdx.json" || status=1
  python3 "$root/scripts/phase4/release_checks.py" dependencies \
    "$root/docs/audit/evidence/resolved-dependencies.tsv" "$evidence/resolved.tsv" \
    "$root/docs/audit/evidence/pom-license-inventory.json" "$root/docs/audit/evidence/missing-pom-crosscheck.json" \
    | tee "$evidence/dependencies.json" || status=1
  python3 "$root/scripts/phase4/dependency_licenses.py" "$evidence/resolved.tsv" "$gradle_home" \
    > "$evidence/current-pom-licenses.json" || status=1
  python3 - "$evidence/current-pom-licenses.json" <<'PY' || status=1
import json,sys
with open(sys.argv[1]) as f:
    report=json.load(f)
if report.get("releaseCoordinatesWithoutPomLicense") != []:
    raise SystemExit("Release-runtime POM license metadata incomplete")
PY
  python3 "$root/scripts/phase4/dependency_vulnerabilities.py" "$evidence/resolved.tsv" --allow-online-osv-query \
    | tee "$evidence/osv.json" || status=1
else
  status=1
fi
./gradlew -I "$root/scripts/phase0/dependency_inventory.init.gradle" \
  -Dphase0.buildPluginsOutput="$evidence/build-plugins.tsv" phase0BuildPluginInventory --console=plain || status=1
if [[ -s "$evidence/build-plugins.tsv" ]]; then
  diff -u "$root/docs/audit/evidence/reviewed-build-plugins.tsv" "$evidence/build-plugins.tsv" || status=1
  python3 "$root/scripts/phase4/dependency_sbom.py" "$evidence/build-plugins.tsv" "$source_sha" \
    --build-plugins > "$evidence/build-plugins.cdx.json" || status=1
  python3 "$root/scripts/phase4/dependency_licenses.py" "$evidence/build-plugins.tsv" "$gradle_home" \
    --build-plugin-inventory > "$evidence/build-plugin-licenses.json" || status=1
  python3 "$root/scripts/phase4/dependency_vulnerabilities.py" "$evidence/build-plugins.tsv" \
    --build-plugin-inventory --allow-online-osv-query | tee "$evidence/build-plugin-osv.json" || status=1
else
  status=1
fi
# Current candidate hashes are evidence, not independent upstream verification.
./gradlew -I "$root/scripts/phase0/dependency_inventory.init.gradle" \
  -Dphase0.artifactChecksumsOutput="$evidence/artifact-checksums.tsv" -Dphase0.artifactPathsOutput="$local_paths" phase0ArtifactChecksums --console=plain || status=1
[[ -s "$evidence/artifact-checksums.tsv" ]] || status=1
printf '%s\n' "$source_sha" > "$evidence/artifact-checksums-source.txt"
trusted="$root/docs/audit/evidence/trusted-$variant-artifacts.tsv"
checksum_args=()
if [[ -e "$trusted" || -L "$trusted" ]]; then checksum_args+=(--trusted "$trusted"); fi
if [[ "${AGENTSETU_REQUIRE_TRUSTED_CHECKSUMS:-false}" == true ]]; then
  checksum_args+=(--require-trusted)
fi
python3 "$root/scripts/phase4/artifact_checksum_gate.py" "$evidence/artifact-checksums.tsv" "${checksum_args[@]}" \
  | tee "$evidence/artifact-checksum-verification.json" || status=1
shopt -s nullglob
apks=(app/build/outputs/apk/release/*-unsigned.apk)
notice=app/build/generated/aboutLibraries/release/res/raw/aboutlibraries.json
if [[ "${#apks[@]}" -eq 1 && -f "$notice" ]]; then
  cp "$notice" "$evidence/release-aboutlibraries.json"
  python3 "$root/scripts/phase4/apk_performance.py" "${apks[0]}" "$source_sha" \
    --baseline "$root/docs/audit/evidence/$variant-apk-baseline.json" \
    > "$evidence/apk-metrics.json" || status=1
  apk_sha="$(sha256sum "${apks[0]}" | cut -d ' ' -f 1)"
  python3 "$root/scripts/phase4/dependency_reachability.py" "$local_paths" "$evidence/artifact-checksums.tsv" \
    app/build/outputs/mapping/release/mapping.txt app/build/outputs/mapping/release/usage.txt \
    "$source_sha" "$apk_sha" > "$evidence/dependency-reachability.json" || status=1
  python3 "$root/scripts/phase4/apk_notices.py" "${apks[0]}" "$notice" app/src/main/res/raw \
    | tee "$evidence/apk-notices.json" || status=1
else
  echo 'Unsigned APK or generated release notices unavailable' >&2
  status=1
fi
exit "$status"
