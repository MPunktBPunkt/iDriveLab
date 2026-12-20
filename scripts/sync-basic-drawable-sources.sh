#!/usr/bin/env bash
# Copy docs/basic/assets/*_source.png → app-basic drawable-nodpi (strip _source).
set -euo pipefail
ROOT="$(cd "$(dirname "$0")/.." && pwd)"
SRC="${ROOT}/docs/basic/assets"
DST="${ROOT}/app-basic/src/main/res/drawable-nodpi"
shopt -s nullglob
files=("${SRC}"/*_source.png)
if ((${#files[@]} == 0)); then
  echo "No *_source.png in ${SRC}" >&2
  exit 1
fi
for f in "${files[@]}"; do
  base="$(basename "${f}" _source.png)"
  cp "${f}" "${DST}/${base}.png"
  echo "→ ${DST}/${base}.png"
done