#!/usr/bin/env bash
# Copy a PKCS#7 bundle onto the lab phone for manual HU wire tests (no OEM sweep).
set -euo pipefail

PKG=lab.idrive.console
SRC=${1:-$HOME/idrive-lab/dist/sas-bundle-golden.p7b}
# bundle → sas-bundle.p7b (wire); reference → sas-reference.p7b (offline compare only)
DEST=${DEST:-bundle}
WIRE_ONE_SHOT=${WIRE_ONE_SHOT:-1}

usage() {
  cat <<EOF
Usage: deploy-sas-bundle.sh [path-to.p7b]

Default source: ~/idrive-lab/dist/sas-bundle-golden.p7b
Env:
  DEST=bundle|reference   target file under files/secrets/ (default: bundle)
  WIRE_ONE_SHOT=0         skip wire-one-shot.flag (bundle mode only)

Golden F20 test: prepare-b3-golden-bundle.sh → deploy with default SRC, Kanal 6 or 10 per checklist.

Requires: adb, debug APK with run-as for $PKG
EOF
}

case "$DEST" in
  bundle) REMOTE_NAME=sas-bundle.p7b ;;
  reference) REMOTE_NAME=sas-reference.p7b ;;
  *) echo "Invalid DEST=$DEST (use bundle or reference)" >&2; exit 1 ;;
esac

[[ -f "$SRC" ]] || { echo "Missing source file: $SRC" >&2; usage; exit 1; }

ADB=(adb)
if [[ -n "${ADB_SERIAL:-}" ]]; then
  ADB=(adb -s "$ADB_SERIAL")
fi
if ! "${ADB[@]}" get-state >/dev/null 2>&1; then
  echo "No adb device ready. Connect the lab phone (USB debugging)." >&2
  exit 2
fi

"${ADB[@]}" push "$SRC" "/data/local/tmp/${REMOTE_NAME}"
"${ADB[@]}" shell run-as "$PKG" sh -c "mkdir -p files/secrets && cp /data/local/tmp/${REMOTE_NAME} files/secrets/${REMOTE_NAME}"
if [[ "$DEST" == "bundle" && "$WIRE_ONE_SHOT" == "1" ]]; then
  "${ADB[@]}" shell run-as "$PKG" sh -c 'mkdir -p files/secrets && : > files/secrets/wire-one-shot.flag'
  echo "Created wire-one-shot.flag (one HU cert attempt per Anmelden)." >&2
fi

"${ADB[@]}" shell run-as "$PKG" ls -la files/secrets/

echo "Deployed $(basename "$SRC") to $PKG files/secrets/${REMOTE_NAME}" >&2