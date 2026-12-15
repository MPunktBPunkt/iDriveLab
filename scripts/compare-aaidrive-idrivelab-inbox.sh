#!/usr/bin/env bash
# Wrapper: paired inbox diff (AAIdrive reference vs iDriveLab).
set -euo pipefail
ROOT="$(cd "$(dirname "${BASH_SOURCE[0]}")/.." && pwd)"
exec python3 "$ROOT/scripts/compare-aaidrive-idrivelab-inbox.py" "$@"