#!/usr/bin/env bash
# One checkout, no external source clone. Gradle/SDK dependencies are still required.
set -euo pipefail
root="$(cd "$(dirname "$0")/.." && pwd)"
variant="${1:?usage: bash scripts/build_android.sh offline|mobiletest|mobileagent NEW_BUILD_DIR [Gradle args...]}"
dest="${2:?choose a new build directory}"
shift 2
case "$variant" in
  offline) materializer=phase1 ;;
  mobiletest|mobileagent) materializer="$variant" ;;
  *) echo "Unknown variant; release signing remains a separate owner-approved workflow" >&2; exit 2 ;;
esac
dest="$(realpath -m "$dest")"
python3 "$root/scripts/phase1/vendored_baseline.py" prepare "$dest"
bash "$root/scripts/$materializer/materialize.sh" "$dest"
cd "$dest"
if (( $# == 0 )); then set -- testDebugUnitTest lintDebug assembleDebug --console=plain; fi
exec ./gradlew "$@"
