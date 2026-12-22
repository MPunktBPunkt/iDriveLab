#!/usr/bin/env bash
# JVM + Android-library checks before Basic dist (no adb / iDriveSim).
set -euo pipefail
ROOT="$(cd "$(dirname "$0")/.." && pwd)"
cd "$ROOT"

python3 scripts/test_basic_contract.py
python3 scripts/test_basic_multimedia.py
python3 scripts/test_cds_reference.py

if [[ -z "${ANDROID_HOME:-}" && -z "${ANDROID_SDK_ROOT:-}" ]]; then
  echo "ANDROID_HOME not set — JVM-only checks done." >&2
  ./gradlew :domain:test :idrive-auth-sas:test :session:test :protocol:test :capture:test --quiet
  exit 0
fi

./gradlew \
  :domain:test \
  :protocol:test \
  :idrive-auth-sas:test \
  :idrive-runtime:test \
  :feature-cds:test \
  :feature-rhmi:test \
  :app-basic:testDebugUnitTest \
  :app-demo:assembleDebug \
  --quiet
echo "check-basic-release: OK"