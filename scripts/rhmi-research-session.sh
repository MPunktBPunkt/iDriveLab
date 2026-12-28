#!/usr/bin/env bash
# Research Session Engine CLI (host). One TCP client for RPC + operator + trace.
#
#   export RHMI_DEBUG_TOKEN='-'
#   ./scripts/rhmi-research-session.sh status
#   ./scripts/rhmi-research-session.sh leg-los --dry-run
#   ./scripts/rhmi-research-session.sh leg-los
set -euo pipefail
ROOT="$(cd "$(dirname "$0")/.." && pwd)"
cd "$ROOT"
export PYTHONPATH="$ROOT"
exec python3 -m tools.rhmi_lab.session_cli "$@"