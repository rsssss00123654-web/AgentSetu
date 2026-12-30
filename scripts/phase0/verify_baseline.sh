#!/usr/bin/env bash
set -euo pipefail
pin=de9fb5dd645c2c9c1ef338f6e4e2f95019bb44ad
scripts="$(cd "$(dirname "$0")" && pwd)"
baseline="$(realpath "${1:?baseline checkout required}")"
out="$(realpath -m "${2:?evidence directory required}")"
build_tasks=(testDebugUnitTest lintDebug lintRelease)
case "${3:-checks-only}" in
  checks-only) ;;
  signed-debug) build_tasks+=(assembleDebug) ;;
  *) echo 'Expected checks-only or signed-debug' >&2; exit 2 ;;
esac
mkdir -p "$out"
cd "$baseline"
test "$(git rev-parse HEAD)" = "$pin"
test -z "$(git status --porcelain)"
# Keep release credentials out of the pristine upstream audit.
unset RELEASE_STORE_FILE RELEASE_STORE_PASSWORD RELEASE_KEY_ALIAS RELEASE_KEY_PASSWORD
test ! -e "${HOME}/.openphoneuse/keystore.properties" || { echo 'Use an isolated home without upstream signing configuration.'; exit 2; }
{
  git show -s --format='%H %aI %s'
  java -version
  sha256sum gradle/wrapper/gradle-wrapper.jar
} > "$out/environment.txt" 2>&1

# Preserve all available evidence even when one stage fails.
set +e
./gradlew "${build_tasks[@]}" --console=plain 2>&1 | tee "$out/build.log"
build_rc=${PIPESTATUS[0]}
./gradlew -I "$scripts/dependency_inventory.init.gradle" -Dphase0.output="$out/resolved-dependencies.tsv" :app:phase0DependencyInventory --console=plain 2>&1 | tee "$out/dependency-resolution.log"
deps_rc=${PIPESTATUS[0]}
set -e
printf 'build_exit=%s\ndependency_exit=%s\n' "$build_rc" "$deps_rc" > "$out/status.txt"
if [ -d app/build/test-results/testDebugUnitTest ]; then
  cp -r app/build/test-results/testDebugUnitTest "$out/junit"
fi
for f in app/build/reports/lint-results-*.xml app/build/reports/lint-results-*.html; do
  [ ! -f "$f" ] || cp "$f" "$out/"
done
if [ -d app/build/outputs/apk/debug ]; then
  find app/build/outputs/apk/debug -type f -name '*.apk' -exec sha256sum {} \; > "$out/apk-checksums.txt"
fi
# Collect merged manifest and generated license notices (when present).
if [ -d app/build ]; then
  find app/build -type f \( -name 'aboutlibraries.json' -o -path '*/merged_manifest/*/AndroidManifest.xml' -o -path '*/merged_manifests/*/AndroidManifest.xml' \) -print | while IFS= read -r f; do
    dest="$out/generated/$f"
    mkdir -p "$(dirname "$dest")"
    cp "$f" "$dest"
  done
fi
python3 "$scripts/summarize_evidence.py" "$out" "${GRADLE_USER_HOME:-$HOME/.gradle}"
git diff --exit-code
test -z "$(git status --porcelain)"
if [ "$build_rc" -ne 0 ] || [ "$deps_rc" -ne 0 ]; then exit 1; fi
