#!/usr/bin/env bash
# Build the separate permanent Core identity; no Accessibility or Termux command service.
set -euo pipefail
root="$(cd "$(dirname "$0")/../.." && pwd)"
baseline="$(realpath "${1:?pass pinned checkout}")"
version_code="${2:?pass monotonically increasing version code}"
version_name="${3:?pass version name}"
bash "$root/scripts/mobiletest/materialize.sh" "$baseline"
python3 "$root/scripts/release/set_release_identity.py" "$baseline" core "$version_code" "$version_name"
