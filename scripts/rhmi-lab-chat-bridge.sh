#!/usr/bin/env bash
# Legacy: LAB chat only. Prefer ./scripts/rhmi-research-run.sh (one session: RPC + operator).
# Keep one operator session for LAB tab chat. Start after the debug channel is open.
#
# OnePlus 12 (VPN, no token), from research host:
#   RHMI_DEBUG_HOST=192.168.178.205 RHMI_DEBUG_TOKEN=- ./scripts/rhmi-lab-chat-bridge.sh
#
# Reply from another shell (while bridge runs):
#   ./scripts/rhmi-lab-chat-reply.sh 'Deine Antwort'
#
set -euo pipefail
ROOT="$(cd "$(dirname "$0")/.." && pwd)"
export PYTHONPATH="$ROOT"
HOST="${RHMI_DEBUG_HOST:-127.0.0.1}"
TOKEN="${RHMI_DEBUG_TOKEN:--}"
exec python3 -m tools.rhmi_lab.chat_bridge "$HOST" "$TOKEN" "$@"