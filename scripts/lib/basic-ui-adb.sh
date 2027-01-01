# Shared 7T / Basic UIAutomator helpers (source from other scripts).
# shellcheck shell=bash
basic_ui_adb_cmd() { adb -s "${ADB_SERIAL:?ADB_SERIAL not set}" "$@"; }

basic_ui_unlock() {
  if [[ -z "${LAB_DEVICE_PIN:-}" ]]; then
    echo "LAB_DEVICE_PIN ist nicht gesetzt (kein Vorgabewert im Repo)." >&2
    return 1
  fi
  local pin="$LAB_DEVICE_PIN"
  basic_ui_adb_cmd shell input keyevent KEYCODE_WAKEUP
  sleep 0.4
  basic_ui_adb_cmd shell input swipe 540 1800 540 800 280
  sleep 0.3
  basic_ui_adb_cmd shell input text "$pin"
  basic_ui_adb_cmd shell input keyevent 66
  sleep 0.8
  basic_ui_adb_cmd shell cmd statusbar collapse 2>/dev/null || true
}

basic_ui_dump() {
  timeout 25 basic_ui_adb_cmd shell uiautomator dump /sdcard/ui.xml >/dev/null 2>&1 || true
  timeout 15 basic_ui_adb_cmd pull /sdcard/ui.xml /tmp/basic-ui.xml >/dev/null 2>&1 || true
}

basic_ui_tap_text() {
  python3 - "$1" <<'PY'
import re, sys, xml.etree.ElementTree as ET
root = ET.parse("/tmp/basic-ui.xml").getroot()
want = sys.argv[1]
for n in root.iter("node"):
    t = (n.attrib.get("text") or "").strip()
    d = (n.attrib.get("content-desc") or "").strip()
    if want not in t and want not in d and t != want and d != want:
        continue
    m = re.match(r"\[(\d+),(\d+)\]\[(\d+),(\d+)\]", n.attrib.get("bounds", ""))
    if m:
        print((int(m[1]) + int(m[3])) // 2, (int(m[2]) + int(m[4])) // 2)
        break
PY
}

basic_ui_tap_contains() {
  python3 - "$1" <<'PY'
import re, sys, xml.etree.ElementTree as ET
root = ET.parse("/tmp/basic-ui.xml").getroot()
sub = sys.argv[1]
for n in root.iter("node"):
    t = (n.attrib.get("text") or "").strip()
    if sub not in t:
        continue
    m = re.match(r"\[(\d+),(\d+)\]\[(\d+),(\d+)\]", n.attrib.get("bounds", ""))
    if m:
        print((int(m[1]) + int(m[3])) // 2, (int(m[2]) + int(m[4])) // 2)
        break
PY
}

basic_ui_tap_coords() {
  local x="$1" y="$2"
  basic_ui_adb_cmd shell input tap "$x" "$y"
}

basic_ui_tap_text_node() {
  local label="$1"
  local x y
  basic_ui_dump
  read -r x y < <(basic_ui_tap_text "$label" || echo "")
  if [[ -n "${x:-}" ]]; then
    basic_ui_tap_coords "$x" "$y"
    return 0
  fi
  return 1
}

basic_ui_open_drawer() {
  basic_ui_tap_coords 119 186
  sleep 1
  basic_ui_dump
}

basic_ui_drawer_pick() {
  local entry="$1"
  basic_ui_open_drawer
  if basic_ui_tap_text_node "$entry"; then
    sleep 1.2
    return 0
  fi
  return 1
}

basic_ui_adb_escape() {
  # adb shell input text: spaces as %s, avoid shell metacharacters
  local s="$1"
  s="${s// /%s}"
  printf '%s' "$s"
}

basic_ui_input_text() {
  basic_ui_adb_cmd shell input text "$(basic_ui_adb_escape "$1")"
}