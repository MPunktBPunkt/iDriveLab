#!/usr/bin/env bash
# Diagnose shell model IDs, then push demo track #1 (title/artist/cover) to the HU.
set -euo pipefail
ROOT="$(cd "$(dirname "$0")/.." && pwd)"
HOST="${1:?phone-ip}"
TOKEN="${2:?token}"
"$ROOT/scripts/rhmi-debug-cmd.sh" "$HOST" "$TOKEN" rhmi_diagnose
"$ROOT/scripts/rhmi-debug-cmd.sh" "$HOST" "$TOKEN" rhmi_shell_apply trackIndex=1