#!/usr/bin/env bash
# Ship docs/basic/assets/basic-rhmi → ~/idrive-lab/dist/basic-rhmi (debug SFTP / Menü tab sync).
set -euo pipefail
ROOT="$(cd "$(dirname "$0")/.." && pwd)"
SRC="${ROOT}/docs/basic/assets/basic-rhmi"
DST="${BASIC_RHMI_DIST:-${HOME}/idrive-lab/dist/basic-rhmi}"
if [[ ! -d "${SRC}" ]]; then
  echo "missing catalog source: ${SRC}" >&2
  exit 1
fi
mkdir -p "${DST}"
if command -v rsync >/dev/null 2>&1; then
  rsync -a --delete "${SRC}/" "${DST}/"
else
  rm -rf "${DST:?}"/*
  cp -a "${SRC}/." "${DST}/"
fi
echo "Synced Basic RHMI catalog → ${DST}"
find "${DST}" -type f | sort