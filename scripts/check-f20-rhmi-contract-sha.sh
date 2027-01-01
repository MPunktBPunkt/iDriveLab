#!/usr/bin/env bash
# Verify both repos share the same f20-rhmi-contract.json (when present).
set -euo pipefail
LAB="${1:-$(cd "$(dirname "$0")/.." && pwd)}"
SIM="${2:-$(dirname "$LAB")/idrivesim}"
f1="$LAB/fixtures/f20/f20-rhmi-contract.json"
f2="$SIM/fixtures/f20/f20-rhmi-contract.json"
for f in "$f1" "$f2"; do
  if [[ ! -f "$f" ]]; then
    echo "missing: $f" >&2
    exit 1
  fi
done
h1=$(sha256sum "$f1" | awk '{print $1}')
h2=$(sha256sum "$f2" | awk '{print $1}')
if [[ "$h1" != "$h2" ]]; then
  echo "SHA-256 mismatch" >&2
  echo "  lab: $h1" >&2
  echo "  sim: $h2" >&2
  exit 1
fi
echo "OK $h1"