#!/usr/bin/env bash
# iDrive Basic 0.2.5 — Abnahme E8→E13 am 7T gegen iDriveSim (TCP-Etch, kein F20).
set -euo pipefail

ROOT="$(cd "$(dirname "$0")/.." && pwd)"
SERIAL="${ADB_SERIAL:-}"
: "${LAB_DEVICE_PIN:?Set LAB_DEVICE_PIN in der Umgebung (kein Vorgabewert im Repo)}"
LAB_PIN="$LAB_DEVICE_PIN"
AUTH_WAIT_SEC="${AUTH_WAIT_SEC:-90}"
READY_WAIT_SEC="${READY_WAIT_SEC:-90}"
SIM_BASE="${IDRIVESIM_URL:-http://127.0.0.1:38304}"
APK="${BASIC_APK:-$ROOT/app-basic/build/outputs/apk/debug/app-basic-debug.apk}"
PACKAGE=lab.idrive.basic
ACTIVITY=lab.idrive.basic/.MainActivity
APP_SOURCE_ID=app.lab-idrive-basic
LOG_TAG='ConnectionDiag|MyBmwTunnelSas|CarService|TunnelLoop'
OUT="${BASIC_VERIFY_OUT:-$HOME/idrive-lab/inbox/basic-verify}"
TS=$(date -u +%Y%m%dT%H%M%SZ)
RUN_DIR="$OUT/accept-025-$TS"
UI_DIR="$RUN_DIR/ui"
mkdir -p "$RUN_DIR" "$UI_DIR"
MAIN_LOG="$RUN_DIR/accept.log"
PHONE_LOG="$RUN_DIR/logcat-after-ready.txt"
SIM_SNAP="$RUN_DIR/sim-snapshots.jsonl"
exec > >(tee -a "$MAIN_LOG") 2>&1

adb_cmd() {
  if [[ -n "$SERIAL" ]]; then adb -s "$SERIAL" "$@"
  else adb "$@"
  fi
}

sim_cmd() {
  local action="$1"
  curl -fsS -X POST "$SIM_BASE/api/commands" \
    -H 'Content-Type: application/json' \
    -d "{\"Action\":\"$action\"}" >>"$SIM_SNAP" 2>/dev/null || echo "{\"error\":\"$action\"}" >>"$SIM_SNAP"
  echo >>"$SIM_SNAP"
}

sim_state() { curl -fsS "$SIM_BASE/api/state"; }
sim_preview() { curl -fsS "$SIM_BASE/api/rhmi/preview-model"; }
sim_diag() { curl -fsS "$SIM_BASE/api/diagnostics" | tail -c 120000; }

snap() {
  local tag="$1"
  {
    echo "{\"tag\":\"$tag\",\"ts\":\"$(date -u +%Y-%m-%dT%H:%M:%SZ)\"}"
    sim_state | jq -c '{phone: .media.phoneSession, selected: .navigation.selectedItemId, screen: .navigation.currentScreenId, labels: [.media.sources[].label]}'
    sim_preview | jq -c '{status: .status, registered: .registered, apps: .apps}' 2>/dev/null || echo '{"preview":"missing"}'
  } >>"$SIM_SNAP"
}

select_media_source() {
  local target="$1"
  local i sel
  for i in $(seq 1 40); do
    sel=$(sim_state | jq -r '.navigation.selectedItemId // empty')
    if [[ "$sel" == "$target" ]]; then
      echo "selected $target after $i steps"
      return 0
    fi
    sim_cmd RotateClockwise
    sleep 0.15
  done
  echo "FAIL: could not select $target (last=$sel)" >&2
  return 1
}

wait_for_source() {
  local id="$1" deadline=$((SECONDS + READY_WAIT_SEC))
  until sim_state | jq -e --arg id "$id" '.media.sources[] | select(.id==$id)' >/dev/null; do
    if (( SECONDS >= deadline )); then
      echo "FAIL: sim never listed $id" >&2
      sim_state | jq '.media.sources' >&2 || true
      return 1
    fi
    sleep 2
  done
  echo "sim lists $id"
}

echo "=== accept 0.2.5 $TS serial=${SERIAL:-default} sim=$SIM_BASE ==="

for p in 4004 4005 4006 4007 4008; do
  if ! ss -tln | grep -q "127.0.0.1:$p "; then
    echo "missing TCP Etch listener 127.0.0.1:$p" >&2
    exit 1
  fi
done

adb_cmd get-state >/dev/null
"$ROOT/../idrivesim/scripts/adb-tunnel-reverse.sh" 2>/dev/null || {
  for p in 4004 4005 4006 4007 4008; do adb_cmd reverse "tcp:$p" "tcp:$p"; done
}

[[ -f "$APK" ]] || { echo "missing APK $APK" >&2; exit 1; }
mkdir -p "$HOME/idrive-lab/dist"
cp -f "$APK" "$HOME/idrive-lab/dist/iDriveBasic-debug.apk"

# --- Phone: AUTHENTICATED + basic-minimal + rhmi/ready (proven UIAutomator script; installs APK) ---
export ADB_SERIAL="$SERIAL" BASIC_APK="$APK" AUTH_WAIT_SEC LAB_DEVICE_PIN="$LAB_PIN"
if ! bash "$ROOT/scripts/lab-basic-idrivesim-rhmi-menu.sh"; then
  echo "FAIL: phone bootstrap (AUTHENTICATED / rhmi/ready)" >&2
  exit 1
fi
adb_cmd logcat -c

snap after_ready
wait_for_source "$APP_SOURCE_ID"

# --- Sim HU: Menütipp → am_onAppEvent → phone rhmi_triggerEvent / rhmi_setData ---
adb_cmd logcat -c
sim_cmd RotateCounterClockwise
sim_cmd RotateCounterClockwise
select_media_source "$APP_SOURCE_ID"
snap before_press
sim_cmd Press
sleep 2
snap after_press

adb_cmd logcat -d >"$PHONE_LOG" || true

# Optional E13: second OK on phone-app screen may emit rhmi_onActionEvent
sim_cmd Press
sleep 1.5
snap after_second_press
adb_cmd logcat -d >>"$PHONE_LOG" || true

echo "--- ConnectionDiag (acceptance) ---"
grep ConnectionDiag "$PHONE_LOG" | grep -E 'am/|rhmi/' | tail -60 || true

echo "--- Sim diagnostics tail ---"
sim_diag | jq '[.[] | select(.EventType|test("phone|bt|rhmi|am";"i"))] | .[-15:]' >"$RUN_DIR/sim-diag-tail.json" 2>/dev/null || true
cat "$RUN_DIR/sim-diag-tail.json" || true

# --- Verdict helpers ---
E10=$(grep -cE 'rhmi/open.*rhmi_triggerEvent|step=rhmi_triggerEvent' "$PHONE_LOG" 2>/dev/null || true)
E11=$(grep -cE 'rhmi/open.*rhmi_setData|step=rhmi_setData' "$PHONE_LOG" 2>/dev/null || true)
E10=${E10:-0}
E11=${E11:-0}
if grep -q 'am/app_event' "$PHONE_LOG"; then AM_EVT=1; else AM_EVT=0; fi
if grep -q 'rhmi/action' "$PHONE_LOG"; then ACT=1; else ACT=0; fi
if grep -q 'rhmi/ack_sent.*success=true' "$PHONE_LOG"; then ACK=1; else ACK=0; fi

PREVIEW_OK=$(sim_preview | jq -e '[.apps[]?.states[]?.components[]? | select(.text|test("iDrive Basic";"i"))] | length > 0' >/dev/null && echo 1 || echo 0)

echo "VERDICT am_app_event=$AM_EVT trigger_log=$E10 setdata_log=$E11 preview_text=$PREVIEW_OK action=$ACT ack=$ACK"
echo "artifacts: $RUN_DIR"
if [[ "$AM_EVT" -eq 1 && "$E10" -ge 1 && "$E11" -ge 1 && "$PREVIEW_OK" -eq 1 ]]; then
  echo "PASS: E10–E12 chain (E13 action=$ACT ack=$ACK)"
  exit 0
fi
echo "FAIL or partial — inspect $RUN_DIR" >&2
exit 2