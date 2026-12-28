from __future__ import annotations

import json
import uuid
from dataclasses import dataclass, field
from datetime import datetime, timezone
from enum import Enum
from pathlib import Path
from typing import Any


class EventType(str, Enum):
    SYSTEM = "SYSTEM"
    SESSION_STATE = "SESSION_STATE"
    MISSION_STATE = "MISSION_STATE"
    CONNECTION_STATE = "CONNECTION_STATE"
    WIRE_TX = "WIRE_TX"
    WIRE_RX = "WIRE_RX"
    RHMI_EVENT = "RHMI_EVENT"
    OPERATOR_INSTRUCTION = "OPERATOR_INSTRUCTION"
    OPERATOR_RESPONSE = "OPERATOR_RESPONSE"
    OPERATOR_COMMENT = "OPERATOR_COMMENT"
    OPERATOR_STALE = "OPERATOR_STALE"
    CLASSIFICATION = "CLASSIFICATION"
    CAPABILITY_PROPOSAL = "CAPABILITY_PROPOSAL"
    PLANNER = "PLANNER"
    ERROR = "ERROR"
    RECONNECT = "RECONNECT"
    HUMAN_OBSERVATION = "HUMAN_OBSERVATION"


def _utc() -> str:
    return datetime.now(timezone.utc).strftime("%Y-%m-%dT%H:%M:%S.%f")[:-3] + "Z"


@dataclass
class EventJournal:
    session_id: str
    path: Path | None = None
    _events: list[dict[str, Any]] = field(default_factory=list)

    def append(
        self,
        event_type: EventType | str,
        *,
        mission_id: str = "",
        step_id: str = "",
        correlation_id: str = "",
        payload: dict[str, Any] | None = None,
    ) -> dict[str, Any]:
        evt = {
            "timestamp": _utc(),
            "session_id": self.session_id,
            "mission_id": mission_id,
            "step_id": step_id,
            "event_id": str(uuid.uuid4()),
            "correlation_id": correlation_id or str(uuid.uuid4()),
            "type": event_type.value if isinstance(event_type, EventType) else str(event_type),
            "payload": payload or {},
        }
        self._events.append(evt)
        if self.path:
            self.path.parent.mkdir(parents=True, exist_ok=True)
            with self.path.open("a", encoding="utf-8") as f:
                f.write(json.dumps(evt, ensure_ascii=False) + "\n")
        return evt

    def events(self) -> list[dict[str, Any]]:
        return list(self._events)

    def flush_to(self, out_dir: Path) -> Path:
        p = out_dir / "events.jsonl"
        p.write_text("".join(json.dumps(e, ensure_ascii=False) + "\n" for e in self._events), encoding="utf-8")
        return p