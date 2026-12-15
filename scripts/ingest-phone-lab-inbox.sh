#!/usr/bin/env bash
# Host-side inbox ingest when SFTP from the phone is blocked (locked UI) or for adb backup.
# Mirrors phone paths into ~/idrive-lab/inbox/ the same way Lab-Diagnose / Senden would.
set -euo pipefail

DEV="${ADB_SERIAL:-${ONEPLUS_IP:-192.168.178.43}:${ONEPLUS_ADB_PORT:-38547}}"
STAMP="${1:-$(date -u +%Y%m%d-%H%M%S)}"
INBOX="${HOME}/idrive-lab/inbox"
AA_OUT="${INBOX}/aaidrive-lab-${STAMP}"
IDRIVE_SESSION="${2:-}"

PKG_AA=me.hufman.androidautoidrive.labdbg
PKG_IL=lab.idrive.console

adb connect "$DEV" >/dev/null 2>&1 || true
[[ "$(adb -s "$DEV" get-state 2>/dev/null)" == "device" ]] || { echo "ADB not ready: $DEV" >&2; exit 2; }

pull_tree() {
  local pkg="$1" remote_root="$2" dest="$3"
  mkdir -p "$dest"
  mapfile -t files < <(
    adb -s "$DEV" shell run-as "$pkg" find "$remote_root" -type f 2>/dev/null | tr -d '\r'
  )
  for abs in "${files[@]}"; do
    [[ -z "$abs" || "$abs" == *"find:"* ]] && continue
    rel="${abs#${remote_root}/}"
    [[ "$rel" == "$abs" ]] && rel="${abs#files/}"
    mkdir -p "$dest/$(dirname "$rel")"
    adb -s "$DEV" shell run-as "$pkg" cat "$abs" >"$dest/$rel" 2>/dev/null || true
  done
}

pull_tree "$PKG_AA" files/lab "$AA_OUT"

cat >"$AA_OUT/README.txt" <<EOF
AAIdrive labdbg ingest via adb (host script ingest-phone-lab-inbox.sh).
Stamp: ${STAMP}
Device: ${DEV}
Equivalent remote dir: idrive-lab/inbox/aaidrive-lab-${STAMP}
EOF

if [[ -z "$IDRIVE_SESSION" ]]; then
  IDRIVE_SESSION="$(adb -s "$DEV" shell run-as "$PKG_IL" ls -1t files/sessions/ 2>/dev/null | head -1 | tr -d '\r')"
fi

if [[ -n "$IDRIVE_SESSION" ]]; then
  IDRIVE_OUT="${INBOX}/session-${IDRIVE_SESSION}"
  if [[ -f "$IDRIVE_OUT/events.jsonl" ]]; then
    echo "iDriveLab session already in inbox: $IDRIVE_OUT"
  else
    mkdir -p "$IDRIVE_OUT"
    pull_tree "$PKG_IL" "files/sessions/${IDRIVE_SESSION}" "$IDRIVE_OUT"
    echo "iDriveLab session ingested: $IDRIVE_OUT"
  fi
else
  echo "WARN: no iDriveLab session on phone"
fi

echo "AAIdrive ingest: $AA_OUT"
find "$AA_OUT" -type f | wc -l
ls -la "$AA_OUT"