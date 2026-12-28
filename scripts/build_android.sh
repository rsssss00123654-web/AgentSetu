#!/usr/bin/env bash
# One checkout, no external source clone. Gradle/SDK dependencies are still required.
set -euo pipefail
root="$(cd "$(dirname "$0")/.." && pwd)"
if (( $# < 2 )); then
  cat >&2 <<'USAGE'
Usage:
  bash scripts/build_android.sh offline|mobiletest|mobileagent NEW_BUILD_DIR [Gradle args...]
  bash scripts/build_android.sh unsigned-stable|unsigned-core NEW_BUILD_DIR VERSION_CODE VERSION_NAME
USAGE
  exit 2
fi
variant="$1"
dest="$2"
shift 2
materialize_args=()
case "$variant" in
  offline) materializer=phase1/materialize.sh ;;
  mobiletest|mobileagent) materializer="$variant/materialize.sh" ;;
  unsigned-stable|unsigned-core)
    if (( $# != 2 )); then
      echo "Unsigned release builds require VERSION_CODE and VERSION_NAME (example: 10009 1.0.9)" >&2
      exit 2
    fi
    materialize_args=("$@")
    materializer=release/materialize.sh
    if [[ "$variant" == unsigned-core ]]; then materializer=release/materialize_core.sh; fi
    set -- lintRelease assembleRelease --console=plain
    ;;
  *) echo "Unknown build variant: $variant" >&2; exit 2 ;;
esac
dest="$(realpath -m "$dest")"
python3 "$root/scripts/phase1/vendored_baseline.py" prepare "$dest"
bash "$root/scripts/$materializer" "$dest" "${materialize_args[@]}"
cd "$dest"
if (( $# == 0 )); then set -- testDebugUnitTest lintDebug assembleDebug --console=plain; fi
exec ./gradlew "$@"
