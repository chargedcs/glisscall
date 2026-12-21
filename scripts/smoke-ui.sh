#!/usr/bin/env bash
set -euo pipefail

serial=${1:?Pass a disposable Android Emulator serial}
[[ $serial =~ ^emulator-[0-9]+$ ]]
app=dev.glisscall
dump=/data/local/tmp/glisscall-window.xml
device() { adb -s "$serial" "$@"; }
[[ $(device shell getprop ro.kernel.qemu) == 1 ]]
mode=${2:-default}
[[ $mode == default || $mode == --large-text ]]
if [[ $mode == --large-text ]]; then
  saved_size=$(device shell wm size | sed -n 's/^Override size: //p')
  saved_scale=$(device shell settings get system font_scale)
  restore_display() {
    device shell wm size "${saved_size:-reset}"
    if [[ $saved_scale == null ]]; then
      device shell settings delete system font_scale
    else
      device shell settings put system font_scale "$saved_scale"
    fi
  }
  trap restore_display EXIT
  density=$(device shell wm density | awk 'END {print $NF}')
  device shell wm size "$((320 * density / 160))x$((740 * density / 160))"
  device shell settings put system font_scale 2.0
fi

window() {
  local attempt
  for attempt in 1 2 3 4 5; do
    if device shell uiautomator dump "$dump" >/dev/null 2>&1; then
      device shell cat "$dump"
      return 0
    fi
    sleep 1
  done
  device shell uiautomator dump "$dump" >/dev/null
  device shell cat "$dump"
}
tap_text() {
  local point
  point=$(window | python3 -c '
import re, sys, xml.etree.ElementTree as ET
label = sys.argv[1]
for node in ET.parse(sys.stdin).iter("node"):
    if any(value == label or value.startswith(label + ",") for value in (node.get("text") or "", node.get("content-desc") or "")):
        x, y, right, bottom = map(int, re.findall(r"\d+", node.attrib["bounds"]))
        print((x + right) // 2, (y + bottom) // 2)
        break
else:
    raise SystemExit("Missing control: " + label)
' "$1")
  device shell input tap $point
}
wait_for_text() {
  local target=$1
  for _ in $(seq 1 15); do
    local ui
    ui=$(window)
    if [[ $ui == *"$target"* ]]; then return 0; fi
    sleep 1
  done
  printf 'Timed out waiting for: %s\n' "$target" >&2
  return 1
}

wait_until_absent() {
  local target=$1
  for _ in $(seq 1 15); do
    local ui
    ui=$(window)
    if [[ $ui != *"$target"* ]]; then return 0; fi
    sleep 1
  done
  printf 'Timed out waiting for absence of: %s\n' "$target" >&2
  return 1
}

device shell wm dismiss-keyguard
device shell am force-stop "$app"
device shell am start -W -n "$app/.MainActivity" --ez demo true
sleep 5
ui=$(window)
[[ $ui == *'Glisscall'* && $ui == *'Recents'* && $ui == *'Mira Chen'* ]]

# Filter Recents by Missed
tap_text Missed
wait_for_text 'Jules Rivera'
wait_until_absent 'Mira Chen'
tap_text All
wait_for_text 'Mira Chen'

# Search takeover
tap_text Search
tap_text 'Search recents'
device shell input text Emery
wait_for_text 'Emery Cole'
wait_until_absent 'Mira Chen'
tap_text 'Close search'

# Keypad + T9 matching
tap_text 'Open keypad'
wait_for_text 'Enter number'
tap_text 6
tap_text 4
tap_text 7
wait_for_text 'Mira Chen'
tap_text 'Close keypad'

# Contacts tab -> tap contact -> Active Caller Menu
tap_text Contacts
wait_for_text 'Ash Okafor'
tap_text 'Ash Okafor'
wait_for_text 'Mute'
wait_for_text 'Speaker'
tap_text Mute
tap_text Keypad
wait_for_text 'Hide keypad'
tap_text 5
tap_text 'Hide keypad'
tap_text Hold
wait_for_text 'Resume'
tap_text 'End call'
sleep 2

# Incoming Call screen preview via Settings (debug demo)
tap_text Settings
wait_for_text 'Glisscall green'
wait_for_text 'Liquid glass'
for _ in 1 2 3 4; do
  ui=$(window)
  if [[ $ui == *'Preview incoming call'* ]]; then break; fi
  device shell input swipe 400 1500 400 400 300
  sleep 1
done
wait_for_text 'Preview incoming call'
tap_text 'Preview incoming call'
wait_for_text 'Incoming call'
wait_for_text 'Decline'
wait_for_text 'Answer'
tap_text Decline
sleep 2

printf '%s\n' 'Verified Recents, Missed filter, Search takeover, T9 Keypad, Contacts call, Active Caller Menu, Settings, and Incoming Call screen.'
