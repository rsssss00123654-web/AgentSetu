#!/usr/bin/env bash
# Resolve the reviewed build plugins before the test/lint/build gate.
# Retry only the previously observed exact Compose plugin resolution failure.
set -euo pipefail
root="$(cd "$(dirname "$0")/../.." && pwd)"
log="$(mktemp)"
inventory="$(mktemp)"
trap 'rm -f "$log" "$inventory"' EXIT
for attempt in 1 2 3 4; do
    args=(--dependency-verification strict -I "$root/scripts/phase0/dependency_inventory.init.gradle" "-Dphase0.buildPluginsOutput=$inventory" phase0BuildPluginInventory --console=plain)
    if (( attempt > 1 )); then args+=(--refresh-dependencies --no-daemon --info); fi
    echo "Gradle plugin preflight attempt ${attempt}/4"
    set +e
    ./gradlew "${args[@]}" 2>&1 | tee "$log"
    statuses=("${PIPESTATUS[@]}")
    set -e
    if (( statuses[1] != 0 )); then exit "${statuses[1]}"; fi
    code="${statuses[0]}"
    if (( code == 0 )); then
        if ! diff -u "$root/docs/audit/evidence/reviewed-build-plugins.tsv" "$inventory"; then
            echo "Resolved build-plugin coordinates differ from the reviewed baseline." >&2
            exit 1
        fi
        exit 0
    fi
    if (( attempt == 4 )) || ! grep -Fq "Plugin [id: 'org.jetbrains.kotlin.plugin.compose', version: '2.5.0'" "$log" ||
        { ! grep -Fq "could not resolve plugin artifact 'org.jetbrains.kotlin.plugin.compose:org.jetbrains.kotlin.plugin.compose.gradle.plugin:2.5.0'" "$log" &&
          ! grep -Fq "could not resolve plugin artifact 'org.jetbrains.kotlin:compose-compiler-gradle-plugin:2.5.0'" "$log"; }; then
        exit "$code"
    fi
    echo "Pinned Compose plugin artifact could not be resolved; retrying without changing the dependency pin."
    sleep "$((15 * attempt))"
done
exit 1
