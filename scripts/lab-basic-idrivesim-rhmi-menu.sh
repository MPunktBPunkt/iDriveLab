#!/usr/bin/env bash
# 7T + iDriveSim (lab profile): Basic Tab Menü → basic-minimal → expect rhmi/ready after setResource OK.
# Sim must accept Basic DESCRIPTION (idrivesim BasicRhmiParityTests / RhmiPartnerDigests).
set -euo pipefail

ROOT="$(cd "$(dirname "$0")/.." && pwd)"
SERIAL="${ADB_SERIAL:-}"
PROMPT_SEC="${PROMPT_SEC:-75}"
AUTH_WAIT_SEC="${AUTH_WAIT_SEC:-35}"
PACKAGE=lab.idrive.basic
ACTIVITY=lab.idrive.basic/.MainActivity
LOG_TAG='ConnectionDiag|MyBmwTunnelSas|CarService|TunnelLoop'

adb_cmd() {
  if [[ -n "$SERIAL" ]]; then adb -s "$SERIAL" "$@"
  else adb "$@"
  fi
}

for p in 4004 4005 4006 4007 4008; do
  if ! ss -tln | grep -q "127.0.0.1:$p "; then
    echo "missing TCP Etch listener on 127.0.0.1:$p" >&2
    exit 1
  fi
done

if ! adb_cmd get-state >/dev/null 2>&1; then
  echo "adb: no device (set ADB_SERIAL)" >&2
  exit 1
fi

"$ROOT/../idrivesim/scripts/adb-tunnel-reverse.sh" 2>/dev/null || {
  for p in 4004 4005 4006 4007 4008; do
    adb_cmd reverse "tcp:$p" "tcp:$p"
  done
}

adb_cmd shell input keyevent WAKEUP >/dev/null 2>&1 || true
adb_cmd shell wm dismiss-keyguard >/dev/null 2>&1 || true
adb_cmd shell am force-stop "$PACKAGE"
adb_cmd logcat -c
adb_cmd shell am start -n "$ACTIVITY"

echo "Waiting ${AUTH_WAIT_SEC}s for AUTHENTICATED…"
sleep "$AUTH_WAIT_SEC"

if ! adb_cmd logcat -d | grep -E 'ConnectionDiag' | grep -q 'state/AUTHENTICATED'; then
  echo "FAIL: no AUTHENTICATED in ConnectionDiag (unlock phone, myBMW installed?)" >&2
  adb_cmd logcat -d | grep -E "$LOG_TAG" | tail -25 >&2 || true
  exit 1
fi

adb_cmd logcat -c
cat <<EOF

>>> Manual (next ${PROMPT_SEC}s):
    1. Drawer → Tab „Menü“
    2. Profil „Basic minimal (DESCRIPTION)“
    3. „Menüeintrag anmelden“
    Sim (lab): expect rhmi/ready — F20 would stay rhmi/failed.

EOF
sleep "$PROMPT_SEC"

OUT="$(adb_cmd logcat -d)"
echo "--- ConnectionDiag (rhmi/am) ---"
echo "$OUT" | grep 'ConnectionDiag' | grep -E 'rhmi/|am/' | tail -30 || true

if echo "$OUT" | grep -q 'ConnectionDiag.*rhmi/ready'; then
  echo "PASS: rhmi/ready (Sim accepted Basic minimal DESCRIPTION)"
  exit 0
fi
if echo "$OUT" | grep -q 'ConnectionDiag.*rhmi/failed'; then
  echo "FAIL: rhmi/failed — on F20 expected without whitelist; on Sim check idrivesim-web + lab profile" >&2
  exit 1
fi
echo "INCONCLUSIVE: no rhmi/ready or rhmi/failed — repeat with longer PROMPT_SEC or complete UI steps" >&2
exit 2