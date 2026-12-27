#!/usr/bin/env bash
# Send one RHMI debug RPC and print the matching debug_result (protocol v1).
# Usage:
#   rhmi-debug-cmd.sh <phone-ip> <token|-> <command> [key=value ...]
#   Use "-" as token when the phone has token auth disabled (default in lab).
#   rhmi-debug-cmd.sh 192.168.178.205 "$TOKEN" rhmi_diagnose
#   rhmi-debug-cmd.sh 192.168.178.205 "$TOKEN" rhmi_shell_apply trackIndex=1
#   rhmi-debug-cmd.sh 192.168.178.205 "$TOKEN" rhmi_shell_apply title='My Song' artist='My Artist'
set -euo pipefail
HOST="${1:?phone-ip}"
TOKEN="${2:--}"
CMD="${3:?command}"
shift 3
PORT="${RHMI_DEBUG_PORT:-18765}"
ID="${RHMI_DEBUG_CMD_ID:-$(( $(date +%s%N) / 1000000 ))}"
READ_TIMEOUT="${RHMI_DEBUG_READ_TIMEOUT:-60}"
ARGS_JSON="{}"
if (("$#" > 0)); then
  ARGS_JSON=$(python3 - "$@" <<'PY'
import json, sys
args = {}
for item in sys.argv[1:]:
    if "=" not in item:
        raise SystemExit(f"expected key=value, got {item!r}")
    k, v = item.split("=", 1)
    args[k] = v
print(json.dumps(args))
PY
)
fi
PAYLOAD=$(python3 - "$ID" "$CMD" "$ARGS_JSON" <<'PY'
import json, sys
cmd_id, command, args_json = sys.argv[1:4]
print(json.dumps({
    "protocol": 1,
    "type": "debug_command",
    "id": int(cmd_id),
    "command": command,
    "source": "DEBUG_HOST",
    "args": json.loads(args_json),
}))
PY
)
exec 3<>"/dev/tcp/${HOST}/${PORT}"
read -r hello <&3 || true
echo "$hello"
needs_token=1
if [[ "$hello" == *'"tokenRequired":false'* ]]; then
  needs_token=0
fi
if (( needs_token )); then
  if [[ -z "$TOKEN" || "$TOKEN" == "-" ]]; then
    echo "debug_auth token required (enable token on phone or pass token as arg 2)" >&2
    exit 1
  fi
  printf '%s\n' "{\"protocol\":1,\"type\":\"debug_auth\",\"token\":\"$TOKEN\"}" >&3
fi
while read -r -t 10 line <&3; do
  echo "$line"
  if [[ "$line" == *'"type":"debug_auth_result"'* && "$line" == *'"ok":true'* ]]; then
    break
  fi
  if [[ "$line" == *'"type":"debug_auth_result"'* && "$line" == *'"ok":false'* ]]; then
    echo "auth failed" >&2
    exit 1
  fi
done
printf '%s\n' "$PAYLOAD" >&3
while read -r -t "$READ_TIMEOUT" line <&3; do
  echo "$line"
  if [[ "$line" == *"\"type\":\"debug_result\""* && "$line" == *"\"id\":$ID"* ]]; then
    exit 0
  fi
done
echo "timeout waiting for debug_result id=$ID" >&2
exit 1