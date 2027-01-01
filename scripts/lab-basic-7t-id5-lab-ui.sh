#!/usr/bin/env bash
# 7T smoke: install dist Basic, open Menü, select id5-basic-lab, assert Lab console UI (no crash).
set -euo pipefail
ROOT="$(cd "$(dirname "$0")/.." && pwd)"
MOBILE="${MOBILE_LAB_ROOT:-$HOME/projects/mobile}"
ADB_ENV="${MOBILE}/android-lab/logs/adb-lab.env"
# Normativ: projects/mobile — LAB-ADB-WORKFLOW.md, adb-lab-connect.sh
# shellcheck source=/dev/null
source "$ADB_ENV" 2>/dev/null || true
if ! adb devices 2>/dev/null | grep -qE 'e095fdd8[[:space:]]+device|192\.168\.178\.43:[0-9]+[[:space:]]+device'; then
  (cd "$MOBILE" && ./android-lab/scripts/adb-lab-connect.sh) || {
    echo "ADB fehlgeschlagen — siehe ${MOBILE}/android-lab/LAB-ADB-WORKFLOW.md" >&2
    echo "  WLAN: Drahtloses Debugging am 7T; dann: adb-lab-connect.sh --wlan-only" >&2
    echo "  USB: RSA-Dialog + Dateiübertragung; ggf. --sync-ct-usb" >&2
    exit 1
  }
  # shellcheck source=/dev/null
  source "$ADB_ENV"
fi
SERIAL="${ADB_SERIAL:-}"
: "${LAB_DEVICE_PIN:?Set LAB_DEVICE_PIN in der Umgebung (kein Vorgabewert im Repo)}"
LAB_PIN="$LAB_DEVICE_PIN"
APK="${BASIC_APK:-$HOME/idrive-lab/dist/iDriveBasic-debug.apk}"
PACKAGE=lab.idrive.basic
ACTIVITY=lab.idrive.basic/.MainActivity
OUT="${BASIC_VERIFY_OUT:-$HOME/idrive-lab/inbox/basic-verify}"
TS=$(date -u +%Y%m%dT%H%M%SZ)
UI_DIR="$OUT/ui-id5-lab-$TS"
LOG="$OUT/basic-7t-id5-lab-ui-$TS.log"

adb_cmd() {
  if [[ -n "$SERIAL" ]]; then adb -s "$SERIAL" "$@"
  else adb "$@"
  fi
}

mkdir -p "$OUT" "$UI_DIR"
exec > >(tee "$LOG") 2>&1

[[ -f "$APK" ]] || { echo "missing APK: $APK"; exit 1; }
ver="$(tr -d '\r\n' <"${APK%.apk}.version.txt" 2>/dev/null || true)"
echo "APK version: ${ver:-unknown}"

adb_cmd install -r "$APK"
adb_cmd shell getprop ro.product.model | tr -d '\r'
adb_cmd shell dumpsys package "$PACKAGE" | grep -E 'versionName|versionCode' | head -2 || true

adb_cmd shell input keyevent KEYCODE_WAKEUP
sleep 0.4
adb_cmd shell input swipe 540 1800 540 800 280
sleep 0.3
adb_cmd shell input text "$LAB_PIN"
adb_cmd shell input keyevent 66
sleep 0.8

adb_cmd shell am force-stop "$PACKAGE"
adb_cmd logcat -c
adb_cmd shell am start -n "$ACTIVITY"
sleep 2

ui_dump() {
  adb_cmd shell uiautomator dump /sdcard/ui.xml >/dev/null 2>&1
  adb_cmd pull /sdcard/ui.xml "$UI_DIR/$1.xml" >/dev/null 2>&1 || true
}

tap_text() {
  python3 - "$UI_DIR/$1.xml" "$2" <<'PY'
import sys, xml.etree.ElementTree as ET, re
root = ET.parse(sys.argv[1]).getroot()
want = sys.argv[2]
for n in root.iter("node"):
    t = (n.attrib.get("text") or "").strip()
    if want not in t:
        continue
    m = re.match(r"\[(\d+),(\d+)\]\[(\d+),(\d+)\]", n.attrib.get("bounds", ""))
    if m:
        print((int(m[1]) + int(m[3])) // 2, (int(m[2]) + int(m[4])) // 2)
        break
PY
}

adb_cmd shell input tap 119 186
sleep 1
ui_dump drawer
read -r x y < <(tap_text drawer "Menü" || echo "220 696")
adb_cmd shell input tap "${x:-220}" "${y:-696}"
sleep 1.2
ui_dump menu_before

# Open profile dropdown
python3 - "$UI_DIR/menu_before.xml" <<'PY' || adb_cmd shell input tap 540 900
import sys, xml.etree.ElementTree as ET, re, subprocess, os
root = ET.parse(sys.argv[1]).getroot()
for n in root.iter("node"):
    t = (n.attrib.get("text") or "").strip()
    if "Menü-Profil" in t or "E22 Referenz" in t or "ID5 RHMI Lab" in t:
        m = re.match(r"\[(\d+),(\d+)\]\[(\d+),(\d+)\]", n.attrib.get("bounds", ""))
        if m:
            x = (int(m[1]) + int(m[3])) // 2
            y = (int(m[2]) + int(m[4])) // 2
            print(x, y)
            break
PY
read -r px py
[[ -n "${px:-}" ]] && adb_cmd shell input tap "$px" "$py"
sleep 0.8
ui_dump dropdown
read -r dx dy < <(tap_text dropdown "ID5 RHMI Lab" || echo "")
if [[ -z "${dx:-}" ]]; then
  echo "FAIL: dropdown missing ID5 RHMI Lab (see $UI_DIR)"
  exit 1
fi
adb_cmd shell input tap "$dx" "$dy"
sleep 1.5
ui_dump lab_selected

if ! adb_cmd shell pidof "$PACKAGE" >/dev/null; then
  echo "FAIL: app process died after profile select (crash?)"
  adb_cmd logcat -d | grep -E 'AndroidRuntime|FATAL' | tail -40 || true
  exit 1
fi
if grep -q 'F20 RHMI Lab' "$UI_DIR/lab_selected.xml" 2>/dev/null &&
  grep -qE 'Image Lab|IMAGEDATA' "$UI_DIR/lab_selected.xml" 2>/dev/null; then
  echo "PASS: id5-basic-lab UI (+ Image Lab) visible, process alive"
  echo "log=$LOG ui=$UI_DIR"
  exit 0
fi
echo "INCONCLUSIVE: no crash but Lab title not in dump (see $UI_DIR/lab_selected.xml)"
exit 2