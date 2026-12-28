#!/usr/bin/env bash
# «Leg los»: pick next mission from research-state.yaml and run (one TCP session).
#
# Prerequisites: debug channel open on phone, LAB tab optional until human_checkpoint.
#
#   export RHMI_DEBUG_TOKEN='-'
#   ./scripts/rhmi-research-plan.sh          # dry-run
#   ./scripts/rhmi-research-leglos.sh
#   ./scripts/rhmi-research-leglos.sh --apply-state --apply-capability-map
set -euo pipefail
ROOT="$(cd "$(dirname "$0")/.." && pwd)"
cd "$ROOT"
export PYTHONPATH="$ROOT"
exec python3 -m tools.rhmi_lab.research_cli leglos "$@"