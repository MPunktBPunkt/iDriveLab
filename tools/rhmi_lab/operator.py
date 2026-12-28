from __future__ import annotations

import json
import time
import uuid
from dataclasses import dataclass, field
from datetime import datetime, timezone
from typing import Any, Callable

from .client import RhmiDebugClient


def _iso_now() -> str:
    return datetime.now(timezone.utc).strftime("%Y-%m-%dT%H:%M:%S.%f")[:-3] + "Z"


@dataclass
class OperatorSession:
    client: RhmiDebugClient

    def connect(self) -> None:
        self.client.connect()

    def send_line(self, payload: dict[str, Any]) -> None:
        self.client.connect()
        line = json.dumps(payload, ensure_ascii=False)
        self.client.write_line(line)

    def send_instruction(
        self,
        *,
        experiment_id: str,
        text: str,
        step_id: str = "01",
        step_index: int = 1,
        step_count: int = 1,
        title: str = "",
        status_line: str = "WAITING_FOR_OPERATOR",
        expected_hint: str = "",
        responses: list[str] | None = None,
        instruction_id: str | None = None,
    ) -> str:
        iid = instruction_id or str(uuid.uuid4())
        self.send_line(
            {
                "protocol": 1,
                "type": "debug_instruction",
                "instructionId": iid,
                "experimentId": experiment_id,
                "stepId": step_id,
                "stepIndex": step_index,
                "stepCount": step_count,
                "title": title,
                "text": text,
                "statusLine": status_line,
                "expectedHint": expected_hint,
                "responses": responses or ["ERLEDIGT", "BEENDEN"],
            },
        )
        return iid

    def send_chat(self, text: str) -> None:
        self.send_line(
            {
                "protocol": 1,
                "type": "debug_chat_message",
                "messageId": str(uuid.uuid4()),
                "timestamp": _iso_now(),
                "text": text,
                "author": "cursor",
            },
        )

    def clear_instruction(self, experiment_id: str = "") -> None:
        self.send_line(
            {
                "protocol": 1,
                "type": "debug_instruction_clear",
                "experimentId": experiment_id,
            },
        )

    def wait_for(
        self,
        msg_type: str,
        timeout_s: float = 120,
        predicate: Callable[[dict[str, Any]], bool] | None = None,
        since_index: int | None = None,
    ) -> dict[str, Any] | None:
        deadline = time.time() + timeout_s
        mark = self.client.event_count() if since_index is None else since_index
        while time.time() < deadline:
            for msg in self.client.drain_events(mark):
                if msg.get("type") != msg_type:
                    continue
                if predicate and not predicate(msg):
                    continue
                return msg
            time.sleep(0.05)
        return None