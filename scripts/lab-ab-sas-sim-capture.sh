#!/usr/bin/env bash
# A/B capture on OnePlus 7T vs iDriveSim (CSR BMW 38304): AAIdrive then iDriveLab.
set -euo pipefail

REPO_ROOT="$(cd "$(dirname "${BASH_SOURCE[0]}")/.." && pwd)"
OUT="${1:-/tmp/lab-ab-sim-$(date +%Y%m%d-%H%M%S)}"
IP="${ONEPLUS_IP:-192.168.178.43}"
PORT="${ONEPLUS_ADB_PORT:-38547}"
DEV="${ADB_SERIAL:-${IP}:${PORT}}"
PIN="${LAB_DEVICE_PIN:-}"

mkdir -p "$OUT"
log() { echo "[lab-ab] $*" | tee -a "$OUT/run.log"; }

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

snap_ports() {
  adb -s "$DEV" shell 'ss -tln 2>/dev/null | grep -E ":400[0-9]|:18765" || netstat -tln 2>/dev/null | grep 400' \
    >"$OUT/ports-$1.txt" 2>&1 || true
}

capture_logcat() {
  local tag="$1"
  adb -s "$DEV" logcat -d -t 1200 >"$OUT/logcat-$tag.txt" 2>&1 || true
  rg -i 'sas_|signChallenge|SecurityModule|createSecurityContext|CarAccessory|400[4-8]|BMWTouchCommand|sas_certificate|SecurityAccess|libaudio' \
    "$OUT/logcat-$tag.txt" 2>/dev/null | tail -120 >"$OUT/logcat-$tag-sas-filter.txt" || true
  rg 'AaidriveLabRemoting|AaidriveSasWire|rhmi_|am_create|am_register|av_connection|frame_sent' \
    "$OUT/logcat-$tag.txt" 2>/dev/null | tail -200 >"$OUT/logcat-$tag-lab-filter.txt" || true
}

install_lab_apks() {
  local aaidrive="${HOME}/idrive-lab/dist/AAIdrive-labdbg-debug.apk"
  local idrive="${HOME}/idrive-lab/dist/iDriveLab-debug.apk"
  if [[ -f "$aaidrive" ]]; then
    adb -s "$DEV" install -r "$aaidrive" | tee -a "$OUT/run.log" || log "WARN: AAIdrive install failed"
  fi
  if [[ -f "$idrive" ]]; then
    adb -s "$DEV" install -r "$idrive" | tee -a "$OUT/run.log" || log "WARN: iDriveLab install skipped (downgrade? use phone Update holen)"
  fi
}

pull_aaidrive_lab() {
  local suffix="$1"
  adb -s "$DEV" shell run-as me.hufman.androidautoidrive.labdbg ls -laR files/lab 2>/dev/null \
    >"$OUT/aaidrive-lab-ls-$suffix.txt" || true
  mkdir -p "$OUT/aaidrive-lab-$suffix"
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
    rhmi/capabilities-carprober.json
    rhmi/resources-index.jsonl
  )
  for rel in "${paths[@]}"; do
    local dest="$OUT/aaidrive-lab-$suffix/$rel"
    mkdir -p "$(dirname "$dest")"
    adb -s "$DEV" shell run-as me.hufman.androidautoidrive.labdbg cat "files/lab/$rel" 2>/dev/null \
      >"$dest" || true
  done
  adb -s "$DEV" shell run-as me.hufman.androidautoidrive.labdbg ls files/lab/rhmi 2>/dev/null \
    | tr -d '\r' | while read -r name; do
      [[ "$name" == resource-* ]] || continue
      adb -s "$DEV" shell run-as me.hufman.androidautoidrive.labdbg cat "files/lab/rhmi/$name" 2>/dev/null \
        >"$OUT/aaidrive-lab-$suffix/rhmi/$name" || true
    done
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

idrivelab_rfcomm_connect() {
  # myBMW holds RFCOMM ch6 when Connected is active — release SPP before iDriveLab direct RFCOMM.
  adb -s "$DEV" shell am force-stop de.bmw.connected.mobile20.row
  adb -s "$DEV" shell am force-stop me.hufman.androidautoidrive.labdbg
  sleep 1
  adb -s "$DEV" shell am start -n lab.idrive.console/.MainActivity
  sleep 2
  adb -s "$DEV" shell input swipe 540 900 540 1500 280
  sleep 0.5
  ui_dump "ui-idrive-pre-rfcomm"
  adb -s "$DEV" shell input swipe 540 1000 540 1600 350
  tap_text "$OUT/ui-idrive-pre-rfcomm.xml" "RFCOMM direkt" || adb -s "$DEV" shell input tap 261 1456
  sleep 1
  adb -s "$DEV" shell input swipe 540 1500 540 700 350
  sleep 0.5
  ui_dump "ui-idrive-link"
  tap_text "$OUT/ui-idrive-link.xml" "Gekoppelt" || adb -s "$DEV" shell input tap 210 1753
  sleep 2
  ui_dump "ui-idrive-devices"
  tap_text "$OUT/ui-idrive-devices.xml" "Kanal 6" || adb -s "$DEV" shell input tap 188 2106
  for _ in $(seq 1 8); do
    adb -s "$DEV" shell input keyevent KEYCODE_WAKEUP
    adb -s "$DEV" shell am start -n lab.idrive.console/.MainActivity >/dev/null 2>&1 || true
    sleep 2
  done
}

sas_bundle_sha() {
  adb -s "$DEV" shell run-as lab.idrive.console sha256sum files/secrets/sas-bundle.p7b 2>/dev/null \
    | awk '{print $1}' | tr -d '\r' || echo "n/a"
}

bundle_bytes() {
  adb -s "$DEV" shell run-as lab.idrive.console wc -c files/secrets/sas-bundle.p7b 2>/dev/null \
    | awk '{print $1}' | tr -d '\r' || echo "0"
}

pull_idrive_session() {
  local suffix="$1"
  adb -s "$DEV" shell run-as lab.idrive.console ls -lt files/sessions/ 2>/dev/null | head -8 \
    >"$OUT/idrive-sessions-ls-$suffix.txt" || true
  local latest
  latest="$(adb -s "$DEV" shell run-as lab.idrive.console ls -1t files/sessions/ 2>/dev/null | head -1 | tr -d '\r')"
  if [[ -n "$latest" ]]; then
    adb -s "$DEV" shell run-as lab.idrive.console cat "files/sessions/${latest}/manifest.json" 2>/dev/null \
      >"$OUT/idrive-manifest-$suffix.json" || true
    adb -s "$DEV" shell run-as lab.idrive.console wc -c "files/sessions/${latest}/packets.bin" 2>/dev/null \
      >"$OUT/idrive-packets-size-$suffix.txt" || true
    adb -s "$DEV" shell run-as lab.idrive.console tail -60 "files/sessions/${latest}/events.jsonl" 2>/dev/null \
      >"$OUT/idrive-events-tail-$suffix.jsonl" || true
    echo "$latest" >"$OUT/idrive-session-id-$suffix.txt"
  fi
}

log "OUT=$OUT"
unlock
install_lab_apks
adb -s "$DEV" forward tcp:18765 tcp:18765 2>/dev/null || true
curl -sf http://127.0.0.1:18765/api/bt/rfcomm-probe \
  -H 'Content-Type: application/json' \
  -d '{"address":"00:1A:7D:DA:71:02","channel":6,"timeoutMs":12000}' \
  | tee "$OUT/agent-rfcomm-probe.json"
echo | tee -a "$OUT/run.log"

echo "sas_bundle_bytes=$(bundle_bytes)" | tee "$OUT/idrivelab-sas-material.txt"
echo "sas_bundle_sha256=$(sas_bundle_sha)" | tee -a "$OUT/idrivelab-sas-material.txt"

# --- Experiment A: AAIdrive ---
log "=== Experiment A: AAIdrive labdbg ==="
adb -s "$DEV" shell am force-stop lab.idrive.console
adb -s "$DEV" logcat -c
adb -s "$DEV" shell monkey -p de.bmw.connected.mobile20.row -c android.intent.category.LAUNCHER 1 >/dev/null 2>&1 || true
sleep 8
adb -s "$DEV" shell monkey -p me.hufman.androidautoidrive.labdbg -c android.intent.category.LAUNCHER 1 >/dev/null 2>&1 || true
sleep 6
snap_ports "aaidrive-idle"
ui_dump "ui-aaidrive-start"
sleep 25
snap_ports "aaidrive-after-wait"
capture_logcat "aaidrive"
pull_aaidrive_lab "a"
adb -s "$DEV" shell dumpsys package me.hufman.androidautoidrive.labdbg 2>/dev/null | head -3 >>"$OUT/aaidrive-package.txt" || true

# --- Experiment B: iDriveLab RFCOMM + Anmelden ---
log "=== Experiment B: iDriveLab (RFCOMM sim) ==="
adb -s "$DEV" logcat -c
idrivelab_rfcomm_connect
ui_dump "ui-idrive-before-auth"
tap_text "$OUT/ui-idrive-before-auth.xml" "Anmelden" || adb -s "$DEV" shell input tap 246 1228
sleep 35
snap_ports "idrivelab-after-auth"
capture_logcat "idrivelab"
ui_dump "ui-idrive-end"
pull_idrive_session "b"

journalctl --user -u idrivesim-web -S '5 min ago' --no-pager 2>/dev/null | tail -80 >"$OUT/idrivesim-journal-tail.txt" || true
log "Done. Artifacts: $OUT"