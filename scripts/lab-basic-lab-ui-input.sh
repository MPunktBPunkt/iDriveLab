#!/usr/bin/env bash
set -euo pipefail
ROOT="$(cd "$(dirname "$0")/.." && pwd)"
# shellcheck source=scripts/lib/basic-ui-adb.sh
source "$ROOT/scripts/lib/basic-ui-adb.sh"
export ADB_SERIAL="${ADB_SERIAL:-e095fdd8}"
basic_ui_input_text "${1:?text}"