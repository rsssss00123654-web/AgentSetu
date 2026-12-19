#!/usr/bin/env bash
# CI only: boot a clean x86_64 emulator; never connect to a user's phone.
set -euo pipefail
api="${1:?API level required}"
candidate="$(realpath "${2:?APK required}")"
previous="${3:-}"
[[ "$api" =~ ^(34|35|36)$ ]]
if [[ -n "$previous" ]]; then previous="$(realpath "$previous")"; fi
pkg=io.github.rsssss00123654_web.agentsetu.mobileagent
component="$pkg/com.phoneuse.coding.AgentSetuActivity"
serial=emulator-5554
adb_ci() { timeout 120 adb -s "$serial" "$@"; }
evidence="${GITHUB_WORKSPACE:-$PWD}/install-evidence-$api"
mkdir -p "$evidence"
exec > >(tee "$evidence/test.log") 2>&1
image="system-images;android-$api;google_apis;x86_64"
sdkmanager --install "emulator" "$image"
# GitHub hosted Linux runners support KVM; fail closed if acceleration unavailable.
test -r /dev/kvm && test -w /dev/kvm
echo no | avdmanager create avd --force --name agentsetu-ci --package "$image"
emulator -avd agentsetu-ci -port 5554 -no-window -no-audio -no-boot-anim -no-snapshot -wipe-data -gpu swiftshader_indirect >"$evidence/emulator.log" 2>&1 &
emulator_pid=$!
cleanup() {
  local status=$?
  trap - EXIT
  adb_ci logcat -d -b crash > "$evidence/crash.log" 2>&1 || true
  adb_ci logcat -d -t 1500 -s PackageManager PackageInstaller AndroidRuntime ActivityTaskManager > "$evidence/android.log" 2>&1 || true
  adb_ci emu kill >/dev/null 2>&1 || true
  kill "$emulator_pid" 2>/dev/null || true
  exit "$status"
}
trap cleanup EXIT
timeout 300 adb -s "$serial" wait-for-device
for ((i=0;i<120;i++)); do
  if [[ "$(timeout 5 adb -s "$serial" shell getprop sys.boot_completed 2>/dev/null | tr -d '\r' || true)" == 1 ]]; then break; fi
  kill -0 "$emulator_pid"
  sleep 5
done
[[ "$(adb_ci shell getprop sys.boot_completed | tr -d '\r')" == 1 ]]
[[ "$(adb_ci shell getprop ro.build.version.sdk | tr -d '\r')" == "$api" ]]
adb_ci shell input keyevent 82
# No accounts, provider credentials, accessibility or external tasks are configured.
adb_ci shell svc wifi disable
adb_ci shell svc data disable
adb_ci shell settings put global window_animation_scale 0
adb_ci shell settings put global transition_animation_scale 0
adb_ci shell settings put global animator_duration_scale 0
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
echo "API $api: install and launch PASS"
