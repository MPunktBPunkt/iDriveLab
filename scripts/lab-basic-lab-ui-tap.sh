#!/usr/bin/env bash
# Tap a visible button label on the current LAB screen (ERLEDIGT, KOMMENTAR, Senden, …).
set -euo pipefail
ROOT="$(cd "$(dirname "$0")/.." && pwd)"
# shellcheck source=scripts/lib/basic-ui-adb.sh
source "$ROOT/scripts/lib/basic-ui-adb.sh"
LABEL="${1:?button label}"
SERIAL="${ADB_SERIAL:-e095fdd8}"
export ADB_SERIAL="$SERIAL"
sleep 0.4
if basic_ui_tap_text_node "$LABEL"; then
  echo "tapped $LABEL"
  exit 0
fi
basic_ui_dump
read -r x y < <(basic_ui_tap_contains "$LABEL" || echo "")
if [[ -n "${x:-}" ]]; then
  basic_ui_tap_coords "$x" "$y"
  echo "tapped contains $LABEL"
  exit 0
fi
echo "tap failed: $LABEL" >&2
exit 2