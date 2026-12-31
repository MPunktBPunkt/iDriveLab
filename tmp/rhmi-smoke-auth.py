#!/usr/bin/env python3
import json
import socket
import sys

host = sys.argv[1] if len(sys.argv) > 1 else "192.168.178.205"
port = int(sys.argv[2]) if len(sys.argv) > 2 else 18765
token = sys.argv[3] if len(sys.argv) > 3 else "invalid"

s = socket.create_connection((host, port), timeout=8)
hello = s.recv(4096).decode().strip()
print("HELLO", hello)
s.sendall((json.dumps({"protocol": 1, "type": "debug_auth", "token": token}) + "\n").encode())
for _ in range(8):
    chunk = s.recv(4096)
    if not chunk:
        break
    for line in chunk.decode(errors="replace").splitlines():
        line = line.strip()
        if line:
            print("LINE", line)
s.close()