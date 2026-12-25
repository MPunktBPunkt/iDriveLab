#!/usr/bin/env bash
# M5 — 7T + iDriveSim smoke after sim deploy (Pfad B / myBMW tunnel).
# Prerequisite: idrivesim-web with IDRIVESIM_TCP_ETCH_TUNNEL=1, dist APK, adb device.
set -euo pipefail

ROOT="$(cd "$(dirname "$0")/.." && pwd)"
SIM_ROOT="${IDRIVESIM_ROOT:-$HOME/projects/idrivesim}"
STAMP="$(date -u +%Y%m%dT%H%MZ)"
LOG_DIR="${LAB_INBOX:-$HOME/idrive-lab/inbox/basic-verify}/m5-parity-$STAMP"
mkdir -p "$LOG_DIR"

exec 1> >(tee -a "$LOG_DIR/console.log") 2>&1

echo "== M5 parity run $STAMP =="
echo "log_dir=$LOG_DIR"

if [[ -x "$SIM_ROOT/scripts/deploy-and-verify-basic-parity.sh" ]]; then
  "$SIM_ROOT/scripts/deploy-and-verify-basic-parity.sh" | tee "$LOG_DIR/idrivesim-desk.log"
else
  echo "missing $SIM_ROOT/scripts/deploy-and-verify-basic-parity.sh" >&2
  exit 1
fi

if ! adb get-state >/dev/null 2>&1; then
  echo "SKIP phone: no adb device (desk-only M5)" >&2
  echo "DONE desk-only — archiviert unter $LOG_DIR" >&2
  exit 0
fi

"$ROOT/scripts/lab-basic-idrivesim-verify.sh" | tee "$LOG_DIR/verify.log"
BASIC_RHMI_PROFILE="${BASIC_RHMI_PROFILE:-id5-spotify-basic-rhmi}" \
  "$ROOT/scripts/lab-basic-idrivesim-rhmi-menu.sh" | tee "$LOG_DIR/rhmi-menu-default.log"

BASIC_RHMI_PROFILE=basic-minimal \
  "$ROOT/scripts/lab-basic-idrivesim-rhmi-menu.sh" | tee "$LOG_DIR/rhmi-menu-minimal.log"

echo "PASS M5 — logs: $LOG_DIR"