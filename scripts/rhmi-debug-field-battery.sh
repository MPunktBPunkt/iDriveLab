#!/usr/bin/env bash
# Safe F20 debug sequence: toolbar IMAGEID restore, playlist 458, shell publish.
set -euo pipefail
ROOT="$(cd "$(dirname "$0")/.." && pwd)"
HOST="${1:?phone-ip}"
TOKEN="${2:?token}"
LOG="$(mktemp)"
(cd "$ROOT" && ./gradlew :protocol:test \
  --tests 'lab.idrive.protocol.RhmiImageIdWireTest.exportRestoreFrames' \
  --tests 'lab.idrive.protocol.RhmiImageIdWireTest.exportPlaylistFrame' \
  --rerun-tasks -q --info >"$LOG" 2>&1) || true
python3 - "$HOST" "$TOKEN" "$LOG" <<'PY'
import json, re, socket, sys
host, token, log_path = sys.argv[1:4]
log = open(log_path).read()

def rpc(cmd_id, command, args=None):
    s = socket.create_connection((host, 18765), timeout=12)
    f = s.makefile("rwb")
    f.readline()
    f.write((json.dumps({"protocol": 1, "type": "debug_auth", "token": token}) + "\n").encode())
    f.flush()
    while True:
        o = json.loads(f.readline())
        if o.get("type") == "debug_auth_result":
            if not o.get("ok"):
                return False, "auth_failed", None
            break
    p = {"protocol": 1, "type": "debug_command", "id": cmd_id, "command": command,
         "source": "DEBUG_HOST", "args": args or {}}
    f.write((json.dumps(p) + "\n").encode()); f.flush()
    while True:
        line = f.readline()
        if not line:
            return False, "no_result", None
        o = json.loads(line)
        if o.get("type") == "debug_result" and o.get("id") == cmd_id:
            return o.get("ok"), o.get("error"), o.get("data")
    s.close()

def raw(cmd_id, b64):
    return rpc(cmd_id, "raw_etch_send", {"frameBase64": b64})

cid = 9000
for mid, iid, b64 in re.findall(r"RESTORE_B64\t(\d+)\t(\d+)\t(\S+)", log):
    ok, err, _ = raw(cid, b64)
    print(f"toolbar model={mid} imageId={iid} ok={ok} err={err}")
    cid += 1
m = re.search(r"PLAYLIST_B64\t458\t(\S+)", log)
if m:
    ok, err, _ = raw(cid, m.group(1))
    print(f"playlist 458 ok={ok} err={err}")
    cid += 1
ok, err, data = rpc(cid, "rhmi_trigger_event", {"handle": "21", "eventId": "6", "stateId": "24"})
print(f"trigger open ok={ok} err={err}")
cid += 1
ok, err, data = rpc(cid, "rhmi_shell_apply", {"title": "Debug Test", "artist": "Liste links?", "trackIndex": "0"})
if not ok:
    ok, err, data = rpc(cid, "rhmi_shell_publish")
print(f"shell ok={ok} data={data}")
PY