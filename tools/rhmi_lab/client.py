from __future__ import annotations

import json
import socket
import threading
import time
from dataclasses import dataclass, field
from typing import Any

_WRITE_LOCK = threading.Lock()


@dataclass
class CommandResult:
    ok: bool
    error: str | None
    data: dict[str, Any]
    raw: dict[str, Any]
    command: str
    cmd_id: int


@dataclass
class RhmiDebugClient:
    host: str
    port: int
    token: str
    connect_timeout_s: float = 12.0
    _sock: socket.socket | None = field(default=None, init=False, repr=False)
    _wfile: Any = field(default=None, init=False, repr=False)
    _reader: threading.Thread | None = field(default=None, init=False, repr=False)
    _stop: threading.Event = field(default_factory=threading.Event, init=False)
    _lines: list[dict[str, Any]] = field(default_factory=list, init=False)
    _lock: threading.Lock = field(default_factory=threading.Lock, init=False)
    _cmd_seq: int = field(default=9000, init=False)
    debug_session_id: str = ""

    def write_line(self, line: str) -> None:
        """Send a raw JSON line (instructions/chat) after auth."""
        self._write_line(line)

    def _write_line(self, line: str) -> None:
        assert self._wfile is not None
        with _WRITE_LOCK:
            self._wfile.write((line + "\n").encode())
            self._wfile.flush()

    def connect(self) -> None:
        if self._sock is not None:
            return
        sock = socket.create_connection((self.host, self.port), timeout=self.connect_timeout_s)
        rfile = sock.makefile("rb")
        hello_line = rfile.readline()
        token_required = True
        if hello_line:
            hello = json.loads(hello_line.decode())
            self.debug_session_id = str(hello.get("debugSessionId", ""))
            token_required = bool(hello.get("tokenRequired", False))
        wfile = sock.makefile("wb")
        self._sock = sock
        self._wfile = wfile
        if token_required:
            auth = {"protocol": 1, "type": "debug_auth", "token": self.token}
            wfile.write((json.dumps(auth) + "\n").encode())
            wfile.flush()
        while True:
            line = rfile.readline()
            if not line:
                raise RuntimeError("debug_auth: connection closed")
            msg = json.loads(line.decode())
            if msg.get("type") == "debug_auth_result":
                if not msg.get("ok"):
                    raise RuntimeError(f"debug_auth failed: {msg.get('reason')}")
                break
        self._stop.clear()
        self._reader = threading.Thread(target=self._read_loop, args=(rfile,), daemon=True)
        self._reader.start()

    def close(self) -> None:
        self._stop.set()
        if self._sock:
            try:
                self._sock.close()
            except OSError:
                pass
        self._sock = None
        self._wfile = None

    def _read_loop(self, rfile: Any) -> None:
        while not self._stop.is_set():
            try:
                line = rfile.readline()
            except OSError:
                break
            if not line:
                break
            try:
                msg = json.loads(line.decode())
            except json.JSONDecodeError:
                continue
            with self._lock:
                self._lines.append(msg)

    def drain_events(self, since_index: int = 0) -> list[dict[str, Any]]:
        with self._lock:
            return list(self._lines[since_index:])

    def event_count(self) -> int:
        with self._lock:
            return len(self._lines)

    def _next_id(self) -> int:
        self._cmd_seq += 1
        return self._cmd_seq

    def command(self, name: str, args: dict[str, Any] | None = None, source: str = "DEBUG_LAB") -> CommandResult:
        self.connect()
        cmd_id = self._next_id()
        payload = {
            "protocol": 1,
            "type": "debug_command",
            "id": cmd_id,
            "command": name,
            "source": source,
            "args": {k: str(v) for k, v in (args or {}).items()},
        }
        self._write_line(json.dumps(payload))
        deadline = time.time() + 60
        while time.time() < deadline:
            with self._lock:
                for msg in self._lines:
                    if msg.get("type") == "debug_result" and msg.get("id") == cmd_id:
                        data = msg.get("data") or {}
                        if isinstance(data, dict):
                            flat = {k: str(v) for k, v in data.items()}
                        else:
                            flat = {}
                        return CommandResult(
                            ok=bool(msg.get("ok")),
                            error=msg.get("error"),
                            data=flat,
                            raw=msg,
                            command=name,
                            cmd_id=cmd_id,
                        )
            time.sleep(0.05)
        return CommandResult(False, "timeout", {}, {}, name, cmd_id)

    def ping(self) -> bool:
        self._write_line('{"protocol":1,"type":"debug_ping"}')
        deadline = time.time() + 5
        while time.time() < deadline:
            with self._lock:
                for msg in reversed(self._lines[-20:]):
                    if msg.get("type") == "debug_pong":
                        return True
            time.sleep(0.05)
        return False


def lab_diagnose(client: RhmiDebugClient) -> dict[str, str]:
    r = client.command("lab_rhmi_diagnose")
    return r.data if r.ok else {}


def rhmi_diagnose(client: RhmiDebugClient) -> dict[str, str]:
    r = client.command("rhmi_diagnose")
    return r.data if r.ok else {}