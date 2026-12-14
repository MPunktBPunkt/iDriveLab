#!/usr/bin/env bash
# Default F20/AAIdrive wire: smartthings APP-P7B from labdbg APK → dist sas-app-smartthings.p7b (+ sas-app.p7b copy).
set -euo pipefail
ROOT="$(cd "$(dirname "$0")/.." && pwd)"
APK="${1:-$HOME/idrive-lab/dist/AAIdrive-labdbg-debug.apk}"
ASSET=assets/carapplications/smartthings/smartthings.p7b
OUT_SMART="$HOME/idrive-lab/dist/sas-app-smartthings.p7b"
OUT_DEFAULT="$HOME/idrive-lab/dist/sas-app.p7b"

[[ -f "$APK" ]] || {
  echo "Missing APK: $APK — build/publish AAIdrive labdbg first." >&2
  exit 1
}

OUT="$OUT_SMART" "$ROOT/scripts/extract-sas-app-p7b.sh" "$APK" "$ASSET"
mkdir -p "$(dirname "$OUT_DEFAULT")"
cp -f "$OUT_SMART" "$OUT_DEFAULT"
echo "Also updated default $OUT_DEFAULT" >&2
ls -la "$OUT_SMART" "$OUT_DEFAULT" >&2