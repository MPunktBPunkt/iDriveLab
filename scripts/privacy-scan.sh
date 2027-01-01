#!/usr/bin/env bash
# Scan tracked text and Pictures for common PII leaks (EXIF GPS, VIN, MAC, lab PINs).
set -euo pipefail
root="$(cd "$(dirname "$0")/.." && pwd)"
cd "$root"
fail=0

require() {
  if ! command -v "$1" >/dev/null 2>&1; then
    echo "privacy-scan: required tool missing: $1" >&2
    exit 1
  fi
}

require rg
if command -v exiftool >/dev/null 2>&1; then
  HAS_EXIF=1
else
  HAS_EXIF=0
  echo "privacy-scan: exiftool not installed — skipping GPS EXIF check" >&2
fi

check_output() {
  local label="$1"
  local out="$2"
  if [[ -n "$out" ]]; then
    echo "FAIL: $label"
    echo "$out" | head -20
    fail=1
  fi
}

if [[ "$HAS_EXIF" == 1 ]]; then
  gps_out="$(exiftool -r -n -if '$GPSLatitude' -p '$directory/$filename' Pictures/ 2>/dev/null | grep -v '^$' || true)"
  check_output "GPS EXIF in Pictures/" "$gps_out"
fi

vin_out="$(rg -n --glob '!scripts/privacy-scan.sh' -P 'WBA[A-HJ-NPR-Z0-9]{14}' -- . 2>/dev/null \
  | rg -v 'WBATESTSIM0000001|WBAEXAMPLE0000000' || true)"
check_output "unexpected VIN" "$vin_out"

mac_out="$(rg -n -P '([0-9A-F]{2}:){5}[0-9A-F]{2}' docs/LAB-PHONE-ADB-CAPABILITIES.md docs/PLAN-BASIC-RHMI-PARITAET-20261225.md fixtures/bmw 2>/dev/null \
  | rg -v 'AA:BB:CC:DD:EE:FF' || true)"
check_output "Bluetooth MAC in lab docs" "$mac_out"

pin_out="$(rg -n 'LAB_DEVICE_PIN=[0-9]+' docs scripts 2>/dev/null || true)"
check_output "hardcoded LAB_DEVICE_PIN" "$pin_out"

if [[ "${1:-}" == "--selftest" ]]; then
  tmp="$(mktemp -d)"
  echo 'WBA12345678901234' >"$tmp/leak.txt"
  leak="$(rg -n -P 'WBA[A-HJ-NPR-Z0-9]{14}' -- "$tmp" 2>/dev/null | rg -v 'WBATESTSIM0000001|WBAEXAMPLE0000000' || true)"
  rm -rf "$tmp"
  [[ -n "$leak" ]] || { echo "privacy-scan selftest failed" >&2; exit 1; }
  echo "privacy-scan selftest: OK"
  exit 0
fi

if [[ "$fail" -ne 0 ]]; then
  echo "privacy-scan: findings above — fix before merge"
  exit 1
fi

echo "privacy-scan: OK"
exit 0