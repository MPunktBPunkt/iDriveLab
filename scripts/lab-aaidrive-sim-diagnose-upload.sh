#!/usr/bin/env bash
# AAIdrive labdbg vs iDriveSim (CSR BMW 38304): connect, then SFTP Lab-Diagnose to research host inbox.
# Optional second leg: iDriveLab RFCOMM + Anmelden + Senden (reference sim session for diff vs F20).
set -euo pipefail

REPO_ROOT="$(cd "$(dirname "${BASH_SOURCE[0]}")/.." && pwd)"
OUT="${1:-/tmp/lab-aaidrive-sim-$(date +%Y%m%d-%H%M%S)}"
IP="${ONEPLUS_IP:-192.168.178.43}"
PORT="${ONEPLUS_ADB_PORT:-38547}"
DEV="${ADB_SERIAL:-${IP}:${PORT}}"
PIN="${LAB_DEVICE_PIN:-}"
RUN_IDRIVE="${RUN_IDRIVE_REF:-1}"

mkdir -p "$OUT"
log() { echo "[aaidrive-sim] $*" | tee -a "$OUT/run.log"; }

adb connect "${IP}:${PORT}" >/dev/null 2>&1 || true
[[ "$(adb -s "$DEV" get-state 2>/dev/null)" == "device" ]] || { log "no device $DEV"; exit 2; }

unlock() {
  if [[ -n "$PIN" ]]; then
    adb -s "$DEV" shell input keyevent KEYCODE_WAKEUP
    sleep 0.5
    adb -s "$DEV" shell input swipe 540 1800 540 400 300
    sleep 0.3
    adb -s "$DEV" shell input text "$PIN"
    adb -s "$DEV" shell input keyevent 66
    sleep 1
  fi
  adb -s "$DEV" shell cmd statusbar collapse 2>/dev/null || true
}

ui_dump() {
  local name="$1"
  adb -s "$DEV" shell uiautomator dump /sdcard/ui.xml >/dev/null 2>&1
  adb -s "$DEV" pull /sdcard/ui.xml "$OUT/$name.xml" >/dev/null 2>&1 || true
}

tap_text() {
  local xml="$1" exact="$2"
  local xy
  xy="$(python3 - "$xml" "$exact" <<'PY'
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
)" || true
  if [[ -n "$xy" ]]; then
    read -r x y <<<"$xy"
    adb -s "$DEV" shell input tap "$x" "$y"
    log "tap '$exact' @ $x,$y"
    return 0
  fi
  return 1
}

tap_contains() {
  local xml="$1" fragment="$2"
  local xy
  xy="$(python3 - "$xml" "$fragment" <<'PY'
import re, sys, xml.etree.ElementTree as ET
frag = sys.argv[2].lower()
root = ET.parse(sys.argv[1]).getroot()
for n in root.iter("node"):
    t = (n.attrib.get("text") or "").strip()
    if frag not in t.lower():
        continue
    m = re.match(r"\[(\d+),(\d+)\]\[(\d+),(\d+)\]", n.attrib.get("bounds", ""))
    if m:
        print((int(m[1]) + int(m[3])) // 2, (int(m[2]) + int(m[4])) // 2)
        break
PY
)" || true
  if [[ -n "$xy" ]]; then
    read -r x y <<<"$xy"
    adb -s "$DEV" shell input tap "$x" "$y"
    log "tap contains '$fragment' @ $x,$y"
    return 0
  fi
  return 1
}

lab_payload_summary() {
  adb -s "$DEV" shell run-as me.hufman.androidautoidrive.labdbg sh -c '
    cd files/lab 2>/dev/null || exit 0
    for f in remoting-journal.jsonl screen-mirror-journal.jsonl sas-wire/sas-wire-journal.jsonl; do
      if [ -f "$f" ]; then wc -c "$f"; else echo "0 $f"; fi
    done
    ls -la rhmi 2>/dev/null | head -5
  ' 2>/dev/null | tr -d '\r' >"$OUT/aaidrive-lab-bytes-before.txt" || true
}

pull_aaidrive_lab() {
  local suffix="$1"
  mkdir -p "$OUT/aaidrive-pull-$suffix"
  local paths=(
    manifest.json
    remoting-journal.jsonl
    screen-mirror-journal.jsonl
    sas-wire/manifest.json
    sas-wire/sas-wire-journal.jsonl
    sas-wire/last-wire-bundle.p7b
    sas-wire/last-challenge.bin
    sas-wire/last-sign-response.bin
    rhmi/capabilities-latest.json
    rhmi/capabilities-latest.meta.json
    rhmi/resources-index.jsonl
  )
  for rel in "${paths[@]}"; do
    local dest="$OUT/aaidrive-pull-$suffix/$rel"
    mkdir -p "$(dirname "$dest")"
    adb -s "$DEV" shell run-as me.hufman.androidautoidrive.labdbg cat "files/lab/$rel" 2>/dev/null \
      >"$dest" || true
  done
}

inbox_latest_aaidrive() {
  ls -1dt "$HOME/idrive-lab/inbox/aaidrive-lab-"* 2>/dev/null | head -1 || true
}

log "OUT=$OUT"
"$REPO_ROOT/scripts/lab-verify-b3-sas-stack.sh" 2>&1 | tee "$OUT/lab-verify.log"
unlock

AAIDRIVE_APK="${HOME}/idrive-lab/dist/AAIdrive-labdbg-debug.apk"
if [[ -f "$AAIDRIVE_APK" ]]; then
  adb -s "$DEV" install -r "$AAIDRIVE_APK" | tee -a "$OUT/run.log" || log "WARN: AAIdrive install failed"
fi

log "=== AAIdrive vs iDriveSim: release SPP (myBMW/iDriveLab stopped) ==="
adb -s "$DEV" shell am force-stop de.bmw.connected.mobile20.row
adb -s "$DEV" shell am force-stop lab.idrive.console
adb -s "$DEV" shell am force-stop me.hufman.androidautoidrive.labdbg
sleep 2
adb -s "$DEV" logcat -c
adb -s "$DEV" shell monkey -p me.hufman.androidautoidrive.labdbg -c android.intent.category.LAUNCHER 1 >/dev/null 2>&1
sleep 5
ui_dump "ui-aaidrive-start"
# Settings → enable car connection / pick BMW if visible
tap_contains "$OUT/ui-aaidrive-start.xml" "BMW" || true
sleep 3
ui_dump "ui-aaidrive-mid"
tap_contains "$OUT/ui-aaidrive-mid.xml" "38304" || tap_contains "$OUT/ui-aaidrive-mid.xml" "Verbind" || true
sleep 45
ui_dump "ui-aaidrive-after-wait"
lab_payload_summary
pull_aaidrive_lab "before-upload"

log "=== Lab-Diagnose SFTP (Support → Lab-Update holen; Activity not exported to adb) ==="
adb -s "$DEV" shell monkey -p me.hufman.androidautoidrive.labdbg -c android.intent.category.LAUNCHER 1 >/dev/null 2>&1
sleep 3
# Drawer / Support → Research-Host screen (German UI)
ui_dump "ui-aaidrive-for-lab"
tap_contains "$OUT/ui-aaidrive-for-lab.xml" "Support" || true
sleep 2
ui_dump "ui-aaidrive-support"
tap_contains "$OUT/ui-aaidrive-support.xml" "Lab-Update holen" || tap_contains "$OUT/ui-aaidrive-support.xml" "Research-Host" || true
sleep 2
ui_dump "ui-lab-update"
sleep 2
ui_dump "ui-lab-update"
tap_text "$OUT/ui-lab-update.xml" "Lab-Diagnose senden (SSH)" \
  || tap_contains "$OUT/ui-lab-update.xml" "Lab-Diagnose" \
  || adb -s "$DEV" shell input tap 540 1750
sleep 25
ui_dump "ui-lab-update-after"
adb -s "$DEV" shell uiautomator dump /sdcard/ui.xml >/dev/null 2>&1
adb -s "$DEV" shell cat /sdcard/ui.xml 2>/dev/null | tr -d '\n' | sed 's/></>\n</g' | rg -i 'lab_status|gesendet|SFTP|Zuerst Host|Noch keine Lab' \
  >"$OUT/lab-upload-status-snippet.txt" 2>/dev/null || true

REMOTE="$(inbox_latest_aaidrive)"
if [[ -n "$REMOTE" ]]; then
  log "Latest inbox dir: $REMOTE"
  ls -la "$REMOTE" | tee "$OUT/inbox-ls.txt"
  cp -a "$REMOTE" "$OUT/inbox-copy/" 2>/dev/null || mkdir -p "$OUT/inbox-copy" && cp -a "$REMOTE/." "$OUT/inbox-copy/"
else
  log "WARN: no aaidrive-lab-* folder in inbox yet"
fi

adb -s "$DEV" logcat -d -t 800 >"$OUT/logcat-aaidrive.txt" 2>&1 || true
rg -i 'sas_|SasWire|AaidriveLabRemoting|sas_certificate|BCL|RFCOMM|SecurityModule|LabSftp' \
  "$OUT/logcat-aaidrive.txt" 2>/dev/null | tail -150 >"$OUT/logcat-aaidrive-filter.txt" || true

if [[ "$RUN_IDRIVE" == "1" ]]; then
  log "=== iDriveLab reference sim: deploy sas-app, RFCOMM, Anmelden, Senden ==="
  ADB_SERIAL="$DEV" "$REPO_ROOT/scripts/deploy-sas-app-p7b.sh" 2>&1 | tee -a "$OUT/run.log" || log "WARN: deploy-sas-app failed"
  adb -s "$DEV" shell am force-stop me.hufman.androidautoidrive.labdbg
  adb -s "$DEV" shell am force-stop de.bmw.connected.mobile20.row
  sleep 1
  adb -s "$DEV" shell am start -n lab.idrive.console/.MainActivity
  sleep 2
  adb -s "$DEV" shell input swipe 540 900 540 1500 280
  sleep 0.5
  ui_dump "ui-idrive-link"
  tap_contains "$OUT/ui-idrive-link.xml" "RFCOMM" || adb -s "$DEV" shell input tap 261 1456
  sleep 1
  adb -s "$DEV" shell input swipe 540 1500 540 700 350
  sleep 0.5
  ui_dump "ui-idrive-devices"
  tap_contains "$OUT/ui-idrive-devices.xml" "Kanal 6" || tap_contains "$OUT/ui-idrive-devices.xml" "38304" || adb -s "$DEV" shell input tap 188 2106
  sleep 12
  ui_dump "ui-idrive-before-auth"
  tap_text "$OUT/ui-idrive-before-auth.xml" "Anmelden" || adb -s "$DEV" shell input tap 246 1228
  sleep 25
  adb -s "$DEV" shell input swipe 540 300 540 1600 400
  sleep 1
  ui_dump "ui-idrive-sessions"
  tap_text "$OUT/ui-idrive-sessions.xml" "Senden" || tap_contains "$OUT/ui-idrive-sessions.xml" "Senden" || adb -s "$DEV" shell input tap 900 350
  sleep 20
  ls -1dt "$HOME/idrive-lab/inbox/session-"* 2>/dev/null | head -3 | tee "$OUT/idrive-inbox-latest.txt"
fi

log "Done. Review $OUT and ~/idrive-lab/inbox/aaidrive-lab-*"