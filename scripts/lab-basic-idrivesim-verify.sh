#!/usr/bin/env bash
# Verify iDrive Basic against iDriveSim myBMW-tunnel lab path (Pfad B):
# Host: IDRIVESIM_TCP_ETCH_TUNNEL=1 on 127.0.0.1:4004-4008 (idrivesim-web user unit).
# Phone: adb reverse → same ports; Basic opens 127.0.0.1 like myBMW CarProber.
set -euo pipefail

ROOT="$(cd "$(dirname "$0")/.." && pwd)"
SERIAL="${ADB_SERIAL:-}"
APK="${BASIC_APK:-$HOME/idrive-lab/dist/iDriveBasic-debug.apk}"
PACKAGE=lab.idrive.basic
ACTIVITY=lab.idrive.basic/.MainActivity
LOG_TAG='BasicDiag|ConnectionDiag|MyBmwTunnelSas|CarService|TunnelLoop'
WAIT_SEC="${WAIT_SEC:-45}"

adb_cmd() {
  if [[ -n "$SERIAL" ]]; then adb -s "$SERIAL" "$@"
  else adb "$@"
  fi
}

for p in 4004 4005 4006 4007 4008; do
  if ! ss -tln | grep -q "127.0.0.1:$p "; then
    echo "missing TCP Etch listener on host 127.0.0.1:$p (idrivesim-web + IDRIVESIM_TCP_ETCH_TUNNEL=1?)" >&2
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

if [[ ! -f "$APK" ]]; then
  echo "APK missing: $APK" >&2
  exit 1
fi

adb_cmd install -r "$APK"
adb_cmd shell am force-stop "$PACKAGE"
adb_cmd logcat -c
adb_cmd shell am start -n "$ACTIVITY"

echo "Waiting ${WAIT_SEC}s for connection (myBMW must be installed; sim SAS policy off)…"
sleep "$WAIT_SEC"

echo "--- logcat (filtered) ---"
adb_cmd logcat -d | grep -E "$LOG_TAG" | tail -40 || true

echo "--- UI dump (connection strings) ---"
adb_cmd shell uiautomator dump /sdcard/basic-ui.xml >/dev/null 2>&1 || true
adb_cmd shell cat /sdcard/basic-ui.xml 2>/dev/null | tr '>' '>\n' | grep -E 'Authentifiziert|Tunnel verbunden|Nicht angemeldet|Warte' | head -10 || true

echo "Done. Expect: Authentifiziert + CDS placeholders on sim when SAS + tunnel OK."