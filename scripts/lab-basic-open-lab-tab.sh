#!/usr/bin/env bash
# Open iDrive Basic drawer tab LAB (debug APK). Requires ADB_SERIAL.
set -euo pipefail
ROOT="$(cd "$(dirname "$0")/.." && pwd)"
# shellcheck source=scripts/lib/basic-ui-adb.sh
source "$ROOT/scripts/lib/basic-ui-adb.sh"

SERIAL="${ADB_SERIAL:-e095fdd8}"
export ADB_SERIAL="$SERIAL"
PACKAGE=lab.idrive.basic
ACTIVITY=lab.idrive.basic/.MainActivity

basic_ui_adb_cmd shell am force-stop "$PACKAGE" 2>/dev/null || true
sleep 0.5
basic_ui_unlock
basic_ui_adb_cmd shell am start -n "$ACTIVITY" >/dev/null
sleep 2

if basic_ui_drawer_pick "LAB"; then
  echo "LAB tab open"
  exit 0
fi
echo "Could not open LAB tab from drawer" >&2
exit 2