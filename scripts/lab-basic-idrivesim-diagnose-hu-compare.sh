#!/usr/bin/env bash
# iDrive Basic (dist APK) vs iDriveSim: RHMI smoke, debug diagnose RPC, HU golden diff.
# Writes ~/idrive-lab/inbox/basic-verify/diagnose-hu-compare-<ts>/
set -euo pipefail

ROOT="$(cd "$(dirname "$0")/.." && pwd)"
SIM_ROOT="${IDRIVESIM_ROOT:-$HOME/projects/idrivesim}"
STAMP="$(date -u +%Y%m%dT%H%M%SZ)"
OUT="${BASIC_DIAG_HU_OUT:-$HOME/idrive-lab/inbox/basic-verify/diagnose-hu-compare-$STAMP}"
APK="${BASIC_APK:-$HOME/idrive-lab/dist/iDriveBasic-debug.apk}"
PROFILE="${BASIC_RHMI_PROFILE:-id5-basic-lab}"
mkdir -p "$OUT"

if [[ -f "$HOME/projects/mobile/android-lab/logs/adb-lab.env" ]]; then
  # shellcheck disable=SC1091
  source "$HOME/projects/mobile/android-lab/logs/adb-lab.env"
fi
SERIAL="${ADB_SERIAL:-}"

adb_cmd() {
  if [[ -n "$SERIAL" ]]; then adb -s "$SERIAL" "$@"
  else adb "$@"
  fi
}

{
  echo "stamp=$STAMP"
  echo "apk=$APK"
  echo "profile=$PROFILE"
  [[ -f "$APK" ]] && unzip -p "$APK" META-INF/com/android/build/gradle/app-metadata.properties 2>/dev/null || true
  [[ -f "${APK%.apk}-version.txt" ]] && cat "${APK%.apk}-version.txt" || true
} >"$OUT/meta.txt"

python3 "$ROOT/scripts/lib/compare-basic-hu-sim.py" --out "$OUT/desk-hu-sim-diff.json" --report "$OUT/desk-hu-sim-diff.md"

PHONE_OK=0
if adb_cmd get-state >/dev/null 2>&1; then
  PHONE_OK=1
  "$SIM_ROOT/scripts/adb-tunnel-reverse.sh" 2>&1 | tee "$OUT/adb-reverse.log" || {
    for p in 4004 4005 4006 4007 4008; do adb_cmd reverse "tcp:$p" "tcp:$p"; done
  }
fi

if [[ "$PHONE_OK" == 1 ]]; then
  BASIC_RHMI_PROFILE="$PROFILE" BASIC_VERIFY_OUT="$(dirname "$OUT")" \
    "$ROOT/scripts/lab-basic-idrivesim-rhmi-menu.sh" 2>&1 | tee "$OUT/rhmi-menu.log" || true

  TOKEN="${RHMI_DEBUG_TOKEN:-}"
  if [[ -z "$TOKEN" && -f "$HOME/idrive-lab/tmp/basic-debug-token.txt" ]]; then
    TOKEN=$(tr -d '\n' <"$HOME/idrive-lab/tmp/basic-debug-token.txt")
  fi
  if [[ -n "$TOKEN" ]]; then
    HOST="${RHMI_DEBUG_HOST:-127.0.0.1}"
    PORT="${RHMI_DEBUG_PORT:-18765}"
    export RHMI_DEBUG_TOKEN="$TOKEN" RHMI_DEBUG_HOST="$HOST" RHMI_DEBUG_PORT="$PORT"
    BASIC_DEBUG_PROBE_OUT="$OUT/debug-probes" \
      "$ROOT/scripts/rhmi-debug-remote-lab.sh" "$HOST" "$TOKEN" 2>&1 | tee "$OUT/debug-remote-lab.log" || true
  else
    echo "SKIP debug RPC: no RHMI_DEBUG_TOKEN (open Debug-Kanal on phone or set token file)" | tee "$OUT/debug-remote-lab.log"
  fi

  adb_cmd logcat -d -t 400 ConnectionDiag 2>/dev/null | tee "$OUT/connection-diag-tail.log" || true
else
  echo "SKIP phone leg: no adb device (set ADB_SERIAL / connect WLAN USB)" | tee "$OUT/phone-skipped.txt"
fi

curl -sS "http://127.0.0.1:38304/api/state" >"$OUT/idrivesim-state.json" 2>/dev/null || echo '{}' >"$OUT/idrivesim-state.json"
curl -sS "http://127.0.0.1:38304/api/rhmi/live-frame" >"$OUT/idrivesim-live-frame.json" 2>/dev/null || true

python3 "$ROOT/scripts/lib/compare-basic-hu-sim.py" \
  --out "$OUT/hu-sim-diff.json" \
  --report "$OUT/REPORT.md" \
  --diagnose-dir "$OUT/debug-probes" \
  --sim-state "$OUT/idrivesim-state.json" \
  --phone-log "$OUT/connection-diag-tail.log" \
  --rhmi-menu-log "$OUT/rhmi-menu.log"

echo "DONE out=$OUT"
echo "Report: $OUT/REPORT.md"