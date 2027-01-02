#!/usr/bin/env bash
# Closes "isn't responding" dialogs left from a slow emulator start. They keep focus from every test.
# hide_error_dialogs stops new ones, but not one that opened before the setting was made.
set -euo pipefail
for _ in $(seq 1 20); do
  windows="$(adb shell dumpsys window windows | tr -d '\r')"
  app="$(sed -n 's/.*Application Not Responding: \([A-Za-z0-9_.]*\).*/\1/p' <<<"$windows" | head -n 1)"
  if [[ -z "$app" ]]; then
    echo 'No "not responding" dialog is open'
    exit 0
  fi
  echo "Closing the \"not responding\" dialog of $app"
  adb shell am force-stop "$app"
  sleep 3
done
echo 'A "not responding" dialog is still open' >&2
exit 1
