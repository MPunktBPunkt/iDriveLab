#!/usr/bin/env bash
# Run iDriveSim F20 SAS parity unit tests (cert reject + rate-limit fixtures).
set -euo pipefail

SIM_ROOT=${IDRIVESIM_ROOT:-$HOME/projects/idrivesim}
if [[ ! -d "$SIM_ROOT/tests/iDriveSim.Bcl.Tests" ]]; then
  echo "iDriveSim not found at $SIM_ROOT — set IDRIVESIM_ROOT" >&2
  exit 1
fi

echo "dotnet test F20SasCertTests @ $SIM_ROOT" >&2
dotnet test "$SIM_ROOT/tests/iDriveSim.Bcl.Tests/iDriveSim.Bcl.Tests.csproj" \
  --filter "FullyQualifiedName~F20SasCertTests" \
  -v minimal

echo "OK — see $SIM_ROOT/docs/F20-FIELD-PARITY.md for lab env vars." >&2