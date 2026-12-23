#!/usr/bin/env bash
# JVM + Android-library checks before Basic dist (no adb / iDriveSim).
set -euo pipefail
ROOT="$(cd "$(dirname "$0")/.." && pwd)"
cd "$ROOT"

python3 scripts/test_basic_contract.py
python3 scripts/test_basic_multimedia.py
python3 scripts/test_basic_field_runs.py
python3 scripts/test_basic_vehicle_acceptance.py
python3 scripts/test_cds_reference.py

if [[ -z "${ANDROID_HOME:-}" && -z "${ANDROID_SDK_ROOT:-}" ]]; then
  echo "Android SDK environment not set — running JVM checks only." >&2
  ./gradlew :domain:test :session:test :protocol:test :capture:test --quiet
  exit 0
fi

./gradlew \
  -PbasicFieldProfiles=false \
  :domain:test \
  :protocol:test \
  :idrive-auth-sas:test \
  :idrive-runtime:test \
  :feature-cds:test \
  :feature-rhmi:testDebugUnitTest \
  :app-basic:testDebugUnitTest \
  :app-demo:assembleDebug \
  --quiet
./gradlew -PbasicFieldProfiles=true :app-basic:testDebugUnitTest --quiet
echo "check-basic-release: OK"