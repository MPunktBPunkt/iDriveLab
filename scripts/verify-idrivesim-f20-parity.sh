#!/usr/bin/env bash
# Delegate to iDriveSim desk parity suite (Basic RHMI + F20 SAS).
set -euo pipefail

SIM_ROOT="${IDRIVESIM_ROOT:-$HOME/projects/idrivesim}"
exec "$SIM_ROOT/scripts/verify-idrivesim-f20-parity.sh"