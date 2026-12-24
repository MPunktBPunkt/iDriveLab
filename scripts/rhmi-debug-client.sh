#!/usr/bin/env bash
# Connect to iDrive Basic RHMI debug channel (protocol v1).
set -euo pipefail
HOST="${1:?phone-ip}"
PORT="${2:-18765}"
TOKEN="${3:?token-from-app-settings}"
exec 3<>"/dev/tcp/${HOST}/${PORT}"
read -r hello <&3
echo "← $hello"
printf '%s\n' "{\"protocol\":1,\"type\":\"debug_auth\",\"token\":\"$TOKEN\"}" >&3
read -r auth <&3
echo "← $auth"
echo "Streaming events (Ctrl-C to quit)…"
while read -r line <&3; do
  echo "$line"
done