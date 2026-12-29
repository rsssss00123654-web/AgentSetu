#!/usr/bin/env bash
# CI only: boot a clean x86_64 emulator; never connect to a user's phone.
set -euo pipefail
api="${1:?API level required}"
candidate="$(realpath "${2:?APK required}")"
previous="${3:-}"
[[ "$api" =~ ^3[0-6]$ ]]
if [[ -n "$previous" ]]; then previous="$(realpath "$previous")"; fi
pkg="${AGENTSETU_INSTALL_PACKAGE:-io.github.rsssss00123654_web.agentsetu.mobileagent}"
case "$pkg" in
  io.github.rsssss00123654_web.agentsetu.mobileagent|io.github.rsssss00123654_web.agentsetu.core) ;;
  *) echo 'Unexpected release package'; exit 2 ;;
esac
component="$pkg/com.phoneuse.coding.AgentSetuActivity"
serial=emulator-5554
sdk="${ANDROID_SDK_ROOT:-${ANDROID_HOME:?Android SDK path is required}}"
adb_bin="$sdk/platform-tools/adb"
emulator_bin="$sdk/emulator/emulator"
adb_ci() { timeout 120 "$adb_bin" -s "$serial" "$@"; }
evidence="${GITHUB_WORKSPACE:-$PWD}/install-evidence-$api"
mkdir -p "$evidence"
exec > >(tee "$evidence/test.log") 2>&1
image="system-images;android-$api;google_apis;x86_64"
sdkmanager --install "emulator" "$image"
# sdkmanager installs into the SDK, but does not add emulator/ to this step's PATH.
for executable in "$adb_bin" "$emulator_bin"; do
  if [[ ! -x "$executable" ]]; then
    echo "::error::Required SDK executable missing: $executable"
    exit 1
  fi
done
# The hosted runner may omit emulator runtime libraries even with -no-audio.
# Install the Ubuntu 24.04 libraries before the QEMU executable is loaded.
sudo apt-get -o Acquire::Retries=3 update
sudo apt-get -o Acquire::Retries=3 install -y --no-install-recommends \
  libpulse0 libasound2t64 libegl1 libegl-mesa0 libgl1 libgl1-mesa-dri libglu1-mesa \
  libx11-xcb1 libxcb-cursor0 libxcb-keysyms1 libxcb-xinerama0 libxcb-xkb1 \
  libxkbcommon-x11-0 libxkbfile1 libnss3 libdbus-1-3 libfontconfig1 \
  libxcomposite1 libxcursor1 libxi6 libxrandr2 libxtst6 libxdamage1 \
  libgbm1 libdrm2 libvulkan1 libpng16-16t64
# QEMU may load bundled shared libraries through its launcher; ldd is diagnostic
# only on failure, not a substitute for executing the SDK's own version check.
if "$emulator_bin" -version; then
  echo "Emulator runtime preflight passed"
else
  code=$?
  echo "::error::Emulator runtime preflight failed (exit $code)"
  ldd "$sdk/emulator/qemu/linux-x86_64/qemu-system-x86_64" > "$evidence/qemu-ldd.log" 2>&1 || true
  cat "$evidence/qemu-ldd.log"
  exit "$code"
fi
if [[ ! -r /dev/kvm || ! -w /dev/kvm ]]; then
  echo "::error::KVM is unavailable or inaccessible"
  exit 1
fi
"$emulator_bin" -accel-check
echo no | avdmanager create avd --force --name agentsetu-ci --package "$image"
"$adb_bin" start-server
"$emulator_bin" -avd agentsetu-ci -port 5554 -no-window -no-audio -no-boot-anim -no-snapshot -wipe-data -gpu swiftshader_indirect >"$evidence/emulator.log" 2>&1 &
emulator_pid=$!
cleanup() {
  local status=$?
  trap - EXIT
  # Collect bounded diagnostics; never wait for a device that failed to boot.
  if [[ "$status" != 0 ]]; then
    echo "::error::Android $api installation gate failed (exit $status)"
    tail -n 80 "$evidence/emulator.log" || true
  fi
  timeout 5 "$adb_bin" devices -l > "$evidence/devices.log" 2>&1 || true
  if [[ "$(timeout 5 "$adb_bin" -s "$serial" get-state 2>/dev/null || true)" == device ]]; then
    timeout 15 "$adb_bin" -s "$serial" logcat -d -b crash > "$evidence/crash.log" 2>&1 || true
    timeout 15 "$adb_bin" -s "$serial" logcat -d -t 1500 -s PackageManager PackageInstaller AndroidRuntime ActivityTaskManager > "$evidence/android.log" 2>&1 || true
    timeout 5 "$adb_bin" -s "$serial" emu kill >/dev/null 2>&1 || true
  fi
  kill "$emulator_pid" 2>/dev/null || true
  exit "$status"
}
trap cleanup EXIT
# Poll without wait-for-device, so an emulator process that exits is detected immediately.
deadline=$((SECONDS + 600))
booted=false
while (( SECONDS < deadline )); do
  if ! kill -0 "$emulator_pid" 2>/dev/null; then
    echo "::error::Emulator process exited before Android finished booting"
    exit 1
  fi
  if [[ "$(timeout 5 "$adb_bin" -s "$serial" shell getprop sys.boot_completed 2>/dev/null | tr -d '\r' || true)" == 1 ]]; then
    booted=true
    break
  fi
  sleep 5
done
if [[ "$booted" != true ]]; then
  echo "::error::Emulator boot timed out after 600 seconds"
  exit 1
fi
[[ "$(adb_ci shell getprop ro.build.version.sdk | tr -d '\r')" == "$api" ]]
echo "Android $api emulator boot complete"
adb_ci shell input keyevent 82
# No accounts, provider credentials, accessibility or external tasks are configured.
adb_ci shell svc wifi disable
adb_ci shell svc data disable
adb_ci shell settings put global window_animation_scale 0
adb_ci shell settings put global transition_animation_scale 0
adb_ci shell settings put global animator_duration_scale 0
adb_ci shell wm size 1080x2160
adb_ci shell wm density 360
install_apk() {
  local apk="$1"; shift
  local output
  if ! output="$(adb_ci install "$@" "$apk" 2>&1)"; then
    printf '%s\n' "$output"
    return 1
  fi
  printf '%s\n' "$output"
  grep -Fxq Success <<< "$(tr -d '\r' <<< "$output")"
}
launch_apk() {
  adb_ci shell am force-stop "$pkg"
  adb_ci logcat -b crash -c
  local output
  output="$(adb_ci shell am start -W -n "$component")"
  printf '%s\n' "$output"
  grep -Eq '^Status: ok[[:space:]]*$' <<< "$output"
  # A successful am start alone is insufficient: check process and foreground activity.
  for i in {1..5}; do
    sleep 3
    adb_ci shell pidof "$pkg"
    adb_ci shell dumpsys activity activities | grep -E 'mResumedActivity|topResumedActivity' > "$evidence/resumed.txt"
    grep -Fq "$pkg/" "$evidence/resumed.txt"
    adb_ci logcat -d -b crash > "$evidence/launch-crash-buffer.txt"
    if grep -F "Process: $pkg," "$evidence/launch-crash-buffer.txt" > "$evidence/app-crash.txt"; then
      cat "$evidence/app-crash.txt"
      return 1
    fi
  done
}
echo "API $api: clean installation"
install_apk "$candidate"
launch_apk
if [[ -n "$previous" ]]; then
  echo "API $api: upgrade from previous signed release"
  adb_ci uninstall "$pkg"
  install_apk "$previous"
  launch_apk
  adb_ci shell am force-stop "$pkg"
  before="$(adb_ci shell dumpsys package "$pkg" | sed -n 's/^[[:space:]]*firstInstallTime=//p' | sed -n '1p')"
  test -n "$before"
  install_apk "$candidate" -r
  after="$(adb_ci shell dumpsys package "$pkg" | sed -n 's/^[[:space:]]*firstInstallTime=//p' | sed -n '1p')"
  test "$before" = "$after"
  launch_apk
else
  echo "API $api: same-version reinstall (no previous release supplied)"
  install_apk "$candidate" -r
  launch_apk
fi
script_dir="$(cd "$(dirname "$0")" && pwd)"
dump_ui() {
  adb_ci shell uiautomator dump /sdcard/agentsetu-ci-ui.xml >/dev/null
  adb_ci exec-out cat /sdcard/agentsetu-ci-ui.xml > "$1"
}
dump_ui "$evidence/home-ui.xml"
read -r x y <<< "$(python3 "$script_dir/check_execution_ui.py" navigate "$pkg" "$evidence/home-ui.xml")"
adb_ci shell input tap "$x" "$y"
dump_ui "$evidence/execution-ui.xml"
python3 "$script_dir/check_execution_ui.py" verify "$pkg" "$evidence/execution-ui.xml"
echo "API $api: install and launch PASS"
