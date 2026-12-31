#!/usr/bin/env bash
# Opens each entry screen of a built APK on the connected emulator and fails on a crash.
set -euo pipefail
app=com.l4rxi.monoglass
adb install -r "$1"
adb logcat -c
for screen in StudioHomeActivity StudioSettingsActivity WidgetEditorActivity; do
  adb shell am start -W -n "$app/.$screen"
  sleep 8
  if [[ -z "$(adb shell pidof "$app" || true)" ]]; then
    echo "$screen closed unexpectedly" >&2
    adb logcat -d -b crash,main '*:E' | tail -80
    exit 1
  fi
done
if adb logcat -d -b crash | grep -F "$app"; then
  echo 'The optimized app crashed' >&2
  adb logcat -d -b crash | tail -80
  exit 1
fi
echo 'All screens opened without a crash'
