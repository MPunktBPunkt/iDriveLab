#!/usr/bin/env bash
# Acceptance harness for LAB operator + chat (debug channel must be open).
set -euo pipefail
ROOT="$(cd "$(dirname "$0")/.." && pwd)"
HOST="${1:-${RHMI_DEBUG_HOST:-127.0.0.1}}"
TOKEN="${2:-${RHMI_DEBUG_TOKEN:-}}"
if [[ -z "$TOKEN" ]]; then
  echo "Set RHMI_DEBUG_TOKEN or pass token as arg 2" >&2
  exit 1
fi
export PYTHONPATH="$ROOT"
exec python3 - "$HOST" "$TOKEN" <<'PY'
import sys
from tools.rhmi_lab.client import RhmiDebugClient
from tools.rhmi_lab.operator import OperatorSession

host, token = sys.argv[1:3]
client = RhmiDebugClient(host, 18765, token)
op = OperatorSession(client)
op.connect()
exp = "EXP-HARNESS-LAB"
op.send_instruction(
    experiment_id=exp,
    step_id="01",
    step_index=1,
    step_count=2,
    text="Drücke jetzt eine beliebige Taste am iDrive-Controller.",
    responses=["ERLEDIGT", "BEENDEN"],
)
print("WAIT operator: ERLEDIGT on phone…")
r = op.wait_for("debug_user_response", timeout_s=300, predicate=lambda m: m.get("experimentId") == exp)
print("RESPONSE", r)
op.send_instruction(
    experiment_id=exp,
    step_id="02",
    step_index=2,
    step_count=2,
    text="Beschreibe per Kommentar, was du auf der HU gesehen hast.",
    responses=["KOMMENTAR", "BEENDEN"],
)
print("WAIT operator: KOMMENTAR…")
r2 = op.wait_for(
    "debug_user_response",
    timeout_s=300,
    predicate=lambda m: m.get("response") == "KOMMENTAR" and m.get("experimentId") == exp,
)
print("COMMENT", r2)
op.send_chat("Chat-Test: Welche Anzeige siehst du aktuell?")
print("WAIT operator chat…")
r3 = op.wait_for(
    "debug_chat_message",
    timeout_s=300,
    predicate=lambda m: m.get("author") == "operator",
)
print("CHAT", r3)
op.send_instruction(
    experiment_id=exp,
    step_id="99",
    text="Harness beenden.",
    responses=["BEENDEN"],
)
print("WAIT BEENDEN…")
r4 = op.wait_for("debug_user_response", timeout_s=120, predicate=lambda m: m.get("response") == "BEENDEN")
print("DONE", r4)
op.clear_instruction(exp)
PY