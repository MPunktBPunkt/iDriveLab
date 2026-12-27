#!/usr/bin/env bash
# 7T + Basic: open RHMI debug channel (Einstellungen), auth smoke on the lab host.
# Default transport SSH (7T desk has no VPN): phone opens reverse-forward to 192.168.178.187:18765.
# Stop lab.mobile.agent first — it also binds 127.0.0.1:18765 on the phone.
set -euo pipefail

ROOT="$(cd "$(dirname "$0")/.." && pwd)"
if [[ -f "$HOME/projects/mobile/android-lab/logs/adb-lab.env" ]]; then
  # shellcheck disable=SC1091
  source "$HOME/projects/mobile/android-lab/logs/adb-lab.env"
fi
SERIAL="${ADB_SERIAL:-e095fdd8}"
export ADB_SERIAL="$SERIAL"
# shellcheck source=scripts/lib/basic-ui-adb.sh
source "$ROOT/scripts/lib/basic-ui-adb.sh"
PACKAGE=lab.idrive.basic
ACTIVITY=lab.idrive.basic/.MainActivity
TRANSPORT="${RHMI_DEBUG_TRANSPORT:-SSH}"
MODE="${RHMI_DEBUG_MODE:-RPC}"
# Host port: SSH reverse-forward lands on 127.0.0.1:18765 on the research host.
PORT="${RHMI_DEBUG_PORT:-18765}"
ADB_REVERSE_PORT="${ADB_REVERSE_PORT:-}"
TOKEN_FILE="${RHMI_DEBUG_TOKEN_FILE:-$HOME/idrive-lab/tmp/basic-debug-token.txt}"

adb_cmd() { basic_ui_adb_cmd "$@"; }
unlock_phone() { basic_ui_unlock; }
ui_dump() { basic_ui_dump; }
tap_text() { basic_ui_tap_text "$1"; }
tap_contains() { basic_ui_tap_contains "$1"; }

if ! adb_cmd get-state >/dev/null 2>&1; then
  echo "adb: device $SERIAL not ready" >&2
  exit 1
fi

adb_cmd shell am force-stop lab.mobile.agent 2>/dev/null || true
adb_cmd shell pm disable-user --user 0 lab.mobile.agent 2>/dev/null || true
if [[ -n "$ADB_REVERSE_PORT" ]]; then
  adb_cmd reverse "tcp:${ADB_REVERSE_PORT}" tcp:18765 2>/dev/null || true
  PORT="$ADB_REVERSE_PORT"
fi

adb_cmd logcat -c 2>/dev/null || true
adb_cmd shell am force-stop "$PACKAGE" 2>/dev/null || true
unlock_phone
adb_cmd shell am start -n "$ACTIVITY" >/dev/null
sleep 2

# Drawer → Fahrt (ensure hamburger) → Einstellungen
if ! basic_ui_drawer_pick "Fahrt"; then
  basic_ui_open_drawer
fi
sleep 0.5
basic_ui_open_drawer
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

# Reset stuck listener (EADDRINUSE if lab.mobile.agent or prior session held :18765).
ui_dump
read -r x y < <(tap_text "Debug-Kanal schließen" || echo "")
if [[ -n "${x:-}" ]]; then
  adb_cmd shell input tap "$x" "$y"
  sleep 2
fi

TOKEN=""
for attempt in 1 2 3; do
  ui_dump
  read -r x y < <(tap_text "Debug-Kanal öffnen" || echo "")
  if [[ -n "${x:-}" ]]; then
    adb_cmd shell input tap "$x" "$y"
  else
  read -r x y < <(tap_contains "Kanal öffnen" || echo "")
    [[ -n "${x:-}" ]] && adb_cmd shell input tap "$x" "$y"
  fi
  sleep 5
  TOKEN="$(adb_cmd logcat -d RhmiDebugChannel:I RhmiDebugChannel:W 2>/dev/null | sed -n 's/.*lab token (logcat only, do not forward): //p' | tail -1)"
  [[ -n "$TOKEN" ]] && break
  if exec 3<>"/dev/tcp/127.0.0.1/${PORT}" 2>/dev/null; then
    read -r hello <&3 || true
    if [[ "$hello" == *'"tokenRequired":false'* ]]; then
      TOKEN="-"
      exec 3<&-
      exec 3>&-
      break
    fi
    exec 3<&-
    exec 3>&-
  fi
  echo "Debug channel attempt $attempt: waiting for channel (token or open auth)…" >&2
  sleep 2
done
if [[ -z "$TOKEN" ]]; then
  echo "No debug channel; open RPC+${TRANSPORT} in Einstellungen (SSH needs saved lab password on phone)" >&2
  adb_cmd logcat -d -s RhmiDebugChannel:I RhmiDebugChannel:W | tail -15
  exit 3
fi
mkdir -p "$(dirname "$TOKEN_FILE")"
chmod 700 "$(dirname "$TOKEN_FILE")" 2>/dev/null || true
printf '%s' "$TOKEN" >"$TOKEN_FILE"
chmod 600 "$TOKEN_FILE" 2>/dev/null || true
echo "Token file: $TOKEN_FILE"
if [[ "$TOKEN" == "-" ]]; then
  echo "Token auth off — use \"-\" in rhmi-debug-cmd.sh (127.0.0.1:${PORT}, transport=${TRANSPORT})"
else
  echo "Token prefix: ${TOKEN:0:8}… (host 127.0.0.1:${PORT}, transport=${TRANSPORT})"
fi
if [[ -n "$ADB_REVERSE_PORT" ]]; then
  adb_cmd reverse "tcp:${ADB_REVERSE_PORT}" tcp:18765 2>/dev/null || true
  PORT="$ADB_REVERSE_PORT"
  echo "adb reverse active → connect host 127.0.0.1:${PORT}"
fi

if [[ "${RHMI_DEBUG_QUICK:-}" == "1" ]]; then
  echo "Debug channel ready (RHMI_DEBUG_QUICK=1, skip host smoke)"
  exit 0
fi
exec 3<>"/dev/tcp/127.0.0.1/${PORT}"
read -r hello <&3
echo "← $hello"
if [[ "$hello" == *'"tokenRequired":false'* ]]; then
  read -r auth <&3
  echo "← $auth"
elif [[ "$TOKEN" != "-" ]]; then
  printf '%s\n' "{\"protocol\":1,\"type\":\"debug_auth\",\"token\":\"$TOKEN\"}" >&3
  read -r auth <&3
  echo "← $auth"
fi
echo "Waiting 12s for rhmi_event lines…"
timeout 12 bash -c "while read -r line <&3; do echo \"← \$line\"; done" || true
echo "Debug channel smoke OK"