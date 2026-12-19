#!/usr/bin/env bash
# Owner-operated disposable device smoke test; never invoked by CI.
set -euo pipefail
[[ $# == 3 && "$1" == "--owner-authorized-disposable-device" ]] || {
  echo "Usage: $0 --owner-authorized-disposable-device SERIAL DEBUG_APK" >&2; exit 2;
}
serial="$2"
apk="$3"
pkg=io.github.rsssss00123654_web.agentsetu
[[ -f "$apk" && ! -L "$apk" ]]
adb_cmd=(adb -s "$serial")
"${adb_cmd[@]}" get-state | grep -qx device
# Refuse to overwrite an existing app or delete its data.
existing="$("${adb_cmd[@]}" shell pm list packages "$pkg" | tr -d '\r')"
if [[ -n "$existing" ]]; then
  echo "Existing installation detected; use a fresh test device" >&2; exit 1
fi
# Inspect package and minimum Android level before install. aapt must be from Android SDK.
aapt dump badging "$apk" | grep -F "package: name='$pkg'" >/dev/null
sdk="$("${adb_cmd[@]}" shell getprop ro.build.version.sdk | tr -d '\r')"
[[ "$sdk" =~ ^[0-9]+$ && "$sdk" -ge 30 ]]
"${adb_cmd[@]}" install "$apk"
"${adb_cmd[@]}" shell am start -W -n "$pkg/com.phoneuse.coding.AgentSetuActivity"
# No automatic UI input, screenshots or data extraction.
echo "Installed and launched offline preview; manual acceptance remains required."
