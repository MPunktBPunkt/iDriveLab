#!/usr/bin/env bash
# 7T + iDriveSim: Basic Menü → profile → rhmi/ready (Sim tolerance, not F20 whitelist proof).
# Default profile id5-spotify-basic-rhmi (E22, 0.2.13+ phone menu). Override: BASIC_RHMI_PROFILE=basic-minimal|basic-vehicle
set -euo pipefail

ROOT="$(cd "$(dirname "$0")/.." && pwd)"
SERIAL="${ADB_SERIAL:-}"
: "${LAB_DEVICE_PIN:?Set LAB_DEVICE_PIN in der Umgebung (kein Vorgabewert im Repo)}"
LAB_PIN="$LAB_DEVICE_PIN"
AUTH_WAIT_SEC="${AUTH_WAIT_SEC:-45}"
APK="${BASIC_APK:-$HOME/idrive-lab/dist/iDriveBasic-debug.apk}"
PACKAGE=lab.idrive.basic
ACTIVITY=lab.idrive.basic/.MainActivity
LOG_TAG='ConnectionDiag|MyBmwTunnelSas|CarService|TunnelLoop'
OUT="${BASIC_VERIFY_OUT:-$HOME/idrive-lab/inbox/basic-verify}"
TS=$(date -u +%Y%m%dT%H%M%SZ)
UI_DIR="$OUT/ui-rhmi-$TS"
LOG="$OUT/basic-7t-rhmi-menu-$TS.log"
PROFILE="${BASIC_RHMI_PROFILE:-id5-spotify-basic-rhmi}"
case "$PROFILE" in
  basic-minimal) LABEL="Basic minimal (DESCRIPTION)" ;;
  basic-vehicle) LABEL="Basic · Fahrzeugdaten" ;;
  id5-spotify-basic-rhmi) LABEL="E22 Referenz · Spotify-SAS + lab.idrive.basic.rhmi (#34)" ;;
  id5-basic-lab) LABEL="ID5 RHMI Lab · Demo + Monitor (nicht E22)" ;;
  *) echo "Unknown lab profile: $PROFILE" >&2; exit 2 ;;
esac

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

mkdir -p "$OUT" "$UI_DIR"
exec > >(tee "$LOG") 2>&1

if [[ "$PROFILE" == basic-minimal ]]; then
  "$ROOT/../idrivesim/scripts/adb-tunnel-reverse.sh" 2>/dev/null || {
    for p in 4004 4005 4006 4007 4008; do
      adb_cmd reverse "tcp:$p" "tcp:$p"
    done
  }
fi

if [[ -f "$APK" ]]; then
  adb_cmd install -r "$APK"
fi

unlock_phone() {
  adb_cmd shell input keyevent KEYCODE_WAKEUP
  sleep 0.5
  adb_cmd shell input swipe 540 1800 540 800 280
  sleep 0.3
  adb_cmd shell input text "$LAB_PIN"
  adb_cmd shell input keyevent 66
  sleep 1
  adb_cmd shell cmd statusbar collapse 2>/dev/null || true
}

ui_dump() {
  adb_cmd shell uiautomator dump /sdcard/ui.xml >/dev/null 2>&1
  adb_cmd pull /sdcard/ui.xml "$UI_DIR/$1.xml" >/dev/null 2>&1 || true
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
    d = (n.attrib.get("content-desc") or "").strip()
    if t != want and d != want:
        continue
    m = re.match(r"\[(\d+),(\d+)\]\[(\d+),(\d+)\]", n.attrib.get("bounds", ""))
    if m:
        print((int(m[1]) + int(m[3])) // 2, (int(m[2]) + int(m[4])) // 2)
        break
PY
)" || return 1
  [[ -n "$xy" ]] || return 1
  read -r x y <<<"$xy"
  adb_cmd shell input tap "$x" "$y"
  echo "tap '$exact' @ $x,$y"
}

tap_contains() {
  local xml="$1" sub="$2"
  local xy
  xy="$(python3 - "$xml" "$sub" <<'PY'
import re, sys, xml.etree.ElementTree as ET
root = ET.parse(sys.argv[1]).getroot()
sub = sys.argv[2]
for n in root.iter("node"):
    t = (n.attrib.get("text") or "").strip()
    if sub not in t:
        continue
    m = re.match(r"\[(\d+),(\d+)\]\[(\d+),(\d+)\]", n.attrib.get("bounds", ""))
    if m:
        print((int(m[1]) + int(m[3])) // 2, (int(m[2]) + int(m[4])) // 2)
        break
PY
)" || return 1
  [[ -n "$xy" ]] || return 1
  read -r x y <<<"$xy"
  adb_cmd shell input tap "$x" "$y"
  echo "tap contains '$sub' @ $x,$y"
}

tap_register_button() {
  adb_cmd shell input swipe 540 2100 540 900 350
  sleep 0.6
  ui_dump scroll
  local xy
  xy="$(python3 - "$UI_DIR/scroll.xml" <<'PY'
import re, sys, xml.etree.ElementTree as ET
root = ET.parse(sys.argv[1]).getroot()
for n in root.iter("node"):
    t = (n.attrib.get("text") or "").strip()
    if t != "Menüeintrag anmelden":
        continue
    m = re.match(r"\[(\d+),(\d+)\]\[(\d+),(\d+)\]", n.attrib.get("bounds", ""))
    if m:
        print((int(m[1]) + int(m[3])) // 2, (int(m[2]) + int(m[4])) // 2)
        break
PY
)" || true
  if [[ -n "$xy" ]]; then
    read -r x y <<<"$xy"
    adb_cmd shell input tap "$x" "$y"
    echo "tap Menüeintrag anmelden @ $x,$y"
    return 0
  fi
  if [[ "$PROFILE" == basic-vehicle ]]; then
    echo "OPEN: registration button not visible" >&2
    exit 2
  fi
  adb_cmd shell input tap 540 1163
  echo "tap Menüeintrag anmelden @ 540,1163 (fallback)"
}

unlock_phone
adb_cmd shell am force-stop "$PACKAGE"
adb_cmd logcat -c
if [[ "$PROFILE" == basic-vehicle ]]; then
  # Explicit simulator-only process, isolated port and no stale reference selection.
  python3 "$ROOT/scripts/lab-basic-multimedia.py" --without-reference --serial "$SERIAL"
else
  adb_cmd shell am start -n "$ACTIVITY"
fi

echo "Waiting up to ${AUTH_WAIT_SEC}s for AUTHENTICATED…"
deadline=$((SECONDS + AUTH_WAIT_SEC))
until adb_cmd logcat -d | grep ConnectionDiag | grep -q 'state/AUTHENTICATED'; do
  if (( SECONDS >= deadline )); then
    echo "FAIL: no AUTHENTICATED" >&2
    adb_cmd logcat -d | grep -E "$LOG_TAG" | tail -25 >&2 || true
    exit 1
  fi
  sleep 2
done
echo "AUTHENTICATED"

adb_cmd logcat -c
ui_dump fahrt
tap_text "$UI_DIR/fahrt.xml" "Menü öffnen" || adb_cmd shell input tap 119 186
sleep 1
ui_dump drawer
tap_text "$UI_DIR/drawer.xml" "Menü" || adb_cmd shell input tap 220 696
sleep 1.2
ui_dump menu
if [[ "$PROFILE" == basic-vehicle ]] && ! grep -q 'Nur iDriveSim' "$UI_DIR/menu.xml"; then
  echo "OPEN: simulator-only launch not confirmed" >&2
  exit 2
fi
tap_contains "$UI_DIR/menu.xml" "E22 Referenz" ||
  tap_contains "$UI_DIR/menu.xml" "ID5 · lab.idrive.basic.rhmi" ||
  tap_contains "$UI_DIR/menu.xml" "Menü-Profil" ||
  tap_contains "$UI_DIR/menu.xml" "AM nur" ||
  tap_contains "$UI_DIR/menu.xml" "Basic minimal" ||
  tap_contains "$UI_DIR/menu.xml" "Basic · Fahrzeugdaten" ||
  { echo "FAIL: open Menü profile picker (see $UI_DIR/menu.xml)" >&2; exit 1; }
sleep 0.8
if adb_cmd shell uiautomator dump /sdcard/ui.xml >/dev/null 2>&1; then
  adb_cmd pull /sdcard/ui.xml "$UI_DIR/pre_register.xml" >/dev/null 2>&1 || true
  if grep -qF "$PROFILE" "$UI_DIR/pre_register.xml" 2>/dev/null; then
    echo "profile $PROFILE already selected — skip dropdown"
  else
    tap_contains "$UI_DIR/menu.xml" "E22 Referenz" ||
      tap_contains "$UI_DIR/menu.xml" "ID5 RHMI Lab" ||
      tap_contains "$UI_DIR/menu.xml" "Menü-Profil" ||
      tap_contains "$UI_DIR/menu.xml" "Basic minimal" ||
      adb_cmd shell input tap 540 2080
    sleep 0.8
    ui_dump dropdown
    tap_contains "$UI_DIR/dropdown.xml" "Demo + Monitor" ||
      tap_contains "$UI_DIR/dropdown.xml" "E22 Referenz" ||
      tap_contains "$UI_DIR/dropdown.xml" "Basic minimal" ||
      tap_contains "$UI_DIR/dropdown.xml" "$LABEL" ||
      { echo "FAIL: missing dropdown item $LABEL (see $UI_DIR/dropdown.xml)" >&2; exit 1; }
    sleep 0.8
  fi
fi
tap_register_button

echo "Waiting 15s for RHMI install…"
sleep 15

echo "--- ConnectionDiag (rhmi/am) ---"
adb_cmd logcat -d | grep ConnectionDiag | grep -E 'rhmi/|am/' | tail -40 || true

diag=$(adb_cmd logcat -d -s ConnectionDiag)
if [[ "$diag" == *"rhmi/bootstrap"*"profile=$PROFILE,"*"rhmi/ready"* ]]; then
  echo "PASS: rhmi/ready (Sim lab profile accepted $PROFILE)"
  if [[ "$PROFILE" == basic-vehicle ]]; then
    echo "E13 OPEN: verify action 101 and return path with lab-basic-idrivesim-accept-vehicle.py --help"
  fi
  echo "log=$LOG ui=$UI_DIR"
  exit 0
fi
if adb_cmd logcat -d | grep ConnectionDiag | grep -q 'rhmi/failed'; then
  echo "FAIL: rhmi/failed (expected on F20 without whitelist; on Sim rebuild/restart idrivesim-web)" >&2
  exit 1
fi
echo "INCONCLUSIVE: see $LOG and $UI_DIR" >&2
exit 2