#!/usr/bin/env bash
# Copy sas-app.p7b from the research host dist tree onto the lab phone (debug build).
set -euo pipefail

PKG=lab.idrive.console
SRC=${1:-$HOME/idrive-lab/dist/sas-app-smartthings.p7b}
WIRE_ONE_SHOT=${WIRE_ONE_SHOT:-1}

usage() {
  cat <<EOF
Usage: deploy-sas-app-p7b.sh [path-to-sas-app.p7b]

Default source: ~/idrive-lab/dist/sas-app-smartthings.p7b (AAIdrive smartthings APP, F20 wire)
Prepare default: ./scripts/prepare-sas-app-smartthings.sh
Env: WIRE_ONE_SHOT=0 skips creating files/secrets/wire-one-shot.flag
     ADB_SERIAL=… for wireless adb

Requires: adb, debug APK with run-as for $PKG
EOF
}

[[ -f "$SRC" ]] || {
  echo "Missing source file: $SRC" >&2
  echo "Run: ./scripts/prepare-sas-app-smartthings.sh" >&2
  usage
  exit 1
}

ADB=(adb)
if [[ -n "${ADB_SERIAL:-}" ]]; then
  ADB=(adb -s "$ADB_SERIAL")
fi
if ! "${ADB[@]}" get-state >/dev/null 2>&1; then
  echo "No adb device ready. Connect the lab phone (USB debugging)." >&2
  exit 2
fi

"${ADB[@]}" push "$SRC" /data/local/tmp/sas-app.p7b
"${ADB[@]}" shell run-as "$PKG" mkdir -p files/secrets
"${ADB[@]}" shell run-as "$PKG" cp /data/local/tmp/sas-app.p7b files/secrets/sas-app.p7b

if [[ "$WIRE_ONE_SHOT" == "1" ]]; then
  "${ADB[@]}" shell run-as "$PKG" touch files/secrets/wire-one-shot.flag
  echo "Created wire-one-shot.flag (one HU cert attempt per Anmelden)." >&2
fi

echo "Deployed $(basename "$SRC") to $PKG files/secrets/sas-app.p7b" >&2
"${ADB[@]}" shell run-as "$PKG" ls -la files/secrets/