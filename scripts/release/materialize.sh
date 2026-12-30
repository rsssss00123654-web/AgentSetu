#!/usr/bin/env bash
# Build a single permanent application identity, independently of preview IDs.
set -euo pipefail
root="$(cd "$(dirname "$0")/../.." && pwd)"
baseline="$(realpath "${1:?pass pinned checkout}")"
version_code="${2:?pass monotonically increasing version code}"
version_name="${3:?pass version name}"
bash "$root/scripts/mobileagent/materialize.sh" "$baseline"
python3 "$root/scripts/release/set_release_identity.py" "$baseline" stable "$version_code" "$version_name"
