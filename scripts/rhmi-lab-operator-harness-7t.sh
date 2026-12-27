#!/usr/bin/env bash
# 7T end-to-end: debug channel + LAB tab + acceptance harness (single TCP session + UI taps).
set -euo pipefail
ROOT="$(cd "$(dirname "$0")/.." && pwd)"

if [[ -f "$HOME/projects/mobile/android-lab/logs/adb-lab.env" ]]; then
  # shellcheck disable=SC1091
  source "$HOME/projects/mobile/android-lab/logs/adb-lab.env"
fi
export ADB_SERIAL="${ADB_SERIAL:-e095fdd8}"
export ADB_REVERSE_PORT="${ADB_REVERSE_PORT:-18765}"
export RHMI_DEBUG_TOKEN_FILE="${RHMI_DEBUG_TOKEN_FILE:-$HOME/idrive-lab/tmp/basic-debug-token.txt}"
export RHMI_DEBUG_QUICK=1

HOST="${1:-127.0.0.1}"
PORT="${RHMI_DEBUG_PORT:-$ADB_REVERSE_PORT}"

adb -s "$ADB_SERIAL" shell am force-stop lab.mobile.agent 2>/dev/null || true
adb -s "$ADB_SERIAL" shell pm disable-user --user 0 lab.mobile.agent 2>/dev/null || true
adb -s "$ADB_SERIAL" reverse "tcp:${ADB_REVERSE_PORT}" tcp:18765 2>/dev/null || true

CHANNEL_LOG="${RHMI_DEBUG_CHANNEL_LOG:-/tmp/basic-debug-channel.log}"
echo "=== Open debug channel (RPC+SSH) ==="
if ! "$ROOT/scripts/lab-basic-rhmi-debug-channel.sh" >"$CHANNEL_LOG" 2>&1; then
  tail -20 "$CHANNEL_LOG" >&2 || true
  if [[ ! -f "$RHMI_DEBUG_TOKEN_FILE" ]]; then
    echo "Debug channel failed; using token '-' (auth off)" >&2
    export RHMI_DEBUG_TOKEN="-"
  else
    export RHMI_DEBUG_TOKEN="$(cat "$RHMI_DEBUG_TOKEN_FILE")"
  fi
else
  grep -E 'Token (file|prefix)|Debug channel ready|tokenRequired' "$CHANNEL_LOG" || true
  if [[ -f "$RHMI_DEBUG_TOKEN_FILE" ]]; then
    export RHMI_DEBUG_TOKEN="$(cat "$RHMI_DEBUG_TOKEN_FILE")"
  else
    export RHMI_DEBUG_TOKEN="-"
  fi
fi

if [[ -z "${RHMI_DEBUG_TOKEN:-}" ]]; then
  export RHMI_DEBUG_TOKEN="-"
fi

echo "=== Open LAB tab ==="
"$ROOT/scripts/lab-basic-open-lab-tab.sh"

export PYTHONPATH="$ROOT"
exec python3 -m tools.rhmi_lab.harness_7t \
  --host "$HOST" \
  --port "$PORT" \
  --token "$RHMI_DEBUG_TOKEN" \
  --adb "$ADB_SERIAL"