#!/usr/bin/env bash
# Enqueue a cursor chat line for a running rhmi-lab-chat-bridge (same TCP session).
set -euo pipefail
DIR="${LAB_CHAT_BRIDGE_DIR:-$HOME/idrive-lab/tmp/lab-chat-bridge}"
TEXT="${*:-}"
if [[ -z "$TEXT" ]]; then
  echo "usage: rhmi-lab-chat-reply.sh <message>" >&2
  exit 1
fi
mkdir -p "$DIR"
QUEUE="$DIR/reply-queue.jsonl"
python3 -c 'import json,sys; print(json.dumps({"text": sys.argv[1]}, ensure_ascii=False))' "$TEXT" >>"$QUEUE"
echo "queued -> $QUEUE"