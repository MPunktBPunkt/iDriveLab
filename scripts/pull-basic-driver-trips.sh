#!/usr/bin/env bash
# Fetch lab.idrive.basic Fahrerprofil trips.json (ADB run-as or RHMI debug lab_driver_trips_dump).
set -euo pipefail
ROOT="$(cd "$(dirname "$0")/.." && pwd)"
OUT="${1:-$HOME/idrive-lab/inbox/basic-driver-trips/trips.json}"
TOKEN="${RHMI_DEBUG_TOKEN:--}"
ADB_SERIAL="${ADB_SERIAL:-}"

mkdir -p "$(dirname "$OUT")"

pull_adb() {
  local serial="$1"
  adb -s "$serial" shell "run-as lab.idrive.basic cat files/driver-profile/trips.json" >"$OUT"
}

if [[ -n "$ADB_SERIAL" ]]; then
  pull_adb "$ADB_SERIAL"
  echo "Wrote $OUT (adb $ADB_SERIAL)"
  exit 0
fi

while read -r serial _; do
  [[ "$serial" == "List" || "$serial" == *":"* && "$serial" != offline* ]] || continue
  if adb -s "$serial" get-state 2>/dev/null | grep -q device; then
    pull_adb "$serial"
    echo "Wrote $OUT (adb $serial)"
    exit 0
  fi
done < <(adb devices 2>/dev/null)

if [[ -z "${RHMI_DEBUG_HOST:-}" ]]; then
  echo "No ADB device: set RHMI_DEBUG_HOST (lab phone IP) for RHMI debug pull" >&2
  exit 1
fi
if [[ ! -x "$ROOT/scripts/rhmi-debug-cmd.sh" ]]; then
  echo "No ADB device and rhmi-debug-cmd.sh missing" >&2
  exit 1
fi

RAW="$("$ROOT/scripts/rhmi-debug-cmd.sh" "$RHMI_DEBUG_HOST" "$TOKEN" lab_driver_trips_dump 2>/dev/null | tail -1)"
export TRIPS_DEBUG_LINE="$RAW"
python3 - "$OUT" <<'PY'
import json, os, sys
out_path = sys.argv[1]
raw = os.environ.get("TRIPS_DEBUG_LINE", "")
if not raw.strip():
    raise SystemExit("empty debug response")
line = json.loads(raw)
if line.get("type") != "debug_result" or not line.get("ok"):
    raise SystemExit(f"debug failed: {line}")
data = line.get("data") or {}
trips_json = data.get("tripsJson")
if not trips_json:
    raise SystemExit("tripsJson missing (phone APK needs lab_driver_trips_dump)")
with open(out_path, "w", encoding="utf-8") as f:
    f.write(trips_json if trips_json.endswith("\n") else trips_json + "\n")
print(f"Wrote {out_path} ({data.get('tripCount', '?')} trips via debug)")
PY