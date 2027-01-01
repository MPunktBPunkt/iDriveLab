#!/usr/bin/env bash
# Research Capture on 7T while Music AM registers apps (am_registerApp wire).
set -euo pipefail

REPO_ROOT="$(cd "$(dirname "${BASH_SOURCE[0]}")/.." && pwd)"
OUT="${1:-$HOME/idrive-lab/tmp/aaidrive-am-register-$(date +%Y%m%d-%H%M%S)}"
IP="${ONEPLUS_IP:-192.168.178.43}"
DEV="${ADB_SERIAL:-}"
CAP_ID="${CAPTURE_ID:-CAP-$(date +%Y%m%d)-7T-AM-REGISTER}"
: "${LAB_DEVICE_PIN:?Set LAB_DEVICE_PIN in der Umgebung (kein Vorgabewert im Repo)}"
PIN="$LAB_DEVICE_PIN"
WAIT_BOOT_SEC="${WAIT_BOOT_SEC:-25}"

mkdir -p "$OUT"
log() { echo "[am-register-capture] $*" | tee -a "$OUT/run.log"; }

connect_adb() {
  if [[ -z "$DEV" ]]; then
    bash "$REPO_ROOT/../mobile/android-lab/scripts/adb-lab-connect.sh" 2>&1 | tee -a "$OUT/adb-connect.log" || true
    DEV="$(adb devices | awk '/device$/{print $1}' | grep -E 'e095fdd8|192\.168\.178\.43:' | head -1)"
  fi
  [[ -n "$DEV" ]] || { log "FATAL: no adb device"; exit 2; }
  [[ "$(adb -s "$DEV" get-state 2>/dev/null)" == "device" ]] || { log "FATAL: $DEV not ready"; exit 2; }
  log "adb device=$DEV"
}

ui_dump() {
  adb -s "$DEV" shell uiautomator dump /sdcard/ui.xml >/dev/null 2>&1 || true
  adb -s "$DEV" pull /sdcard/ui.xml "$OUT/$1.xml" >/dev/null 2>&1 || true
}

tap_contains() {
  python3 - "$1" "$2" <<'PY'
import re, sys, xml.etree.ElementTree as ET
frag = sys.argv[2].lower()
root = ET.parse(sys.argv[1]).getroot()
for n in root.iter("node"):
    hay = ((n.attrib.get("text") or "") + " " + (n.attrib.get("content-desc") or "")).lower()
    if frag not in hay:
        continue
    m = re.match(r"\[(\d+),(\d+)\]\[(\d+),(\d+)\]", n.attrib.get("bounds", ""))
    if m:
        print((int(m[1]) + int(m[3])) // 2, (int(m[2]) + int(m[4])) // 2)
        break
PY
}

do_tap_contains() {
  local xml="$1" frag="$2"
  read -r x y < <(tap_contains "$xml" "$frag" || true)
  [[ -n "${x:-}" ]] || return 1
  adb -s "$DEV" shell input tap "$x" "$y"
  log "tap ~'$frag' @ $x,$y"
}

unlock() {
  adb -s "$DEV" shell input keyevent KEYCODE_WAKEUP
  sleep 0.4
  adb -s "$DEV" shell input swipe 540 1800 540 400 300
  sleep 0.3
  adb -s "$DEV" shell input text "$PIN"
  adb -s "$DEV" shell input keyevent 66
  sleep 0.8
}

PKG=me.hufman.androidautoidrive.labdbg
CAP_ACT="$PKG/me.hufman.androidautoidrive.lab.LabCaptureCommandActivity"

capture_start() {
  adb -s "$DEV" shell am start -a me.hufman.androidautoidrive.lab.action.CAPTURE_START \
    -n "$CAP_ACT" --es comment "AM_register_capture_sim_desk" --es captureId "$CAP_ID" 2>&1 | tee -a "$OUT/capture-start.log"
  sleep 1
}

capture_stop_and_send() {
  adb -s "$DEV" shell am start -a me.hufman.androidautoidrive.lab.action.CAPTURE_STOP_SEND \
    -n "$CAP_ACT" 2>&1 | tee -a "$OUT/capture-stop-send.log"
  sleep 20
  adb -s "$DEV" shell run-as "$PKG" cat files/lab/capture-cmd-last.txt 2>/dev/null | tee "$OUT/capture-cmd-last.txt" || true
}

pull_latest_capture() {
  local root
  root="$(adb -s "$DEV" shell run-as me.hufman.androidautoidrive.labdbg ls files/lab/captures 2>/dev/null | tr -d '\r' | sort | tail -1)"
  [[ -n "$root" ]] || return 1
  mkdir -p "$OUT/phone-bundle"
  for f in capture.jsonl metadata.json summary.json observations.jsonl; do
    adb -s "$DEV" shell run-as me.hufman.androidautoidrive.labdbg cat "files/lab/captures/$root/$f" 2>/dev/null \
      >"$OUT/phone-bundle/$f" || true
  done
  echo "$root"
}

analyze_capture() {
  python3 - "$OUT" <<'PY'
import json, os, sys
from collections import Counter
out = sys.argv[1]
paths = []
for base in (os.path.join(out, "phone-bundle"), os.path.expanduser(f"~/idrive-lab/inbox/aaidrive-captures")):
    if not os.path.isdir(base):
        continue
    for name in os.listdir(base):
        p = os.path.join(base, name, "capture.jsonl")
        if os.path.isfile(p):
            paths.append(p)
if not paths:
    print("no capture.jsonl found")
    sys.exit(0)
p = max(paths, key=os.path.getmtime)
methods = Counter()
types = Counter()
regs = []
with open(p, encoding="utf-8") as f:
    for line in f:
        try:
            o = json.loads(line)
        except json.JSONDecodeError:
            continue
        types[o.get("type", "?")] += 1
        if o.get("type") == "AM_CALL":
            m = o.get("method", "")
            methods[m] += 1
            if m == "am_registerApp":
                regs.append(o.get("detail", {}))
print("file", p)
print("types", dict(types))
print("am_methods", dict(methods))
print("am_registerApp_count", len(regs))
for r in regs[:8]:
    print(" register", r.get("appId"), r.get("name"))
open(os.path.join(out, "analyze.json"), "w").write(json.dumps({
    "captureJsonl": p, "types": dict(types), "am_methods": dict(methods),
    "am_registerApp_count": len(regs),
}, indent=2))
PY
}

log "OUT=$OUT CAP_ID=$CAP_ID"
connect_adb
"$REPO_ROOT/../idrivesim/scripts/adb-tunnel-reverse.sh" 2>&1 | tee -a "$OUT/run.log"
unlock

# Capture window (adb intents — labdbg LabCaptureCommandActivity)
capture_start

log "=== Sim: AAIdrive connected catalog + Musik dwell ==="
curl -sf -X POST http://127.0.0.1:38304/api/commands -H 'Content-Type: application/json' \
  -d '{"Action":"AaidriveConnected"}' | tee "$OUT/sim-aaidrive-connected.json"
sleep 1

adb -s "$DEV" shell monkey -p me.hufman.androidautoidrive.labdbg -c android.intent.category.LAUNCHER 1 >/dev/null 2>&1
sleep 3
ui_dump "app-main"
do_tap_contains "$OUT/app-main.xml" "Musik" || do_tap_contains "$OUT/app-main.xml" "Music" || true
sleep 2
do_tap_contains "$OUT/app-main.xml" "Benachrichtigung" || do_tap_contains "$OUT/app-main.xml" "Notification" || true
sleep 2
do_tap_contains "$OUT/app-main.xml" "Musik" || do_tap_contains "$OUT/app-main.xml" "Music" || true
log "waiting ${WAIT_BOOT_SEC}s for AM register + music probes"
sleep "$WAIT_BOOT_SEC"

# HU media source navigation (sim RHMI surface)
curl -sf -X POST http://127.0.0.1:38304/api/commands -H 'Content-Type: application/json' -d '{"Action":"Media"}' >/dev/null || true
sleep 1
curl -sf -X POST http://127.0.0.1:38304/api/commands -H 'Content-Type: application/json' -d '{"Action":"RotateClockwise"}' >/dev/null || true
sleep 0.5
curl -sf -X POST http://127.0.0.1:38304/api/commands -H 'Content-Type: application/json' -d '{"Action":"Press"}' >/dev/null || true
sleep 3

capture_stop_and_send

PHONE_ID="$(pull_latest_capture || true)"
log "phone capture dir: ${PHONE_ID:-unknown}"
analyze_capture | tee "$OUT/analyze.txt"

# Host inbox: newest dir
INBOX="$(ls -td "$HOME/idrive-lab/inbox/aaidrive-captures"/* 2>/dev/null | head -1)"
[[ -n "$INBOX" ]] && cp -a "$INBOX" "$OUT/inbox-copy/" 2>/dev/null || true

adb -s "$DEV" logcat -d -t 400 | grep -iE 'am_registerApp|AMAppList|Creating am app' | tail -30 \
  >"$OUT/logcat-am-register.txt" || true

log "Done → $OUT"
echo "$OUT"