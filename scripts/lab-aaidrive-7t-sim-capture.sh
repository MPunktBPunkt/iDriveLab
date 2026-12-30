#!/usr/bin/env bash
# OnePlus 7T + iDriveSim (CSR BMW 38304): UI automation for Musik/menus, pull files/lab via adb
# (no SFTP). Use after lab-verify / iDriveSim is up. Requires unlocked phone + adb (USB or WLAN).
set -euo pipefail

REPO_ROOT="$(cd "$(dirname "${BASH_SOURCE[0]}")/.." && pwd)"
OUT="${1:-$HOME/idrive-lab/tmp/aaidrive-7t-capture-$(date +%Y%m%d-%H%M%S)}"
IP="${ONEPLUS_IP:-192.168.178.43}"
PORT="${ONEPLUS_ADB_PORT:-}"
DEV="${ADB_SERIAL:-}"
PIN="${LAB_DEVICE_PIN:-}"
WAIT_CAR_SEC="${WAIT_CAR_SEC:-90}"
MENU_DWELL_SEC="${MENU_DWELL_SEC:-8}"

mkdir -p "$OUT"
log() { echo "[aaidrive-7t] $*" | tee -a "$OUT/run.log"; }

connect_adb() {
  if [[ -n "$DEV" ]]; then
    if [[ "$DEV" == *:* ]]; then adb connect "$DEV" >/dev/null 2>&1 || true; fi
    [[ "$(adb -s "$DEV" get-state 2>/dev/null)" == "device" ]] && return 0
  fi
  if [[ -f "$REPO_ROOT/../mobile/android-lab/logs/adb-lab.env" ]] && [[ -z "${ADB_SERIAL:-}" ]]; then
    # shellcheck disable=SC1091
    source "$REPO_ROOT/../mobile/android-lab/logs/adb-lab.env"
    DEV="${ADB_SERIAL:-$DEV}"
    PORT="${ONEPLUS_ADB_PORT:-$PORT}"
  fi
  if [[ -n "$DEV" ]] && [[ "$(adb -s "$DEV" get-state 2>/dev/null)" != "device" ]]; then
    log "WARN: cached $DEV offline — rescan"
    DEV=""
  fi
  if [[ -z "$DEV" ]]; then
    for cand in e095fdd8 "$(adb devices | awk '/device$/{print $1}' | grep -v '^$' | head -1)"; do
      [[ -z "$cand" ]] && continue
      [[ "$(adb -s "$cand" get-state 2>/dev/null)" == "device" ]] && DEV="$cand" && break
    done
  fi
  if [[ -z "$DEV" ]]; then
    bash "$REPO_ROOT/../mobile/android-lab/scripts/adb-lab-connect.sh" 2>&1 | tee -a "$OUT/run.log" || true
    for cand in "$(adb devices | awk '/device$/{print $1}' | grep -v '^$')" "${IP}:${PORT}"; do
      [[ -z "$cand" || "$cand" == ":" ]] && continue
      [[ "$(adb -s "$cand" get-state 2>/dev/null)" == "device" ]] && DEV="$cand" && break
    done
  fi
  [[ -n "$DEV" ]] || { log "FATAL: no adb device (USB-RSA am 7T oder Drahtlose Debugging einschalten)"; exit 2; }
  [[ "$(adb -s "$DEV" get-state 2>/dev/null)" == "device" ]] || { log "FATAL: $DEV not ready"; exit 2; }
  log "adb device=$DEV"
}

unlock() {
  adb -s "$DEV" shell svc power stayon usb 2>/dev/null || true
  adb -s "$DEV" shell input keyevent KEYCODE_WAKEUP
  sleep 0.4
  if [[ -n "$PIN" ]]; then
    adb -s "$DEV" shell input swipe 540 1800 540 400 300
    sleep 0.3
    adb -s "$DEV" shell input text "$PIN"
    adb -s "$DEV" shell input keyevent 66
    sleep 0.8
  fi
  adb -s "$DEV" shell cmd statusbar collapse 2>/dev/null || true
}

ui_dump() {
  adb -s "$DEV" shell uiautomator dump /sdcard/ui.xml >/dev/null 2>&1 || true
  adb -s "$DEV" pull /sdcard/ui.xml "$OUT/$1.xml" >/dev/null 2>&1 || true
}

tap_text() {
  local xml="$1" exact="$2"
  python3 - "$xml" "$exact" <<'PY' || return 1
import re, sys, xml.etree.ElementTree as ET
root = ET.parse(sys.argv[1]).getroot()
want = sys.argv[2]
for n in root.iter("node"):
    t = (n.attrib.get("text") or "").strip()
    if t != want:
        continue
    m = re.match(r"\[(\d+),(\d+)\]\[(\d+),(\d+)\]", n.attrib.get("bounds", ""))
    if m:
        print((int(m[1]) + int(m[3])) // 2, (int(m[2]) + int(m[4])) // 2)
        break
PY
}

tap_contains() {
  local xml="$1" frag="$2"
  python3 - "$xml" "$frag" <<'PY' || return 1
import re, sys, xml.etree.ElementTree as ET
frag = sys.argv[2].lower()
root = ET.parse(sys.argv[1]).getroot()
for n in root.iter("node"):
    t = (n.attrib.get("text") or "").strip()
    d = (n.attrib.get("content-desc") or "").strip()
    hay = (t + " " + d).lower()
    if frag not in hay:
        continue
    m = re.match(r"\[(\d+),(\d+)\]\[(\d+),(\d+)\]", n.attrib.get("bounds", ""))
    if m:
        print((int(m[1]) + int(m[3])) // 2, (int(m[2]) + int(m[4])) // 2)
        break
PY
}

do_tap_text() {
  local xml="$1" label="$2"
  local xy
  xy="$(tap_text "$xml" "$label")" || return 1
  read -r x y <<<"$xy"
  adb -s "$DEV" shell input tap "$x" "$y"
  log "tap '$label' @ $x,$y"
}

do_tap_contains() {
  local xml="$1" frag="$2"
  local xy
  xy="$(tap_contains "$xml" "$frag")" || return 1
  read -r x y <<<"$xy"
  adb -s "$DEV" shell input tap "$x" "$y"
  log "tap ~'$frag' @ $x,$y"
}

pull_lab_tree() {
  local tag="$1"
  local dest="$OUT/pull-$tag"
  mkdir -p "$dest"
  local paths=(
    manifest.json
    remoting-journal.jsonl
    screen-mirror-journal.jsonl
    sas-wire/manifest.json
    sas-wire/sas-wire-journal.jsonl
    rhmi/capabilities-latest.json
    rhmi/resources-index.jsonl
  )
  for rel in "${paths[@]}"; do
    local out="$dest/$rel"
    mkdir -p "$(dirname "$out")"
    adb -s "$DEV" shell run-as me.hufman.androidautoidrive.labdbg cat "files/lab/$rel" 2>/dev/null >"$out" || true
  done
  adb -s "$DEV" logcat -d -t 1200 -s AaidriveLabRemoting:I AaidriveSasWire:I CarProber:I >"$dest/logcat-lab-tags.txt" 2>&1 || true
  if [[ -f "$REPO_ROOT/../AAIdrive/scripts/analyze-lab-music-journal.py" ]]; then
  python3 "$REPO_ROOT/../AAIdrive/scripts/analyze-lab-music-journal.py" \
    "$dest/remoting-journal.jsonl" 2>&1 | tee "$dest/analyze-music-journal.txt" || true
  fi
  python3 - "$dest" <<'PY' | tee "$dest/summary.json"
import json, os, sys
from collections import Counter
root = sys.argv[1]
p = os.path.join(root, "remoting-journal.jsonl")
methods = Counter()
setdata = kinds = Counter()
av = 0
lines = 0
if os.path.isfile(p) and os.path.getsize(p) > 0:
    with open(p, encoding="utf-8", errors="replace") as f:
        for line in f:
            lines += 1
            try: o = json.loads(line)
            except: continue
            m = o.get("method")
            if m: methods[m] += 1
            if m == "rhmi_setData":
                d = o.get("detail") or {}
                kinds[d.get("valueKind", "?")] += 1
                setdata[o.get("app", "?")] += 1
            if m and str(m).startswith("av_"): av += 1
sm = os.path.join(root, "screen-mirror-journal.jsonl")
mirror = sum(1 for _ in open(sm, encoding="utf-8", errors="replace")) if os.path.isfile(sm) else 0
out = {
  "remotingJournalLines": lines,
  "remotingJournalBytes": os.path.getsize(p) if os.path.isfile(p) else 0,
  "rhmi_setData_count": sum(setdata.values()),
  "rhmi_setData_valueKinds": dict(kinds),
  "rhmi_setData_byApp": dict(setdata),
  "av_method_lines": av,
  "screen_mirror_lines": mirror,
  "top_methods": methods.most_common(20),
}
print(json.dumps(out, indent=2))
open(os.path.join(root, "summary.json"), "w").write(json.dumps(out, indent=2))
PY
}

log "OUT=$OUT"
connect_adb
"$REPO_ROOT/scripts/lab-verify-b3-sas-stack.sh" 2>&1 | tee "$OUT/lab-verify.log"
unlock

APK="${HOME}/idrive-lab/dist/AAIdrive-labdbg-debug.apk"
if [[ -f "$APK" ]]; then
  adb -s "$DEV" install -r "$APK" | tee -a "$OUT/run.log" || log "WARN: install failed"
fi

log "=== stop tunnel competitors; AAIdrive → iDriveSim BT ==="
adb -s "$DEV" shell am force-stop de.bmw.connected.mobile20.row
adb -s "$DEV" shell am force-stop lab.idrive.console
adb -s "$DEV" shell am force-stop me.hufman.androidautoidrive.labdbg
sleep 2
adb -s "$DEV" logcat -c
adb -s "$DEV" shell monkey -p me.hufman.androidautoidrive.labdbg -c android.intent.category.LAUNCHER 1 >/dev/null 2>&1
sleep 4
ui_dump "01-launch"
do_tap_contains "$OUT/01-launch.xml" "BMW" || true
sleep 2
ui_dump "02-bmw"
do_tap_contains "$OUT/02-bmw.xml" "38304" || do_tap_contains "$OUT/02-bmw.xml" "Verbind" || true
log "waiting ${WAIT_CAR_SEC}s for SAS/RHMI/Music bootstrap"
sleep "$WAIT_CAR_SEC"
ui_dump "03-connected"

log "=== Musik UI: list + scroll (dynamic list / setData) ==="
do_tap_contains "$OUT/03-connected.xml" "Musik" || do_tap_contains "$OUT/03-connected.xml" "Music" || true
sleep 3
for i in 1 2 3; do
  adb -s "$DEV" shell input swipe 540 1600 540 600 350
  sleep 1
  ui_dump "04-musik-scroll-$i"
  do_tap_contains "$OUT/04-musik-scroll-$i.xml" "Spotify" || \
    do_tap_contains "$OUT/04-musik-scroll-$i.xml" "VLC" || \
    do_tap_contains "$OUT/04-musik-scroll-$i.xml" "YouTube" || true
  sleep "$MENU_DWELL_SEC"
done

log "=== Support peek (build info); optional Lab-Diagnose ==="
adb -s "$DEV" shell input keyevent KEYCODE_BACK
sleep 1
ui_dump "05-nav"
do_tap_contains "$OUT/05-nav.xml" "Support" || true
sleep 2
ui_dump "06-support"

pull_lab_tree "final"
log "Done → $OUT (see pull-final/summary.json)"
echo "$OUT"