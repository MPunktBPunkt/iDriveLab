#!/usr/bin/env bash
# 7T + Basic: open RHMI debug channel (Einstellungen), auth smoke on the lab host.
# Default transport SSH (7T desk has no VPN): phone opens reverse-forward to 192.168.178.187:18765.
# Stop lab.mobile.agent first — it also binds 127.0.0.1:18765 on the phone.
set -euo pipefail

ROOT="$(cd "$(dirname "$0")/.." && pwd)"
SERIAL="${ADB_SERIAL:-e095fdd8}"
LAB_PIN="${LAB_DEVICE_PIN:-200781}"
PACKAGE=lab.idrive.basic
ACTIVITY=lab.idrive.basic/.MainActivity
TRANSPORT="${RHMI_DEBUG_TRANSPORT:-SSH}"
MODE="${RHMI_DEBUG_MODE:-RPC}"
# Host port: SSH reverse-forward lands on 127.0.0.1:18765 on the research host.
PORT="${RHMI_DEBUG_PORT:-18765}"
ADB_REVERSE_PORT="${ADB_REVERSE_PORT:-}"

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
  python3 - "$1" <<'PY'
import re, sys, xml.etree.ElementTree as ET
root = ET.parse("/tmp/basic-ui.xml").getroot()
want = sys.argv[1]
for n in root.iter("node"):
    t = (n.attrib.get("text") or "").strip()
    d = (n.attrib.get("content-desc") or "").strip()
    if want not in t and want not in d and t != want and d != want:
        continue
    m = re.match(r"\[(\d+),(\d+)\]\[(\d+),(\d+)\]", n.attrib.get("bounds", ""))
    if m:
        print((int(m[1]) + int(m[3])) // 2, (int(m[2]) + int(m[4])) // 2)
        break
PY
}

tap_contains() {
  python3 - "$1" <<'PY'
import re, sys, xml.etree.ElementTree as ET
root = ET.parse("/tmp/basic-ui.xml").getroot()
sub = sys.argv[1]
for n in root.iter("node"):
    t = (n.attrib.get("text") or "").strip()
    if sub not in t:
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

adb_cmd shell am force-stop lab.mobile.agent 2>/dev/null || true
if [[ -n "$ADB_REVERSE_PORT" ]]; then
  adb_cmd reverse "tcp:${ADB_REVERSE_PORT}" tcp:18765 2>/dev/null || true
  PORT="$ADB_REVERSE_PORT"
fi

adb_cmd logcat -c
unlock_phone
adb_cmd shell am start -n "$ACTIVITY" >/dev/null
sleep 2

# Drawer → Einstellungen (works reliably on Fahrt tab; open drawer from header).
adb_cmd shell input tap 119 186
sleep 1
ui_dump
read -r x y < <(tap_text "Einstellungen" || echo "")
[[ -n "${x:-}" ]] || { echo "Could not find Einstellungen" >&2; exit 2; }
adb_cmd shell input tap "$x" "$y"
sleep 2

for _ in 1 2 3 4; do
  adb_cmd shell input swipe 540 1500 540 900 280
  sleep 0.35
done
adb_cmd shell input swipe 540 900 540 1500 280
sleep 0.4

ui_dump
read -r x y < <(tap_contains "$MODE" || echo "")
[[ -n "${x:-}" ]] || { echo "Could not find mode $MODE" >&2; exit 2; }
adb_cmd shell input tap "$x" "$y"
sleep 0.35

for _ in 1 2; do
  adb_cmd shell input swipe 540 1500 540 900 280
  sleep 0.35
done
ui_dump
read -r x y < <(tap_contains "$TRANSPORT" || echo "")
[[ -n "${x:-}" ]] || { echo "Could not find transport $TRANSPORT" >&2; exit 2; }
adb_cmd shell input tap "$x" "$y"
sleep 0.35

ui_dump
read -r x y < <(tap_text "Debug-Kanal öffnen" || echo "")
[[ -n "${x:-}" ]] || { echo "Could not find Debug-Kanal öffnen" >&2; exit 2; }
adb_cmd shell input tap "$x" "$y"
sleep 4

TOKEN="$(adb_cmd logcat -d -s RhmiDebugChannel:I | sed -n 's/.*lab token (logcat only, do not forward): //p' | tail -1)"
if [[ -z "$TOKEN" ]]; then
  echo "No debug token in logcat; is channel open? (SSH needs saved lab SSH password on the phone)" >&2
  adb_cmd logcat -d -s RhmiDebugChannel:I RhmiDebugChannel:W | tail -10
  exit 3
fi
echo "Token prefix: ${TOKEN:0:8}… (host 127.0.0.1:${PORT}, transport=${TRANSPORT})"

exec 3<>"/dev/tcp/127.0.0.1/${PORT}"
read -r hello <&3
echo "← $hello"
printf '%s\n' "{\"protocol\":1,\"type\":\"debug_auth\",\"token\":\"$TOKEN\"}" >&3
read -r auth <&3
echo "← $auth"
echo "Waiting 12s for rhmi_event lines…"
timeout 12 bash -c "while read -r line <&3; do echo \"← \$line\"; done" || true
echo "Debug channel smoke OK"