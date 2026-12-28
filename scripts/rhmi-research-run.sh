#!/usr/bin/env bash
# Run one Research Mission over a single debug TCP session (RPC + LAB operator).
#
#   export RHMI_DEBUG_TOKEN='-'   # Lab without token
#   ./scripts/rhmi-research-run.sh tools/rhmi_lab/missions/RHMI-IMG-616-154.json
#
# Optional: --apply-state updates docs/basic/research-state.yaml after the run.
set -euo pipefail
ROOT="$(cd "$(dirname "$0")/.." && pwd)"
cd "$ROOT"
export PYTHONPATH="$ROOT"
exec python3 -m tools.rhmi_lab.research_cli run "$@"