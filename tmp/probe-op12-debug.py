#!/usr/bin/env python3
import json
import socket
import sys
import time

host = sys.argv[1] if len(sys.argv) > 1 else "192.168.178.205"
port = int(sys.argv[2]) if len(sys.argv) > 2 else 18765

s = socket.create_connection((host, port), timeout=5)
r = s.makefile("rb")
w = s.makefile("wb")
hello = json.loads(r.readline())
lines = [hello]
end = time.time() + 2.0
while time.time() < end:
    s.settimeout(0.25)
    try:
        raw = r.readline()
    except TimeoutError:
        continue
    except OSError:
        break
    if not raw:
        break
    lines.append(json.loads(raw))

w.write((json.dumps({"protocol": 1, "type": "debug_status_request"}) + "\n").encode())
w.flush()
end = time.time() + 2.0
while time.time() < end:
    s.settimeout(0.25)
    try:
        raw = r.readline()
    except TimeoutError:
        continue
    except OSError:
        break
    if not raw:
        break
    lines.append(json.loads(raw))
s.close()

for i, msg in enumerate(lines):
    t = msg.get("type")
    keys = ("ok", "channelConnected", "reason", "debugSessionId", "tokenRequired")
    extra = {k: msg[k] for k in keys if k in msg}
    print(f"{i}: {t} {extra}")