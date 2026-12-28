from __future__ import annotations

import json
import threading
import time
from typing import Any

from .client import CommandResult, RhmiDebugClient


class FakeRhmiDebugClient(RhmiDebugClient):
    """Deterministic debug channel for dry-run and unit tests."""

    def __init__(self) -> None:
        super().__init__("127.0.0.1", 18765, "-")
        self.commands_log: list[tuple[str, dict[str, Any]]] = []
        self.fail_commands: set[str] = set()
        self.operator_queue: list[dict[str, Any]] = []
        self._sim_disconnect_after: int | None = None
        self.menu_profile_id: str = "id5-basic-lab"

    def connect(self) -> None:
        self.debug_session_id = "FAKE-RS-DEBUG"
        self._sock = True  # type: ignore[assignment]
        self._lines = []
        hello = {"type": "debug_hello", "tokenRequired": False, "debugSessionId": self.debug_session_id}
        self._lines.append(hello)
        auth_ok = {"type": "debug_auth_result", "ok": True}
        self._lines.append(auth_ok)

    def close(self) -> None:
        self._sock = None

    def command(self, name: str, args: dict[str, Any] | None = None, source: str = "DEBUG_LAB") -> CommandResult:
        self.connect()
        self.commands_log.append((name, dict(args or {})))
        if self._sim_disconnect_after is not None and len(self.commands_log) >= self._sim_disconnect_after:
            raise ConnectionError("simulated disconnect")
        ok = name not in self.fail_commands
        data: dict[str, str] = {}
        if name == "lab_profile_select":
            if args and args.get("profileId"):
                self.menu_profile_id = str(args["profileId"])
        if name == "lab_rhmi_diagnose":
            data = {"rhmiPhase": "READY", "menuProfileId": self.menu_profile_id}
        elif name == "rhmi_diagnose":
            data = {"rhmiHandle": "21", "rhmiPhase": "READY"}
        elif name == "lab_logs_snapshot":
            data = {"bytes": "0"}
        cmd_id = 9000 + len(self.commands_log)
        result = {"type": "debug_result", "id": cmd_id, "ok": ok, "data": data, "error": None if ok else "fake_fail"}
        with self._lock:
            self._lines.append(result)
            if name == "raw_etch_send" and ok:
                self._lines.append(
                    {
                        "type": "rhmi_event",
                        "operation": "rhmi_setData",
                        "fields": {"modelId": "616", "property": "IMAGEID"},
                    },
                )
        return CommandResult(ok, result.get("error"), data, result, name, cmd_id)

    def enqueue_operator_response(self, response: dict[str, Any]) -> None:
        self.operator_queue.append(response)

    def simulate_operator_response(self, instruction_id: str, response: str, **extra: Any) -> None:
        self.enqueue_operator_response(
            {
                "type": "debug_user_response",
                "instructionId": instruction_id,
                "response": response,
                "experimentId": extra.get("experimentId", ""),
                "comment": extra.get("comment", ""),
            },
        )

    def write_line(self, line: str) -> None:
        pass