#!/usr/bin/env bash
# Remote RHMI lab batch: diagnose + safe probes while debug channel is open.
# Writes JSONL to ~/idrive-lab/inbox/basic-debug-probes/
#
# Usage:
#   export RHMI_DEBUG_TOKEN='…'   # from app settings or logcat
#   RHMI_DEBUG_HOST=127.0.0.1 RHMI_DEBUG_PORT=18765 ./scripts/rhmi-debug-remote-lab.sh
#   ./scripts/rhmi-debug-remote-lab.sh 127.0.0.1 "$TOKEN"
#
# Optional: RHMI_DEBUG_SKIP_IMAGE=1  RHMI_DEBUG_M1_MODEL=456
set -euo pipefail

ROOT="$(cd "$(dirname "$0")/.." && pwd)"
HOST="${1:-${RHMI_DEBUG_HOST:-127.0.0.1}}"
TOKEN="${2:-${RHMI_DEBUG_TOKEN:-}}"
PORT="${RHMI_DEBUG_PORT:-18765}"
M1_MODEL="${RHMI_DEBUG_M1_MODEL:-456}"
SKIP_IMAGE="${RHMI_DEBUG_SKIP_IMAGE:-0}"

if [[ -z "$TOKEN" ]]; then
  echo "Set RHMI_DEBUG_TOKEN or pass token as second argument." >&2
  exit 1
fi

OUT_DIR="${BASIC_DEBUG_PROBE_OUT:-$HOME/idrive-lab/inbox/basic-debug-probes}"
mkdir -p "$OUT_DIR"
STAMP="$(date -u +%Y%m%d-%H%M%SZ)"
LOG="$OUT_DIR/session-${STAMP}.jsonl"
META="$OUT_DIR/session-${STAMP}.meta.txt"

{
  echo "host=$HOST"
  echo "port=$PORT"
  echo "started_utc=$STAMP"
  echo "m1_model=$M1_MODEL"
} >"$META"

log_line() {
  python3 - "$@" <<'PY'
import json, sys
print(json.dumps(json.loads(sys.argv[1]), ensure_ascii=False))
PY
}

run_rpc() {
  local label="$1"
  shift
  local cmd="$1"
  shift
  local id
  id=$(( $(date +%s) % 100000 + 2000 + RANDOM % 1000 ))
  local out err
  if ! out=$(RHMI_DEBUG_CMD_ID="$id" RHMI_DEBUG_PORT="$PORT" \
    "$ROOT/scripts/rhmi-debug-cmd.sh" "$HOST" "$TOKEN" "$cmd" "$@" 2>&1); then
    err="$out"
    python3 - "$label" "$cmd" "$err" >>"$LOG" <<'PY'
import json, sys, datetime
label, cmd, err = sys.argv[1:4]
print(json.dumps({
    "ts": datetime.datetime.utcnow().strftime("%Y-%m-%dT%H:%M:%SZ"),
    "label": label, "command": cmd, "ok": False, "error": err[-2000:],
}, ensure_ascii=False))
PY
    echo "FAIL $label" >&2
    echo "$err" >&2
    return 0
  fi
  local result_line
  result_line=$(echo "$out" | python3 -c "
import json, sys
for line in sys.stdin:
    line=line.strip()
    if not line: continue
    try:
        o=json.loads(line)
    except json.JSONDecodeError:
        continue
    if o.get('type')=='debug_result' and o.get('id')==$id:
        print(line)
        break
" 2>/dev/null || true)
  if [[ -z "$result_line" ]]; then
    local tmp
    tmp="$(mktemp)"
    printf '%s' "$out" >"$tmp"
    python3 - "$label" "$cmd" "$tmp" >>"$LOG" <<'PY'
import json, sys, datetime
label, cmd, path = sys.argv[1:4]
raw = open(path).read()
print(json.dumps({
    "ts": datetime.datetime.utcnow().strftime("%Y-%m-%dT%H:%M:%SZ"),
    "label": label,
    "command": cmd,
    "ok": False,
    "error": "no_debug_result",
    "raw": raw[-4000:],
}, ensure_ascii=False))
PY
    rm -f "$tmp"
    return 0
  fi
  log_line "{\"ts\":\"$(date -u +%Y-%m-%dT%H:%M:%SZ)\",\"label\":\"$label\",\"command\":\"$cmd\",\"ok\":true,\"result\":$result_line}" >>"$LOG"
  echo "OK   $label"
}

echo "Logging to $LOG"

run_rpc lab_sync lab_profile_sync
run_rpc lab_list lab_profile_list
run_rpc lab_register lab_menu_register
run_rpc diagnose lab_rhmi_diagnose

HANDLE="$(python3 - "$LOG" <<'PY'
import json, sys
path = sys.argv[1]
handle = ""
with open(path) as f:
    for line in f:
        row = json.loads(line)
        if row.get("label") != "diagnose":
            continue
        res = row.get("result") or {}
        data = res.get("data") if isinstance(res, dict) else None
        if not isinstance(data, dict):
            continue
        h = data.get("rhmiHandle") or data.get("handle")
        if h and str(h) not in ("-", ""):
            handle = str(h)
            break
print(handle)
PY
)"

if [[ -z "$HANDLE" ]]; then
  echo "No handle from diagnose — skipping wire probes (menu not READY?)." >&2
  echo "done_partial=1" >>"$META"
  exit 0
fi

echo "handle=$HANDLE" >>"$META"

run_rpc shell_demo rhmi_shell_apply trackIndex=1

if [[ "$SKIP_IMAGE" != "1" ]]; then
  B64="$(python3 - <<'PY'
from PIL import Image, ImageDraw, ImageFont
import base64, io, time
w, h = 512, 288
img = Image.new("RGB", (w, h), (240, 240, 240))
draw = ImageDraw.Draw(img)
draw.rectangle([2, 2, w - 3, h - 3], outline="black", width=3)
draw.text((12, 12), f"CURSOR M1 {time.strftime('%H:%M:%S')}", fill="black")
buf = io.BytesIO()
img.save(buf, format="JPEG", quality=88)
print(base64.b64encode(buf.getvalue()).decode("ascii"))
PY
)"
  run_rpc "m1_image_${M1_MODEL}" rhmi_set_data_image "handle=$HANDLE" "modelId=$M1_MODEL" "imageBase64=$B64"
fi

run_rpc fullscreen fullscreen_send profile=standard_512_288
run_rpc logs lab_logs_snapshot maxImageJournal=15
run_rpc diagnose_after lab_rhmi_diagnose

echo "finished_utc=$(date -u +%Y%m%d-%H%M%SZ)" >>"$META"
echo "Batch complete → $LOG"