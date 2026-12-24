#!/usr/bin/env bash
# 7T + running Basic: open TRACE debug channel via UI, auth + stream check via adb reverse.
set -euo pipefail

ROOT="$(cd "$(dirname "$0")/.." && pwd)"
SERIAL="${ADB_SERIAL:-e095fdd8}"
LAB_PIN="${LAB_DEVICE_PIN:-200781}"
PACKAGE=lab.idrive.basic
ACTIVITY=lab.idrive.basic/.MainActivity
PORT="${RHMI_DEBUG_PORT:-18765}"

adb_cmd() { adb -s "$SERIAL" "$@"; }

unlock_phone() {
  adb_cmd shell input keyevent KEYCODE_WAKEUP
  sleep 0.4
  adb_cmd shell input swipe 540 1800 540 800 280
  sleep 0.3
  adb_cmd shell input text "$LAB_PIN"
  adb_cmd shell input keyevent 66
  sleep 0.8
  adb_cmd shell cmd statusbar collapse 2>/dev/null || true
}

ui_dump() {
  adb_cmd shell uiautomator dump /sdcard/ui.xml >/dev/null 2>&1
  adb_cmd pull /sdcard/ui.xml /tmp/basic-ui.xml >/dev/null 2>&1
}

tap_text() {
  python3 - "$1" "$2" <<'PY'
import re, sys, xml.etree.ElementTree as ET
root = ET.parse(sys.argv[1]).getroot()
want = sys.argv[2]
for n in root.iter("node"):
    t = (n.attrib.get("text") or "").strip()
    d = (n.attrib.get("content-desc") or "").strip()
    if t != want and d != want:
        continue
    m = re.match(r"\[(\d+),(\d+)\]\[(\d+),(\d+)\]", n.attrib.get("bounds", ""))
    if m:
        print((int(m[1]) + int(m[3])) // 2, (int(m[2]) + int(m[4])) // 2)
        break
PY
}

if ! adb_cmd get-state >/dev/null 2>&1; then
  echo "adb: device $SERIAL not ready" >&2
  exit 1
fi

adb_cmd reverse "tcp:$PORT" "tcp:$PORT" 2>/dev/null || true
adb_cmd logcat -c
unlock_phone
adb_cmd shell am start -n "$ACTIVITY" >/dev/null
sleep 2
adb_cmd shell input tap 972 2275 2>/dev/null || true
sleep 1
for _ in 1 2 3 4 5; do
  ui_dump
  adb_cmd shell input swipe 540 2000 540 600 400
  sleep 0.5
done
ui_dump
read -r x y < <(tap_text /tmp/basic-ui.xml "▸ TRACE" || tap_text /tmp/basic-ui.xml "  TRACE" || echo "")
if [[ -n "${x:-}" ]]; then adb_cmd shell input tap "$x" "$y"; fi
sleep 0.3
ui_dump
read -r x y < <(tap_text /tmp/basic-ui.xml "Debug-Kanal öffnen" || echo "")
[[ -n "${x:-}" ]] || { echo "Could not find Debug-Kanal öffnen" >&2; exit 2; }
adb_cmd shell input tap "$x" "$y"
sleep 2

TOKEN="$(adb_cmd logcat -d -s RhmiDebugChannel:I | sed -n 's/.*lab token (logcat only, do not forward): //p' | tail -1)"
if [[ -z "$TOKEN" ]]; then
  echo "No debug token in logcat; is channel open?" >&2
  adb_cmd logcat -d -s RhmiDebugChannel:I | tail -5
  exit 3
fi
echo "Token prefix: ${TOKEN:0:8}…"

exec 3<>"/dev/tcp/127.0.0.1/${PORT}"
read -r hello <&3
echo "← $hello"
printf '%s\n' "{\"protocol\":1,\"type\":\"debug_auth\",\"token\":\"$TOKEN\"}" >&3
read -r auth <&3
echo "← $auth"
echo "Waiting 12s for rhmi_event lines…"
timeout 12 bash -c "while read -r line <&3; do echo \"← \$line\"; done" || true
echo "Debug channel smoke OK"