#!/usr/bin/env bash
set -euo pipefail

serial=${1:?Pass a disposable Android Emulator serial}
[[ $serial =~ ^emulator-[0-9]+$ ]]
app=dev.glisscalc
dump=/data/local/tmp/glisscalc-window.xml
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

device shell input keyevent KEYCODE_WAKEUP
device shell wm dismiss-keyguard
device shell am force-stop "$app"
device shell am start -W -n "$app/.MainActivity" --ez demo true
sleep 4

# Verify Calculator screen & scientific drawer
wait_for_text 'Scientific'
wait_for_text 'Programmer'
tap_text 'Sci ▾'
wait_for_text 'sin'
tap_text 'Sci ▴'

# Verify clear, expression entry, and evaluation
tap_text 'C'
tap_text '7'
tap_text '×'
tap_text '6'
wait_for_text '42'
tap_text '='

# Verify History sheet
tap_text 'History'
wait_for_text 'sin(30) + cos(60)'
tap_text 'Close history'

# Verify Programmer mode
tap_text 'Programmer'
wait_for_text 'HEX'
wait_for_text 'BIN'
tap_text 'F'
tap_text 'A'
wait_for_text '250'
tap_text 'Scientific'

# Verify Convert tab + Tip & Split
tap_text "$([[ $mode == --large-text ]] && echo 'Converter' || echo 'Convert')"
wait_for_text 'Length'
wait_for_text 'Kilometre (km)'
for _ in 1 2 3 4 5 6 7; do
  ui=$(window)
  if [[ $ui == *'Tip & Split'* ]]; then break; fi
  chip_y=$(printf '%s' "$ui" | python3 -c '
import re, sys, xml.etree.ElementTree as ET
for n in ET.parse(sys.stdin).iter("node"):
    if (n.get("text") or "") in ("Length", "Mass", "Area", "Volume", "Speed", "Time", "Data", "Pressure", "Energy", "Power", "Angle"):
        _, y1, _, y2 = map(int, re.findall(r"\d+", n.attrib["bounds"]))
        print((y1 + y2) // 2)
        break
else:
    print(380)
')
  device shell input swipe 700 "$chip_y" 100 "$chip_y" 250
  sleep 1
done
tap_text 'Tip & Split'
wait_for_text 'Per person'

# Verify Graph tab
tap_text 'Graph'
wait_for_text 'Zoom +'
wait_for_text 'sin(x)'

# Verify Search takeover
tap_text 'Search'
wait_for_text 'History'
if [[ $mode == default ]]; then
  wait_for_text 'Constants'
fi
tap_text 'Close search'

# Verify Settings tab
tap_text 'Settings'
wait_for_text 'Glisscalc green'
wait_for_text 'Liquid glass'

printf '%s\n' 'Verified Scientific Calc, Sci drawer, History, Programmer mode, Converter, Tip & Split, Graph, Search, and Settings.'
